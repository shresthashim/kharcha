package np.kharcha

import org.junit.Assert.*
import org.junit.Test

class ParserTest {
    private fun bank(text: String) = Parser.parse(Source.BANK, 1L, text)
    private fun wallet(text: String) = Parser.parse(Source.WALLET, 2L, text)

    @Test fun onlyExactProviderPackagesAreDirectSources() {
        for (invalid in listOf("", "example", "com.f1soft.esewa.fake", "com.f1soft.ESEWA", "com.f1soft")) {
            assertNull(Source.approved(invalid))
        }
        assertEquals(Source.WALLET, Source.approved("com.f1soft.esewa"))
        assertEquals(Source.BANK, Source.approved("com.f1soft.nicasiamobilebanking"))
    }

    @Test fun messagingAppsAreNeverDirectProviders() {
        assertNull(Source.approved(AlertFixture.APP))
        assertNull(Source.approved("com.android.messaging"))
        assertNull(Source.approved("com.google.android.apps.messaging"))
        assertNull(Source.approved("com.samsung.android.messaging"))
    }

    @Test fun esewaAppPreviewsDistinguishIncomeAndCompletedPurchases() {
        fun preview(title: String, text: String, big: String = "") =
            providerPreview(Source.WALLET, 1L, title, text, big)
        val paid = checkNotNull(preview("Payment successful", "You made a payment of Rs. 84.75 to Test Cafe"))
        assertEquals(Kind.PAYMENT, paid.kind)
        assertEquals(State.CONFIRMED, paid.state)
        assertEquals(8475L, paid.value)
        val repeated = "Received Rs. 99 from Sample"
        val income = checkNotNull(preview(repeated, repeated, "$repeated. Ref: DEMO-01"))
        assertEquals(Kind.INCOME, income.kind)
        assertEquals("DEMO-01", income.reference)
        assertEquals(State.CONFIRMED, income.state)
        assertEquals(Kind.INCOME, preview("Money transferred from Demo", "NPR 140")?.kind)
        assertEquals(Kind.WALLET_TRANSFER, preview("Money transferred from your wallet to Demo", "NPR 140")?.kind)
        val load = checkNotNull(preview("Money transferred from NIC ASIA", "Rs. 2,000.00"))
        assertEquals(Kind.LOAD, load.kind)
        assertEquals(State.REVIEW, load.state)
        assertEquals(Kind.LOAD, preview("Top-up successful", "Rs. 2,000")?.kind)
        assertEquals(State.REVIEW, preview("Payment successful", "NPR 600")?.state)
        assertEquals(Kind.QR, preview("QR payment", "You paid Rs 30.00")?.kind)
    }

    @Test fun walletReceiptsDistinguishBankLoadsFromOtherSenders() {
        val sender = "Test Sender"
        val receipt = providerPreview(Source.WALLET, 2L, sender, WalletFixture.receipt(sender), "")
        assertEquals(Detection(Source.WALLET, 2L, 12550, Kind.INCOME, State.CONFIRMED, sender), receipt)
        val load = providerPreview(Source.WALLET, 2L, WalletFixture.BANK, "", WalletFixture.receipt(WalletFixture.BANK))
        assertEquals(Detection(Source.WALLET, 2L, 12550, Kind.LOAD, State.REVIEW, "NIC ASIA BANK LTD"), load)
        assertEquals(100025L, wallet("You have received NPR.\u00a01,000.25 from Sample")?.value)
        assertEquals(12550L, wallet("You have received NPR.125.5 from Sample")?.value)
        assertNull(wallet("You have received NPR.5 from Sample"))
        assertNull(wallet("You have received NPR. .50 from Sample"))
        assertNull(bank("You have received NPR. 125.5 from Sample"))
    }

