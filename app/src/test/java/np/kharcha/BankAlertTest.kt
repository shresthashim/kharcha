package np.kharcha

import np.kharcha.AlertFixture.BODY
import np.kharcha.AlertFixture.SENDER
import np.kharcha.AlertFixture.credit
import np.kharcha.AlertFixture.debit
import np.kharcha.AlertFixture.debitBody
import np.kharcha.AlertFixture.time
import org.junit.Assert.*
import org.junit.Test

class BankAlertTest {
    @Test fun exactLabelOnly() {
        assertTrue(BankAlert.sender(SENDER))
        assertTrue(BankAlert.sender("\u200e$SENDER\u200e"))
        for (invalid in listOf(null, "", "NICA", "NICA_ALERT (2)", "nica_alert", "NICA_ALERTS",
            "NICA_ALERT • 3 messages", "NICA ALERT", "NICА_ALERT", "NICA_\u200bALERT", "X-NICA_ALERT")) {
            assertFalse(BankAlert.sender(invalid))
        }
    }

    @Test fun retainsOnlyTheBankTimeAndAmountInPaisa() {
        assertEquals(credit, BankAlert.parse(BODY, time))
        assertEquals(credit, BankAlert.parse(BODY.replace("\n", "\\\r\n"), time + 3600_000))
        val alternate = BODY.replace("###", "****").replace("125.50", "3,501.25")
            .replace(" ", "\u00a0").replace("Credited", "CREDITED")
        assertEquals(credit.copy(value = 350125L), BankAlert.parse(alternate, time + 10))
        assertEquals(credit, providerPreview(Source.BANK, time + 25000, "MoBank", BODY, ""))
    }

    @Test fun rejectsRedactedMalformedOrFutureCredits() {
        assertNull(BankAlert.parse(BODY, time - 1))
        for (bad in listOf(
            "New message", "Credited NPR 125.50", BODY.dropLast(3), BODY.substringBefore("Remarks"),
            "Forwarded $BODY", "$BODY $BODY", BODY.replace("###", "000"), BODY.replace("###", ""),
            BODY.replace("Credited", "Authorized"), BODY.replace("NPR", "USD"), BODY.replace("125.50", "0.00"),
            BODY.replace("125.50", "1,2.99"), BODY.replace("125.50", "1.001"), BODY.replace("125.50", "-20"),
            BODY.replace("10/01/2025", "31/02/2025"), BODY.replace("09:10:11", "24:01:01"),
            BODY.replace("DEMO", "x".repeat(1500)), BODY.replace("BANK", "CARD")
        )) assertNull(BankAlert.parse(bad, time + 1000))
    }

    @Test fun rejectsSensitivePromotionalAndMixedActivity() {
        for (unsafe in listOf(
            "OTP", "O.T.P.", "MPIN", "Verification", "One-time password", "secret", "Pending", "not credited",
            "Reversed", "Credited", "NPR 900", "NPR900", "Rs. 30", "Fee", "Offer", "Refunded",
            "Your account was debited", "http://example.invalid/", "USD 10", "Login", "failed"
        )) assertNull(BankAlert.parse(BODY.replace("DEMO", unsafe), time))
    }

    @Test fun debitsAndCreditsUseTheBankDirectionInsteadOfTheNotificationTitle() {
        assertEquals(debit, BankAlert.parse(debitBody, time))
        assertEquals(debit, BankAlert.parse(debitBody.replace("Debited by", "debited with"), time))
        assertEquals(credit, BankAlert.parse(BODY.replace("Credited", "credited"), time))
        assertEquals(debit, providerPreview(Source.BANK, time + 3600_000, "MoBank", debitBody, ""))
        assertEquals(Kind.QR, BankAlert.parse(debitBody.replace("DEMO", "QR"), time)?.kind)
        assertEquals(Kind.CASH, BankAlert.parse(debitBody.replace("DEMO", "ATM"), time)?.kind)
        assertEquals(credit.copy(kind = Kind.SETTLE, state = State.REVIEW),
            BankAlert.parse(BODY.replace("DEMO", "From eSewa"), time))
        assertEquals(debit.copy(kind = Kind.FUND, state = State.REVIEW),
            BankAlert.parse(debitBody.replace("DEMO", "ESEWA_LOAD"), time))
        assertNull(BankAlert.parse(debitBody.replace("DEMO", "credited"), time))
        assertNull(BankAlert.parse(debitBody.replace("Debited", "not debited"), time))
        assertNull(BankAlert.parse(debitBody.replace("DEMO", "OTP"), time))
    }

    @Test fun matchingTruncationOnly() {
        assertTrue(BankAlert.consistent(BODY.take(45) + "…", BODY))
        assertTrue(BankAlert.consistent(BODY.replace("\n", " "), BODY))
        assertFalse(BankAlert.consistent(BODY.replace("125", "100"), BODY))
        assertFalse(BankAlert.consistent("OTP", BODY))
        assertFalse(BankAlert.consistent("New message", BODY))
    }

    @Test fun stackedAndroidMessagesPreviewsUseOnlyTheLatestCompleteAlert() {
        val stack = "$BODY\n$debitBody"
        assertEquals(debit, BankAlert.fromPreviews(debitBody, stack, null, time))
        assertEquals(debit, BankAlert.fromPreviews(debitBody, "$BODY\n".repeat(12) + debitBody, null, time))
        assertNull(BankAlert.fromPreviews(debitBody, "$BODY\n".repeat(50) + debitBody, null, time))
        assertEquals(debit, BankAlert.fromPreviews(debitBody, stack, debitBody, time))
        assertNull(BankAlert.fromPreviews(BODY, stack, null, time))
        assertNull(BankAlert.fromPreviews("", stack, null, time))
        assertNull(BankAlert.fromPreviews(debitBody, "OTP\n$debitBody", null, time))
        assertNull(BankAlert.fromPreviews(debitBody, BODY, null, time))
        assertNull(BankAlert.fromPreviews("Hidden", stack, null, time))
        assertNull(BankAlert.fromPreviews(debitBody, stack, BODY, time))
    }
}
