package np.kharcha

import android.app.Notification
import android.content.Context
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class LedgerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, LedgerDb::class.java).build()
    private val ledger = Ledger { db }
    private val row = Detection(Source.WALLET, 1000L, 3000, Kind.PAYMENT, State.CONFIRMED, "Test Tea", "DEMO-A")

    @After fun close() = db.close()

    @Test fun concurrentDeliveriesHaveOnePrincipalAndOneCharge() = runBlocking {
        val tasks = List(12) { async(Dispatchers.IO) { ledger.record(row.copy(fee = 25), "event", 1000) } }
        assertEquals(2, tasks.awaitAll().sum())
        val entries = ledger.observe().first().rows
        assertEquals(2, entries.size)
        assertEquals(25L, entries.single { it.kind == Kind.FEE }.value)
        assertEquals(3000L, entries.single { it.kind == Kind.PAYMENT }.value)
        assertEquals(0, ledger.record(row, "another", 1050))
    }

    @Test fun callbackToRoomRejectsForeignSourcesAndRecoversIdempotently() = runBlocking {
        val capture = Capture(ledger)
        fun synthetic(pkg: String, content: String, time: Long): StatusBarNotification {
            val data = Notification.Builder(context, "test")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentText(content).build()
            @Suppress("DEPRECATION")
            return StatusBarNotification(pkg, pkg, 1, null, 1, 1, 0, data, Process.myUserHandle(), time)
        }
        val payment = synthetic(Source.WALLET.app, "Paid Rs. 30 to Test Tea. Ref: DEMO-A", 1000)
        capture.receive(synthetic("test.foreign", "Paid Rs 50", 500))
        capture.receive(synthetic(Source.BANK.app, "OTP. Paid NPR 200", 700))
        capture.receive(payment)
        withTimeout(10_000) { capture.connection.first { Source.WALLET in it.lastSeen } }
        capture.connected(false)
        capture.connected(true)
        capture.receive(payment)
        capture.receive(synthetic(Source.BANK.app, "Credited Rs 20", 2000))
        val saved = withTimeout(10_000) { ledger.observe().first { it.rows.size >= 2 } }
        assertEquals(listOf(2000L, 3000L), saved.rows.map { it.value })
        assertEquals(1000L, db.dao().detected(Source.WALLET))
        assertEquals(2000L, db.dao().detected(Source.BANK))
    }

    @Test fun correctionsAndDeletionSurviveReplay() = runBlocking {
        ledger.record(row, "event", 1000)
        val entry = ledger.observe().first().rows.single()
        ledger.edit(entry, entry.copy(value = 550, note = "Corrected"))
        ledger.record(row, "event", 1000)
        val corrected = ledger.observe().first().rows.single()
        assertEquals(550L, corrected.value)
        ledger.delete(corrected)
        assertEquals(0, ledger.record(row, "event", 1000))
        assertTrue(ledger.observe().first().rows.isEmpty())
    }

    @Test fun referenceFreeCollisionGoesToReview() = runBlocking {
        ledger.record(row, "a", 1000)
        ledger.record(row.copy(reference = "DEMO-B"), "b", 1001)
        ledger.record(row.copy(reference = ""), "c", 1002)
        val entries = ledger.observe().first().rows
        assertEquals(3, entries.size)
        assertEquals(2, entries.count { it.state == State.CONFIRMED })
        assertTrue(entries.single { it.state == State.REVIEW }.possibleDuplicate)
    }

    @Test fun pairedWalletFundingKeepsFeeAndRestoresPartnerAfterDeletion() = runBlocking {
        val debit = Parser.parse(Source.BANK, 1000, "Debited NPR 5000 for eSewa wallet load. Fee NPR 5")!!
        val credit = Parser.parse(Source.WALLET, 2000, "Wallet loaded with NPR 5000 from NIC ASIA")!!
        val paid = Parser.parse(Source.WALLET, 3000, "Paid Rs. 1200 to Demo Cafe")!!
        ledger.record(credit, "b", 2000)
        ledger.record(debit, "a", 1000)
        ledger.record(paid, "c", 3000)
        val entries = ledger.observe().first().rows
        assertEquals(4, entries.size)
        assertEquals(120500L, entries.totals().spent)
        assertEquals(0L, entries.totals().income)
        val bank = entries.single { it.kind == Kind.MOVE_OUT }
        val wallet = entries.single { it.kind == Kind.MOVE_IN }
        assertEquals(wallet.id, db.dao().link(bank.id)?.incoming)
        ledger.delete(bank)
        assertNull(db.dao().link(wallet.id))
        assertEquals(State.REVIEW, db.dao().entry(wallet.id)?.state)
        assertEquals(Kind.LOAD, db.dao().entry(wallet.id)?.kind)
    }

    @Test fun learnedCategoriesAndBudgetLimitsAreLocal() = runBlocking {
        ledger.record(row, "a", 1)
        val first = ledger.observe().first().rows.single()
        ledger.edit(first, first.copy(category = Category.FAMILY))
        ledger.record(row.copy(reference = "DEMO-Z", merchant = "TEST  TEA"), "b", 2)
        val budget = Budget(Budget.ALL, 8000)
        ledger.saveBudget(budget)
        val result = ledger.observe().first()
        assertEquals(listOf(budget), result.budgets)
        assertEquals(2, result.rows.count { it.category == Category.FAMILY })
        ledger.removeBudget(budget)
        assertTrue(ledger.observe().first().budgets.isEmpty())
    }
}
