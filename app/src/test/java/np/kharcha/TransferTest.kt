package np.kharcha

import org.junit.Assert.*
import org.junit.Test

class TransferTest {
    private val debit = Entry(1, Source.BANK, 1_000_000, 500_000, Kind.FUND, State.REVIEW)
    private val credit = Entry(2, Source.WALLET, 1_010_000, 500_000, Kind.LOAD, State.REVIEW)

    @Test fun matchesEitherArrivalOrder() {
        assertEquals(credit, transferPartner(debit, listOf(credit)))
        assertEquals(debit, transferPartner(credit, listOf(debit)))
        val outgoing = credit.copy(kind = Kind.REMIT)
        val incoming = debit.copy(kind = Kind.SETTLE)
        assertEquals(incoming, transferPartner(outgoing, listOf(incoming)))
    }

    @Test fun requiresMoreThanValueAndDirection() {
        val payment = debit.copy(kind = Kind.PAYMENT, state = State.CONFIRMED)
        val income = credit.copy(kind = Kind.INCOME, state = State.CONFIRMED)
        assertNull(transferPartner(payment, listOf(income)))
        assertNull(transferPartner(debit, listOf(income)))
        assertNull(transferPartner(debit, listOf(credit, credit.copy(id = 3))))
        for (other in listOf(
            credit.copy(time = 1_120_001), credit.copy(source = Source.BANK), credit.copy(value = 5),
            credit.copy(kind = Kind.REFUND), credit.copy(state = State.EXCLUDED), credit.copy(corrected = true),
            credit.copy(possibleDuplicate = true)
        )) assertNull(transferPartner(debit, listOf(other)))
    }

    @Test fun referencesResolveAmbiguityWithoutOverridingTimeOrDirection() {
        val row = debit.copy(reference = "DEMO")
        val matching = credit.copy(reference = "demo", time = 1_600_000)
        assertEquals(matching, transferPartner(row, listOf(credit, matching)))
        assertNull(transferPartner(row, listOf(credit.copy(reference = "OTHER"))))
        assertNull(transferPartner(row, listOf(matching.copy(time = 1_600_001))))
        assertNull(transferPartner(row, listOf(matching.copy(kind = Kind.PAYMENT))))
    }

    @Test fun topUpDoesNotInflateIncomeOrExpenses() {
        val rows = listOf(
            debit.copy(kind = Kind.MOVE_OUT, state = State.CONFIRMED),
            credit.copy(kind = Kind.MOVE_IN, state = State.CONFIRMED),
            credit.copy(kind = Kind.PAYMENT, state = State.CONFIRMED, value = 120_000)
        )
        assertEquals(Totals(spent = 120_000), rows.totals())
        assertEquals(-120_000L, rows.totals().net)
    }

    @Test fun refundsOffsetExpensesAndCashIsSeparate() {
        fun entry(kind: Kind, value: Long) = debit.copy(kind = kind, value = value, state = State.CONFIRMED)
        val rows = listOf(entry(Kind.PAYMENT, 10000), entry(Kind.FEE, 50), entry(Kind.REFUND, 1500),
            entry(Kind.INCOME, 15000), entry(Kind.CASH, 5000), debit.copy(kind = Kind.PAYMENT),
            credit.copy(kind = Kind.INCOME, state = State.EXCLUDED))
        assertEquals(Totals(8550, 15000, 5000, 1500), rows.totals())
        assertEquals(1450L, rows.totals().net)
    }
}
