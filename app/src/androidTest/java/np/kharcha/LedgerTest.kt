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
        val unsafePreview = synthetic(Source.BANK.app, "O T P", 710)
        unsafePreview.notification.extras.putCharSequence(Notification.EXTRA_BIG_TEXT, "Paid NPR 99")
        capture.receive(unsafePreview)
        val unsafeTitle = synthetic(Source.WALLET.app, "Paid NPR 100", 720)
        unsafeTitle.notification.extras.putCharSequence(Notification.EXTRA_TITLE, "M-PIN")
        capture.receive(unsafeTitle)
        val summary = synthetic(Source.WALLET.app, "Paid NPR 110", 730)
        summary.notification.flags = summary.notification.flags or Notification.FLAG_GROUP_SUMMARY
        capture.receive(summary)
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

    private fun manual(value: Long, kind: Kind = Kind.PAYMENT) = Entry(
        source = Source.CASH, time = 1_000L, value = value, kind = kind,
        state = State.CONFIRMED, merchant = "Juniper Cafe", manual = true
    )

    @Test fun manualEntriesDoNotMasqueradeAsNotifications() = runBlocking {
        val first = ledger.addManual(manual(5000))
        val second = ledger.addManual(manual(5000))
        ledger.addManual(manual(12000, Kind.INCOME))
        assertNotEquals(first, second)
        val result = ledger.observe().first()
        assertEquals(3, result.rows.size)
        assertEquals(2000L, result.rows.totals().net)
        assertTrue(result.lastSeen.isEmpty())
        assertTrue(result.rows.all { it.manual })
        val original = db.dao().entry(first)!!
        assertEquals(Category.FOOD, original.category)
        ledger.edit(original, original.copy(value = 1000, source = Source.WALLET))
        assertEquals(6000L, ledger.observe().first().rows.totals().net)
        ledger.delete(db.dao().entry(first)!!)
        assertEquals(7000L, ledger.observe().first().rows.totals().net)
    }

    @Test fun batchChangesOnlyTheSelectionAndRejectsStaleRows() = runBlocking {
        (1L..4L).forEach { ledger.addManual(manual(it * 100)) }
        val rows = ledger.observe().first().rows
        val selected = listOf(rows.first(), rows.last())
        val changed = selected.map { it.copy(category = Category.TRAVEL, note = "Trip") }
        ledger.editMany(selected, changed, false)
        assertEquals(2, ledger.observe().first().rows.count { it.category == Category.TRAVEL })
        val mixed = listOf(rows[1], rows[0])
        assertTrue(runCatching { ledger.deleteMany(mixed) }.isFailure)
        assertTrue(runCatching { ledger.editMany(mixed, mixed.map { it.copy(value = 45) }, false) }.isFailure)
        assertEquals(rows[1], db.dao().entry(rows[1].id))
        assertEquals(4, ledger.observe().first().rows.size)
        val ready = ledger.observe().first().rows.filter { it.note == "Trip" }
        ledger.deleteMany(ready)
        assertEquals(rows.subList(1, 3), ledger.observe().first().rows)
    }

    @Test fun batchRollbackProtectsMetadataAndTransferPartners() = runBlocking {
        ledger.record(Detection(Source.BANK, 100, 400, Kind.FUND, State.REVIEW), "debit", 100)
        ledger.record(Detection(Source.WALLET, 100, 400, Kind.LOAD, State.REVIEW), "credit", 100)
        val linked = ledger.observe().first().rows
        val invalid = listOf(linked[0].copy(value = 300), linked[1].copy(reference = "CHANGED"))
        assertTrue(runCatching { ledger.editMany(linked, invalid, false) }.isFailure)
        assertEquals(linked, ledger.observe().first().rows)
        assertNotNull(db.dao().link(linked.first().id))
        ledger.deleteMany(linked)
        assertTrue(ledger.observe().first().rows.isEmpty())
    }

    @Test fun changedAmountAndItsChargeAreReviewedOnceWithoutOverwritingThePayment() = runBlocking {
        assertEquals(1, ledger.record(row, "first", 1000))
        val changed = row.copy(value = 4000, fee = 75)
        assertEquals(2, ledger.record(changed, "alternate", 1100))
        assertEquals(0, ledger.record(changed, "redelivery", 1200))
        assertEquals(0, ledger.record(changed, "first", 1000))
        val saved = ledger.observe().first().rows
        assertEquals(3, saved.size)
        assertEquals(row.value, saved.totals().spent)
        assertEquals(row.reference, saved.single { it.state == State.CONFIRMED }.reference)
        val disputed = saved.single { it.value == changed.value }
        assertTrue(disputed.possibleDuplicate)
        assertTrue(disputed.reference.isEmpty())
        assertEquals(2, saved.count { it.state == State.REVIEW })
        ledger.delete(disputed)
        assertEquals(0, ledger.record(changed, "another", 1300))
        assertEquals(2, ledger.observe().first().rows.size)
    }

    @Test fun sameEventWithDifferentReferencesNeverAbsorbsTheNewReference() = runBlocking {
        ledger.record(row, "first", 1000)
        val other = row.copy(reference = "DEMO-B")
        assertEquals(1, ledger.record(other, "first", 1000))
        assertEquals(0, ledger.record(other, "second", 1200))
        val rows = ledger.observe().first().rows
        assertEquals(row.reference, rows.single { it.state == State.CONFIRMED }.reference)
        assertEquals(other.reference, rows.single { it.state == State.REVIEW }.reference)
        assertEquals(row.value, rows.totals().spent)
    }

    @Test fun expandedInformationCanCategorizeButCannotReplaceAnEdit() = runBlocking {
        ledger.record(row.copy(merchant = "", reference = ""), "first", 1000)
        val expanded = row.copy(merchant = "Juniper Cafe", balance = 234500)
        assertEquals(0, ledger.record(expanded, "first", 1000))
        val entry = ledger.observe().first().rows.single()
        assertEquals(Category.FOOD, entry.category)
        assertEquals(expanded.balance, entry.balance)
        assertEquals(expanded.reference, entry.reference)
        ledger.edit(entry, entry.copy(merchant = "", category = Category.FAMILY))
        assertEquals(0, ledger.record(expanded, "second", 1200))
        val corrected = ledger.observe().first().rows.single()
        assertEquals("", corrected.merchant)
        assertEquals(Category.FAMILY, corrected.category)
    }
}
