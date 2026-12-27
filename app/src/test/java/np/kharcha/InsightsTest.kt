package np.kharcha

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class InsightsTest {
    private val today = LocalDate.of(2024, 3, 2)
    private fun row(day: LocalDate, amount: Long, kind: Kind = Kind.PAYMENT) = Entry(
        source = Source.WALLET, time = day.atStartOfDay(kathmandu).toInstant().toEpochMilli(),
        value = amount, kind = kind, state = State.CONFIRMED, category = Category.FOOD,
        merchant = "Test Cafe"
    )

    @Test fun kathmanduMidnightAndLeapYear() {
        val midnight = Instant.parse("2024-02-29T18:15:00Z").toEpochMilli()
        assertEquals(LocalDate.of(2024, 3, 1), dateOf(midnight))
        assertEquals(LocalDate.of(2024, 2, 29), dateOf(midnight - 1))
        assertEquals(29L, Dates.previous(today).days)
        assertEquals(7L, Dates.week(today).days)
        assertEquals(62L, Dates.year(today).days)
    }

    @Test fun reportingIncludesOnlyConfirmedValuesAndObservedBalances() {
        val rows = listOf(
            row(today, 101).copy(balance = 40L), row(today.minusDays(1), 100).copy(balance = 50L),
            row(today.minusDays(2), 70), row(today, 50, Kind.INCOME),
            row(today, 700).copy(state = State.REVIEW, balance = 900),
            row(today, 2000).copy(state = State.EXCLUDED)
        )
        val report = rows.overview(today)
        assertEquals(101L, report.month.average)
        assertEquals(201L, report.month.totals.spent)
        assertEquals(50L, report.month.totals.income)
        assertEquals(70L, report.previous.totals.spent)
        assertEquals(271L, report.week.spent)
        assertEquals(1, report.pending)
        assertEquals(40L, report.balances[Source.WALLET]?.balance)
        assertEquals(Category.FOOD, report.month.highest?.key)
        assertEquals(today, report.month.peak?.key)
        assertEquals(201L, report.month.sources[Source.WALLET])
    }

    @Test fun categoryLearningTakesPrecedenceOverSingleKeyword() {
        assertEquals(Category.FOOD, classify("Demo Cafe", Kind.QR, null))
        assertEquals(Category.HEALTH, classify("Demo Pharmacy", Kind.PAYMENT, null))
        assertEquals(Category.UNKNOWN, classify("Cafe Pharmacy", Kind.QR, null))
        assertEquals(Category.UNKNOWN, classify("Unclear", Kind.QR, null))
        assertEquals(Category.FAMILY, classify("Demo Cafe", Kind.QR, Category.FAMILY))
        assertEquals(Category.CHARGES, classify("", Kind.FEE, null))
        assertEquals("demo cafe", merchantKey(" Demo   CAFE "))
    }

    @Test fun budgetsSeparateCategoriesAndAccountForRefunds() {
        val rows = listOf(
            row(today, 12000), row(today, 1500, Kind.REFUND),
            row(today, 9500).copy(category = Category.HEALTH)
        )
        val metrics = rows.metrics(Dates.month(today))
        val budget = Budget(Category.FOOD.name, 10000L).status(metrics)
        assertEquals("105", budget.percent)
        assertEquals(-500L, budget.remaining)
        assertEquals(20000L, Budget(Budget.ALL, 25000).status(metrics).used)
        assertEquals(0L, Budget(Category.TRAVEL.name, 80).status(metrics).used)
        assertThrows(IllegalArgumentException::class.java) { Budget(Budget.ALL, 0) }
    }

    @Test fun historyFiltersAreInclusiveAndComposable() {
        val row = row(today, 1000).copy(note = "Synthetic breakfast")
        val filter = Filters(
            text = "BREAKFAST", start = today, end = today, source = row.source, kind = row.kind,
            category = row.category, state = row.state, minimum = 1000, maximum = 1000
        )
        assertTrue(filter.accepts(row))
        assertFalse(filter.copy(end = today.minusDays(1)).accepts(row))
        assertFalse(filter.copy(source = Source.BANK).accepts(row))
        assertFalse(filter.copy(category = Category.TRAVEL).accepts(row))
        assertFalse(filter.copy(maximum = 999).accepts(row))
        assertFalse(filter.copy(minimum = 1001).accepts(row))
        assertFalse(filter.copy(kind = Kind.REFUND).accepts(row))
        assertFalse(filter.copy(state = State.REVIEW).accepts(row))
    }

    @Test fun spikeNeedsSixOtherRecordedSpendingDays() {
        val range = Dates.year(today)
        val history = (1L..6L).map { row(today.minusDays(it), 100) }
        assertFalse((history.take(5) + row(today, 800)).metrics(range).unusual)
        assertFalse((history + row(today, 299)).metrics(range).unusual)
        assertTrue((history + row(today, 300)).metrics(range).unusual)
    }
}