    @Test fun explicitWalletTransfersAreOutgoing() {
        val transfer = Detection(Source.WALLET, 2L, 4600, Kind.WALLET_TRANSFER, State.CONFIRMED, "Test Recipient")
        assertEquals(transfer, wallet(WalletFixture.TRANSFER))
        assertEquals(transfer, wallet("You have transferred Rs. 46 to Test Recipient from your eSewa account."))
        assertEquals(transfer, wallet("You have transferred Rs. 46 from your eSewa account to Test Recipient."))
        assertEquals(Kind.INCOME, wallet("Money transferred from Test Sender. NPR. 46.0")?.kind)
    }

    @Test fun completedWalletTransactionsDebitTheMerchantAmount() {
        for (name in listOf("Fonepay Payment", "Example Cinema", "नमुना पसल")) {
            val body = WalletFixture.purchase(name)
            val expected = Detection(Source.WALLET, 2L, 8300, Kind.PAYMENT, State.CONFIRMED, name)
            assertEquals(expected, providerPreview(Source.WALLET, 2L, name, body, ""))
            assertEquals(expected, providerPreview(Source.WALLET, 2L, "eSewa", "Dear Demo,…", body))
            assertEquals(expected, wallet(body.replace("Rs. 83.0", "NPR.\n८३.००")))
        }
        val privateLabel = wallet(WalletFixture.purchase("Account 123456"))
        assertEquals("", privateLabel?.merchant)
        assertNull(bank(WalletFixture.purchase("Example Cinema")))
    }

    @Test fun walletTransactionNeedsACompleteUnambiguousPreview() {
        val body = WalletFixture.purchase("Example Cinema")
        for (replacement in listOf("failed", "pending", "not completed", "reversed", "scheduled", "…")) {
            assertNull(wallet(body.replace("successfully completed", replacement)))
        }
        assertNull(wallet("Your transaction of Rs. 83.0 for Example Cinema"))
        assertNull(wallet("Your transaction of Rs. 83.0 for Example Cinema. Another task has been successfully completed."))
        assertNull(wallet(body.replace("83.0", "83.015")))
        assertNull(wallet(body.replace("83.0", "83.0 or NPR. 50")))
        assertNull(wallet(body.replace("Rs.", "USD")))
        assertNull(wallet(body.replace("Dear Demo", "OTP")))
        assertNull(wallet(body.replace("completed.", "completed with errors.")))
        assertNull(providerPreview(Source.WALLET, 2L, "Money received", "", body))
        assertNull(providerPreview(Source.WALLET, 2L, "eSewa", "Received NPR. 83.0", body))
        assertNull(providerPreview(Source.WALLET, 2L, "eSewa", body.replace("83.0", "84.0"), body))
        assertNull(providerPreview(Source.WALLET, 2L, "Payment failed", "", body))
    }

    @Test fun aTruncatedWalletPreviewCannotOverrideTheExpandedAmount() {
        val body = WalletFixture.purchase("Example Cinema")
        fun expand(short: String) = providerPreview(Source.WALLET, 2L, "eSewa", short, body)
        assertEquals(8300L, expand("Your transaction of Rs. 83.0 for Example…")?.value)
        assertNull(expand("Your transaction of Rs. 95.0 for Example…"))
        assertNull(expand("NPR. 90.0"))
        assertNull(expand("You have received…"))
    }

    @Test fun rejectConflictingOrSensitiveWalletPreviews() {
        fun preview(title: String, text: String, big: String) =
            providerPreview(Source.WALLET, 1L, title, text, big)
        assertNull(preview("eSewa", "Paid NPR 9", "Paid NPR 10"))
        assertNull(preview("eSewa", "Paid NPR 9. Ref: DEMO-01", "Paid NPR 9. Ref: DEMO-02"))
        assertNull(preview("eSewa", "Received NPR 10", "Paid NPR 10"))
        assertNull(preview("Transaction pending", "Paid NPR 11", "Paid NPR 11"))
        assertNull(preview("eSewa", "OTP", "Paid NPR 100"))
        assertNull(preview("eSewa", "Received NPR 10", "Cashback offer. Received NPR 10"))
    }

