package np.kharcha

import org.junit.Assert.*
import org.junit.Test

class ParserTest {
    private fun bank(text: String) = Parser.parse(Source.BANK, 1L, text)
    private fun wallet(text: String) = Parser.parse(Source.WALLET, 2L, text)

    @Test fun checksSourceBeforeReadingAnything() {
        for (invalid in listOf("", "example", "com.f1soft.esewa.fake", "com.f1soft.ESEWA", "com.f1soft")) {
            assertNull(readApproved(invalid, 1L) { error("Unexpected access") })
        }
        assertEquals(Source.WALLET, readApproved("com.f1soft.esewa", 1L) { "Paid NPR 25" }?.source)
        assertEquals(Source.BANK, readApproved("com.f1soft.nicasiamobilebanking", 1L) { "Debited Rs 1" }?.source)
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
