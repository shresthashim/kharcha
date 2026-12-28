package np.kharcha

import android.app.Notification
import android.app.Person
import android.content.Context
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.service.notification.StatusBarNotification
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import np.kharcha.AlertFixture.APP
import np.kharcha.AlertFixture.BODY
import np.kharcha.AlertFixture.SENDER
import np.kharcha.AlertFixture.credit
import np.kharcha.AlertFixture.debitBody
import np.kharcha.AlertFixture.time
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class BankCaptureTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, LedgerDb::class.java).build()
    private val ledger = Ledger { database }
    private val capture = Capture(ledger)
    private val allowed = AlertAccess(APP, { APP }, { APP })
    private suspend fun rows() = ledger.observe().first().rows

    @After fun close() = database.close()

    private fun builder() = Notification.Builder(context, "fixture")
        .setSmallIcon(android.R.drawable.ic_dialog_info)

    private fun preview(label: String = SENDER, text: String = BODY) =
        builder().setContentTitle(label).setContentText(text).build()

    @Suppress("DEPRECATION")
    private fun event(
        data: Notification = preview(), app: String = APP, at: Long = time + 5000,
        profile: UserHandle = Process.myUserHandle(), postingApp: String = app
    ) = StatusBarNotification(app, postingApp, 12, null, 1, 1, 0, data, profile, at)

    @Test fun requiresPreferenceCurrentDefaultAndCurrentProfile() = runBlocking {
        assertNull(capture.receive(event()))
        assertNull(capture.receive(event(app = Source.BANK.app), allowed))
        assertNull(capture.receive(event(app = "$APP.other"), allowed))
        val other = UserHandle.getUserHandleForUid(100001)
        assertNull(capture.receive(event(profile = other), allowed))
        assertNull(capture.receive(event(app = Source.WALLET.app, profile = other), allowed))
        if (Build.VERSION.SDK_INT >= 29) assertNull(capture.receive(event(postingApp = "example.other"), allowed))
        capture.receive(event(), AlertAccess(APP, { null }, { error("opted out") }))?.join()
        capture.receive(event(), AlertAccess(APP, { APP }, { null }))?.join()
        capture.receive(event(), AlertAccess(APP, { APP }, { "example.changed" }))?.join()
        var checks = 0
        capture.receive(event(), AlertAccess(APP, { if (++checks == 1) APP else null }, { APP }))?.join()
        assertTrue(rows().isEmpty())
        assertEquals(Connection(), capture.connection.value)
    }

    @Test fun ignoresOtherSendersSummariesAndNonTransactionMessages() = runBlocking {
        val group = preview().apply { flags = flags or Notification.FLAG_GROUP_SUMMARY }
        val inbox = preview().apply { extras.putCharSequenceArray(Notification.EXTRA_TEXT_LINES, arrayOf(BODY)) }
        for (data in listOf(
            preview("Other"), preview("NICA_ALERT (2)"), preview("eSewa", "Received NPR 99"),
            preview(text = "Paid NPR 90"), preview(text = BODY.replace("Credited", "Authorized")),
            preview(text = "OTP"), preview(text = "Content hidden"), group, inbox
        )) capture.receive(event(data), allowed)?.join()
        assertTrue(rows().isEmpty())
        assertEquals(Connection(), capture.connection.value)
    }

    @Test fun debitAndCreditInSameSecondStaySeparateWithoutMoBank() = runBlocking {
        val debit = event(preview(text = debitBody))
        capture.receive(debit, allowed)?.join()
        capture.receive(event(), allowed)?.join()
        capture.receive(debit, allowed)?.join()
        val entries = rows()
        assertEquals(2, entries.size)
        assertEquals(setOf(Kind.INCOME, Kind.PAYMENT), entries.map { it.kind }.toSet())
        assertTrue(entries.all { it.state == State.CONFIRMED && !it.possibleDuplicate })
        assertNull(database.dao().detected(Source.BANK))
        val bankDebit = providerPosting(2, Source.BANK, time, "Purchase", "125.50", "", "400.00").row
        assertEquals(2, ledger.preview(listOf(pdf(time), bankDebit)).duplicates)
    }

    @Test fun textAlertAndWalletNotificationReconcileAnOwnTopUp() = runBlocking {
        val topUp = preview(text = debitBody.replace("DEMO", "eSewa wallet load"))
        capture.receive(event(topUp), allowed)?.join()
        assertEquals(Kind.FUND, rows().single().kind)
        val wallet = preview("eSewa", "Money transferred from NIC ASIA. Rs. 125.50")
        capture.receive(event(wallet, Source.WALLET.app, time + 23000))?.join()
        val pair = rows()
        assertEquals(setOf(Kind.MOVE_OUT, Kind.MOVE_IN), pair.map { it.kind }.toSet())
        assertTrue(pair.all { it.state == State.CONFIRMED && it.expense == 0L })
        capture.receive(event(topUp, at = time + 25000), allowed)?.join()
        assertEquals(2, rows().size)
    }

    @Test fun walletReceiptFirstDoesNotInflateIncomeOrCountTheBankDebitAsSpending() = runBlocking {
        val bank = WalletFixture.BANK
        val wallet = event(preview(bank, WalletFixture.receipt(bank)), Source.WALLET.app, time + 20000)
        capture.receive(wallet, allowed)?.join()
        val incoming = rows().single()
        assertEquals(Kind.LOAD, incoming.kind)
        assertEquals(State.REVIEW, incoming.state)
        assertEquals(Totals(), rows().totals())

        val topUp = event(preview(text = debitBody.replace("DEMO", "eSewa wallet load")), at = time + 25000)
        capture.receive(topUp, allowed)?.join()
        capture.receive(wallet, allowed)?.join()
        val pair = rows()
        assertEquals(2, pair.size)
        assertEquals(Kind.MOVE_IN, pair.single { it.source == Source.WALLET }.kind)
        assertEquals(Kind.MOVE_OUT, pair.single { it.source == Source.BANK }.kind)
        assertTrue(pair.all { it.state == State.CONFIRMED })
        assertEquals(Totals(), pair.totals())
    }

    @Test fun walletPreviewsSaveOnlyStructuredFieldsAndCountOnce() = runBlocking {
        val merchant = "Example Cinema"
        val payment = builder().setContentTitle(merchant).setContentText("Dear Demo,…")
            .setStyle(Notification.BigTextStyle().bigText(WalletFixture.purchase(merchant))).build()
        val receipt = preview("eSewa", WalletFixture.receipt("Test Sender"))
        val transfer = preview("eSewa", WalletFixture.TRANSFER)
        val wallet = Source.WALLET.app
        val other = UserHandle.getUserHandleForUid(100001)
        assertNull(capture.receive(event(payment, wallet, profile = other), allowed))
        assertNull(capture.receive(event(payment, "$wallet.copy"), allowed))
        capture.receive(event(preview(SENDER, WalletFixture.TRANSFER)), allowed)?.join()
        assertTrue(rows().isEmpty())

        val posts = listOf(event(payment, wallet), event(receipt, wallet, time + 6000),
            event(transfer, wallet, time + 7000))
        repeat(2) { posts.forEach { capture.receive(it, allowed)?.join() } }
        val saved = rows()
        assertEquals(3, saved.size)
        assertEquals(Totals(spent = 12900, income = 12550), saved.totals())
        assertEquals(merchant, saved.single { it.kind == Kind.PAYMENT }.merchant)
        assertEquals("Test Sender", saved.single { it.kind == Kind.INCOME }.merchant)
        assertEquals("Test Recipient", saved.single { it.kind == Kind.WALLET_TRANSFER }.merchant)
        assertTrue(saved.all { it.source == Source.WALLET && it.state == State.CONFIRMED &&
            it.reference.isEmpty() && it.note.isEmpty() && !it.possibleDuplicate })
        ledger.deleteMany(saved)
        posts.forEach { capture.receive(it, allowed)?.join() }
        assertTrue(rows().isEmpty())
    }

    @Test fun handlesExpandedTextWithoutTrustingConflictingCollapsedText() = runBlocking {
        fun expanded(short: String) = builder().setContentTitle(SENDER).setContentText(short)
            .setStyle(Notification.BigTextStyle().bigText(BODY)).build()
        capture.receive(event(expanded("OTP")), allowed)?.join()
        capture.receive(event(expanded(BODY.replace("125.50", "95.00"))), allowed)?.join()
        assertTrue(rows().isEmpty())
        capture.receive(event(expanded(BODY.take(47) + "…")), allowed)?.join()
        val saved = rows().single()
        assertEquals(credit.value, saved.value)
        assertEquals(credit.time, saved.time)
        assertEquals(Kind.INCOME, saved.kind)
        assertEquals(State.CONFIRMED, saved.state)
        assertTrue(saved.reference.isEmpty() && saved.merchant.isEmpty() && saved.note.isEmpty())
        assertFalse(saved.possibleDuplicate)
        assertNull(database.dao().detected(Source.BANK))
        assertEquals(time, capture.connection.value.lastBankAlert)
    }

    @Test fun onlyLatestSingleSenderMessageIsEligible() = runBlocking {
        fun person(label: String) = Person.Builder().setName(label).build()
        fun conversation(sender: String, latest: String, group: Boolean = false): Notification {
            val style = Notification.MessagingStyle(person("Test user")).setGroupConversation(group)
                .addMessage(BODY.replace("125.50", "15.00"), time, person(sender))
                .addMessage(latest, time + 1000, person(SENDER))
            return builder().setStyle(style).build()
        }
        capture.receive(event(conversation("Someone", BODY)), allowed)?.join()
        capture.receive(event(conversation(SENDER, "Other message")), allowed)?.join()
        capture.receive(event(conversation(SENDER, BODY, group = true)), allowed)?.join()
        assertTrue(rows().isEmpty())
        capture.receive(event(conversation(SENDER, BODY)), allowed)?.join()
        assertEquals(listOf(credit.value), rows().map { it.value })
    }

    @Test fun repostAndMoBankCopiesCountOnceInEitherOrder() = runBlocking {
        val direct = event(preview("MoBank"), Source.BANK.app, time + 2000)
        capture.receive(event(), allowed)?.join()
        capture.receive(event(at = time + 60000), allowed)?.join()
        capture.receive(direct)?.join()
        assertEquals(1, rows().size)
        assertEquals(time, database.dao().detected(Source.BANK))
        val next = BODY.replace("09:10:11", "09:20:11")
        capture.receive(event(preview("MoBank", next), Source.BANK.app, time + 611000))?.join()
        capture.receive(event(preview(text = next), at = time + 622000), allowed)?.join()
        assertEquals(listOf(time + 600000, time), rows().map { it.time })
        assertTrue(rows().all { it.state == State.CONFIRMED })
    }

    @Test fun exactBankTimesSurviveEditsDeletionAndConcurrentReplays() = runBlocking {
        assertEquals(1, List(8) { async { ledger.recordBankAlert(credit) } }.awaitAll().sum())
        assertEquals(1, ledger.recordBankAlert(credit.copy(time = time + 2000)))
        assertTrue(rows().all { it.state == State.CONFIRMED })
        val first = rows().last()
        ledger.edit(first, first.copy(value = 7500, note = "Correction"))
        assertEquals(0, ledger.recordBankAlert(credit))
        assertEquals(7500L, rows().last().value)
        ledger.delete(rows().last())
        assertEquals(0, ledger.recordBankAlert(credit))
        assertEquals(0, ledger.record(credit, "app-copy", time + 5000))
        assertEquals(1, rows().size)
    }

    private fun pdf(at: Long, balance: String = "620.50") = providerPosting(
        1, Source.BANK, at, "Deposit", "", "125.50", balance
    ).row

    @Test fun statementAndAlertAgreeInBothOrdersAndAfterDeletion() = runBlocking {
        val before = pdf(time)
        val after = pdf(time + 3600000)
        assertEquals(1, ledger.importStatement(ledger.preview(listOf(before))))
        assertEquals(0, ledger.recordBankAlert(credit))
        assertEquals(1, ledger.recordBankAlert(credit.copy(time = after.detection.time)))
        val preview = ledger.preview(listOf(before, after))
        assertEquals(2, preview.duplicates)
        assertEquals(0, ledger.importStatement(preview))
        assertEquals(2, rows().size)
        ledger.deleteMany(rows())
        assertEquals(0, ledger.preview(listOf(before, after)).newCount)
        assertEquals(0, ledger.recordBankAlert(credit))
        assertTrue(rows().isEmpty())
    }

    @Test fun distinctBalancesAndIndependentManualEntriesAreNotSilentlyMerged() = runBlocking {
        ledger.addManual(Entry(source = Source.BANK, time = time, value = credit.value,
            kind = Kind.INCOME, state = State.CONFIRMED, manual = true))
        assertEquals(1, ledger.recordBankAlert(credit))
        assertEquals(2, rows().size)
        assertEquals(State.REVIEW, rows().first().state)
        val at = time + 4000000
        ledger.recordBankAlert(credit.copy(time = at))
        val preview = ledger.preview(listOf(pdf(at), pdf(at, "746.00")))
        assertEquals(2, preview.newCount)
        assertEquals(2, ledger.importStatement(preview))
        assertTrue(rows().filter { it.batchId != null }.all { it.possibleDuplicate })
    }

    @Test fun walletPostsAreIndependentOfTheMessagingPreference() = runBlocking {
        val purchase = preview("QR payment", "You paid Rs 42.50 to Test Books")
        capture.receive(event(purchase, APP), allowed)?.join()
        capture.receive(event(purchase, Source.WALLET.app + ".copy"))?.join()
        assertTrue(rows().isEmpty())
        capture.receive(event(purchase, Source.WALLET.app), allowed)?.join()
        val row = rows().single()
        assertEquals(Source.WALLET, row.source)
        assertEquals(Kind.QR, row.kind)
        assertEquals(4250L, row.value)
        assertEquals(State.CONFIRMED, row.state)
        assertNull(capture.connection.value.lastBankAlert)
    }
}