    @Test fun esewaRemindersAndFailedPaymentsDoNotReachTheLedger() {
        for (notice in listOf("Payment reminder", "Upcoming payment", "Scheduled payment",
            "Payment failed", "Payment request", "Latest offer", "Transaction cancelled")) {
            assertNull(providerPreview(Source.WALLET, 1, notice, "You paid Rs. 75 to Test Store", ""))
        }
        assertNull(wallet("You paid Rs. 75 last month. Pay again"))
        assertEquals(State.CONFIRMED, wallet("You successfully paid Rs. 75 to Test Store")?.state)
    }

    @Test fun preciseAmounts() {
        assertEquals(1L, paisa("0.01"))
        assertEquals(123456780L, paisa("12,34,567.8"))
        assertEquals(123456700L, paisa("1,234,567"))
        assertEquals("NPR 7,002.05", money(700205L))
        for (bad in listOf("0", "-1", "1e6", "1.234", "1,11", ".25", "1 000", "9".repeat(40))) {
            assertNull(bad, paisa(bad))
        }
    }

    @Test fun extractsOutgoingPaymentWithoutStoringBody() {
        val row = wallet("QR payment. You paid NPR 1,200.50 to Juniper Cafe. Ref: DEMO-01. Balance: NPR 7,000.25")!!
        assertEquals(120050L, row.value)
        assertEquals(700025L, row.balance)
        assertEquals("Juniper Cafe", row.merchant)
        assertEquals("DEMO-01", row.reference)
        assertEquals(Kind.QR, row.kind)
        assertEquals(State.CONFIRMED, row.state)
    }

    @Test fun balanceCanComeFirstOrBeZero() {
        val row = bank("Avl Bal: Rs. 8,500. Your account was debited by NPR 210.50. Fee: NPR 5.")!!
        assertEquals(21050L, row.value)
        assertEquals(500L, row.fee)
        assertEquals(850000L, row.balance)
        assertEquals(0L, wallet("Paid Rs.99.00. Balance NPR 0.00")?.balance)
    }

    @Test fun noGuessingWhenOnlyBalanceMentioned() {
        listOf(
            "Debited. Balance: NPR 7,000", "Credited! Available balance is Rs. 500",
            "Payment successful. Avl Bal. NPR 450", "Paid. Current balance = NPR 30",
            "Credited. Available funds NPR 250", "Paid. NPR 200 available balance",
            "Credited USD 25. Balance: NPR 99", "Balance: NPR 1,000", "Paid. Available credit NPR 60"
        ).forEach { assertNull(it, bank(it)) }
    }

    @Test fun directionAndTypes() {
        assertEquals(Kind.INCOME, bank("NPR 3,000 was credited to your account")?.kind)
        assertEquals(Kind.CASH, bank("ATM withdrawal. Account debited by Rs. 900")?.kind)
        assertEquals(Kind.REFUND, wallet("Refund of NPR 120 received")?.kind)
        assertEquals(Kind.FEE, bank("Annual fee of NPR 300 debited")?.kind)
        assertEquals(Kind.PAYMENT, bank("Charged NPR 52 at Sample Restaurant")?.kind)
        assertEquals(Kind.BANK_TRANSFER, bank("Sent NPR 55 to Demo via bank transfer")?.kind)
        assertEquals(Kind.WALLET_TRANSFER, wallet("Sent NPR 55 to Demo")?.kind)
        assertEquals(Kind.LOAD, wallet("Wallet loaded with NPR 5000 from NIC ASIA")?.kind)
        assertEquals(Kind.FUND, bank("Rs 5,000 debited for eSewa wallet load")?.kind)
        assertEquals(State.REVIEW, bank("Payment successful for NPR 600")?.state)
        assertEquals(State.REVIEW, wallet("NPR 2,000 debited and credited")?.state)
    }

