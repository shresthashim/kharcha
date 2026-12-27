package np.kharcha

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

private val spaces = Regex("""[\s\p{Z}]+""")
fun merchantKey(name: String) = name.trim().lowercase().replace(spaces, " ")

private val categoryTerms = mapOf(
    Category.FOOD to "cafe|coffee|restaurant|bakery|dining|momo|भोजन|खाजा",
    Category.GROCERIES to "grocer(?:y|ies)|supermarket|mart|तरकारी",
    Category.TRANSPORT to "taxi|bus|fuel|petrol|ride|यातायात",
    Category.SHOPPING to "clothing|fashion|electronics|shoes",
    Category.HEALTH to "clinic|hospital|pharmacy|dental|अस्पताल",
    Category.EDUCATION to "school|college|tuition|university|विद्यालय",
    Category.ENTERTAINMENT to "cinema|movie|theatre",
    Category.INTERNET to "internet|fiber|broadband|telecom|recharge",
    Category.TRAVEL to "hotel|airlines|airways|resort|flights",
    Category.CHARGES to "commission|service fee|bank charge"
).mapValues { Regex("""(?:^|[^\p{L}\p{M}])(?:${it.value})(?=$|[^\p{L}\p{M}])""") }

fun classify(name: String, kind: Kind, learned: Category?): Category {
    if (kind == Kind.FEE) return Category.CHARGES
    if (name.isBlank() || kind.transfer || kind == Kind.INCOME || kind == Kind.CASH) return Category.UNKNOWN
    if (learned != null) return learned
    val normalized = merchantKey(name)
    return categoryTerms.filterValues { it.containsMatchIn(normalized) }.keys.singleOrNull() ?: Category.UNKNOWN
}

data class Dates(val start: LocalDate, val end: LocalDate) {
    init { require(start <= end) }
    val days get() = ChronoUnit.DAYS.between(start, end) + 1
    operator fun contains(date: LocalDate) = !date.isBefore(start) && !date.isAfter(end)
    companion object {
        fun month(today: LocalDate) = Dates(today.withDayOfMonth(1), today)
        fun previous(today: LocalDate): Dates {
            val end = today.withDayOfMonth(1).minusDays(1)
            return Dates(end.withDayOfMonth(1), end)
        }
        fun week(today: LocalDate) = Dates(today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)), today)
        fun year(today: LocalDate) = Dates(today.withDayOfYear(1), today)
    }
}

data class Metrics(
    val dates: Dates,
    val totals: Totals,
    val daily: Map<LocalDate, Long>,
    val categories: Map<Category, Long>,
    val sources: Map<Source, Long>,
    val count: Int
) {
    val average: Long get() = BigDecimal.valueOf(totals.spent)
        .divide(BigDecimal.valueOf(dates.days), 0, RoundingMode.HALF_UP).longValueExact()
    val peak get() = daily.maxByOrNull { it.value }?.takeIf { it.value > 0L }
    val highest get() = categories.maxByOrNull { it.value }?.takeIf { it.value > 0L }

    // Report an explicit comparison only when there are enough positive-spend days.
    val unusual: Boolean get() {
        val high = peak?.value ?: return false
        val others = daily.values.filter { it > 0L }.sortedDescending().drop(1)
        if (others.size < 6) return false
        return BigDecimal.valueOf(high).multiply(BigDecimal(others.size)) >=
            others.fold(BigDecimal.ZERO) { sum, v -> sum + BigDecimal.valueOf(v) } * BigDecimal(3)
    }
}

fun List<Entry>.metrics(period: Dates): Metrics {
    val selected = filter { it.state == State.CONFIRMED && dateOf(it.time) in period }
    val expenses = selected.filter { it.expense != 0L }
    return Metrics(
        period, selected.totals(),
        expenses.groupBy { dateOf(it.time) }.mapValues { it.value.totals().spent }.toSortedMap(),
        expenses.groupBy { it.category }.mapValues { it.value.totals().spent },
        expenses.groupBy { it.source }.mapValues { it.value.totals().spent },
        selected.size
    )
}

data class Overview(
    val today: LocalDate,
    val month: Metrics,
    val week: Totals,
    val previous: Metrics,
    val balances: Map<Source, Entry>,
    val pending: Int
)

fun List<Entry>.overview(today: LocalDate) = Overview(
    today, metrics(Dates.month(today)), metrics(Dates.week(today)).totals, metrics(Dates.previous(today)),
    filter { it.state == State.CONFIRMED && it.balance != null }
        .groupBy { it.source }.mapValues { (_, rows) -> rows.maxBy { it.balanceTime ?: it.time } },
    count { it.state == State.REVIEW }
)

@Entity(tableName = "budgets")
data class Budget(@PrimaryKey val scope: String, val limit: Long) {
    init {
        require(limit in 1..9_999_999_999_999L)
        require(scope == ALL || Category.entries.any { it.name == scope })
    }
    val category: Category? get() = Category.entries.find { it.name == scope }
    fun status(month: Metrics): Usage {
        val used = category?.let { month.categories[it] ?: 0L } ?: month.totals.spent
        return Usage(limit, used)
    }

    companion object { const val ALL = "total" }
}

data class Usage(val limit: Long, val used: Long) {
    val remaining get() = Math.subtractExact(limit, used)
    val percent get() = BigDecimal.valueOf(used).movePointRight(2)
        .divide(BigDecimal.valueOf(limit), 1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
}

data class Filters(
    val text: String = "",
    val start: LocalDate? = null,
    val end: LocalDate? = null,
    val source: Source? = null,
    val kind: Kind? = null,
    val category: Category? = null,
    val state: State? = null,
    val minimum: Long? = null,
    val maximum: Long? = null
) {
    fun accepts(row: Entry): Boolean {
        if (source != null && source != row.source || kind != null && kind != row.kind) return false
        if (category != null && category != row.category || state != null && state != row.state) return false
        if (minimum != null && row.value < minimum || maximum != null && row.value > maximum) return false
        if (start != null && dateOf(row.time) < start || end != null && dateOf(row.time) > end) return false
        val query = text.trim()
        return query.isEmpty() || listOf(
            row.merchant, row.reference, row.category.label, row.kind.label, row.note,
            row.source.label, BigDecimal.valueOf(row.value, 2).toPlainString()
        ).any { it.contains(query, ignoreCase = true) }
    }
}