    @Test fun nepaliDigitsAndWhitespace() {
        assertEquals(104550L, wallet("रु. १,०४५.५० भुक्तानी भयो")?.value)
        assertEquals(Kind.INCOME, bank("रु ५० जम्मा भयो")?.kind)
        assertEquals(1200L, bank("Paid\u00a0Rs.\n12\t")?.value)
    }

    @Test fun malformedOrAmbiguousInput() {
        listOf(
            "Paid", "Paid NPR 1.123", "Paid Rs.1,01", "Paid -500", "Paid NPR 4.2.1",
            "Paid NPR 1 000", "Paid Rs. 1, 230", "Paid NPR 12 . 20", "Paid NPR 1/2", "Paid Rs. 30%",
            "Paid NPR 20 or NPR 30", "Paid Rs. 0", "Received USD 20", "Paid Rs 123e5",
            "Paid NPR 20" + " ".repeat(1100), "Paid NPR 25,50,15", "Paid NPR 500 and fee NPR 2 and fee NPR 3"
        ).forEach { assertNull(it, wallet(it)) }
    }

    @Test fun discardNonTransactionsEvenIfBodyLooksConvincing() {
        for (prefix in listOf(
            "OTP", "O.T.P.", "One-time password", "PIN", "Your code", "Verification",
            "Request received", "Pending", "Failed", "Unsuccessful", "Payment cancelled",
            "Declined", "Reversed", "Cashback offer", "Get a discount", "Earn points",
            "Processing", "Not completed", "Not paid", "Could not be", "Will be",
            "Transaction incomplete", "Payment unsuccessful", "Please confirm", "असफल", "ओटीपी"
        )) {
            assertNull(prefix, wallet("$prefix. Paid NPR 250.00"))
            assertNull(prefix, bank("$prefix. Received NPR 250.00"))
        }
    }

    @Test fun mixedCurrenciesFutureEventsPromotionsAndCodesAreNotTransactions() {
        val payment = "Paid NPR 500 to Example Cafe"
        for (prefix in listOf(
            "M-PIN", "MPIN", "tPIN", "O_T_P", "O\u200bT\u2060P", "ＯＴＰ", "One\ntime passcode",
            "O\u00a0T\u00a0P", "ओ टी पी", "Login", "Log in", "Enter your pass code",
            "On hold", "Not yet settled", "Scheduled", "Initiated", "You won", "Free bonus",
            "Advertisement", "If you", "Unauthorized", "Expires soon", "Pending", "Sign in",
            "USD 2", "USD10", "INR 20", "₹12", "GBP 15", "EUR 1.20"
        )) {
            val input = "$prefix. $payment"
            assertFalse(prefix, Parser.safePreview(input))
            assertNull(prefix, wallet(input))
            assertNull(prefix, bank(input))
        }
        assertNull(bank("Your account will soon be debited by NPR 50"))
        assertNull(wallet("Received a voucher worth NPR 100"))
    }

    @Test fun extractsNamesWithoutRetainingGenericDescriptions() {
        assertEquals("", bank("NPR 80 credited to your account")?.merchant)
        assertEquals("", wallet("Received NPR 80 in your wallet")?.merchant)
        assertEquals("Demo Hotpot", wallet("Paid NPR 80 to Demo Hotpot")?.merchant)
        assertEquals("खाजा घर", wallet("Paid NPR 80 to खाजा घर. Ref: DEMO-902")?.merchant)
        assertEquals(Kind.PAYMENT, bank("Spending update. Paid NPR 80")?.kind)
        assertEquals(Kind.PAYMENT, wallet("Paid to Juniper Coffee NPR 80")?.kind)
        assertEquals(Kind.PAYMENT, bank("Charged NPR 52 at Juniper Coffee")?.kind)
        assertEquals(Kind.PAYMENT, bank("Paid to Demo Global NPR 80")?.kind)
    }
}
