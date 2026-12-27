package np.kharcha

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class RangeChoice(val label: String) {
    DAY("Today"), WEEK("This week"), MONTH("This month"), LAST("Last month"), YEAR("This year"), CUSTOM("Custom dates")
}

@Composable
fun Analytics(view: Dashboard, budgets: () -> Unit) {
    val today = view.summary.today
    var period by remember { mutableStateOf(RangeChoice.MONTH) }
    var from by remember { mutableStateOf(today.withDayOfMonth(1).toString()) }
    var through by remember { mutableStateOf(today.toString()) }
    val start = parseDay(from)
    val end = parseDay(through)
    val dates = when (period) {
        RangeChoice.DAY -> Dates(today, today)
        RangeChoice.WEEK -> Dates.week(today)
        RangeChoice.MONTH -> Dates.month(today)
        RangeChoice.LAST -> Dates.previous(today)
        RangeChoice.YEAR -> Dates.year(today)
        RangeChoice.CUSTOM -> if (start != null && end != null && start <= end && end <= today)
            Dates(start, end) else null
    }
    val result by produceState<Metrics?>(view.summary.month, dates, view.data.rows) {
        value = when (dates) {
            null -> null
            view.summary.month.dates -> view.summary.month
            view.summary.previous.dates -> view.summary.previous
            else -> withContext(Dispatchers.Default) { view.data.rows.metrics(dates) }
        }
    }
    Page {
        Title("Analytics")
        Choice("Period", period, RangeChoice.entries, { it.label }) { period = it }
        if (period == RangeChoice.CUSTOM) {
            Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DayField("From", from) { from = it }
                DayField("Through", through) { through = it }
            }
        }
        Link("Monthly limits", budgets)
        if (dates == null) {
            Text("Enter a valid range ending on or before today.", color = MaterialTheme.colorScheme.error)
            return@Page
        }
        val metrics = result
        if (metrics == null || metrics.dates != dates) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            return@Page
        }
        Caption(dates.start.shortDate() + " – " + dates.end.shortDate())
        if (metrics.count == 0) {
            Empty("No confirmed records", "Spending and income will appear after payments are confirmed.")
            return@Page
        }
        Section("Net spending")
        Amount(metrics.totals.spent)
        Spacer(Modifier.height(16.dp))
        Trend(metrics)
        Fact("Daily average", money(metrics.average))
        metrics.peak?.let { Fact("Highest day · " + it.key.shortDate(), money(it.value)) }
        if (metrics.unusual) Caption("The highest day reached at least three times the average of other spending days.")
        if (period == RangeChoice.MONTH && view.summary.previous.count > 0) {
            Fact("Last month", money(view.summary.previous.totals.spent))
            Fact("Change so far", money(metrics.totals.spent - view.summary.previous.totals.spent))
        }
        Section("Cash flow")
        with(metrics.totals) {
            Fact("Income", money(income))
            Fact("Refunds", money(refunds))
            Fact("Cash withdrawals", money(cash))
            Fact("Net cash flow", money(net))
        }
        Caption("Refunds reduce spending. Withdrawals reduce tracked cash flow separately. Internal transfers are excluded.")
        if (metrics.categories.isNotEmpty()) {
            Section("By category")
            Breakdown(metrics)
        }
        Section("By source")
        Source.entries.forEach { source ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SourceMark(source, 28.dp)
                Fact(source.label, money(metrics.sources[source] ?: 0L))
            }
        }
        Spacer(Modifier.height(16.dp))
        Caption("Only confirmed records are included. Missed transactions can change these totals.")
    }
}

@Composable
fun Budgets(view: Dashboard, actions: LedgerActions) {
    var scope by remember { mutableStateOf<Category?>(null) }
    val existing = view.data.budgets.firstOrNull { it.category == scope }
    var text by remember(scope, existing) { mutableStateOf(existing?.limit?.let(::decimal).orEmpty()) }
    val amount = paisa(text)
    val save = rememberSaveState()
    val coroutineScope = rememberCoroutineScope()
    val editor = remember { BringIntoViewRequester() }
    var removal by remember { mutableStateOf<Budget?>(null) }
    removal?.let { limit ->
        Confirm("Remove this limit?", "Your entries and categories will remain unchanged.", "Remove", { removal = null }) {
            removal = null
            save.run { actions.removeBudget(limit) }
        }
    }
    Page {
        Title("Monthly limits")
        Caption("Optional limits repeat each calendar month. Warnings appear here and on Home.")
        Section(view.summary.today.monthLabel())
        if (view.data.budgets.isEmpty()) Caption("No limits set")
        view.data.budgets.sortedBy { it.category?.ordinal ?: -1 }.forEach { budget ->
            val usage = budget.status(view.summary.month)
            ProgressLine(budget.category?.label ?: "All spending", usage.used, budget.limit)
            Caption(usage.percent + "% of " + money(budget.limit))
            if (usage.remaining < 0) {
                Text("Over limit by " + money(-usage.remaining), color = MaterialTheme.colorScheme.error)
            } else {
                Text(money(usage.remaining) + " left")
            }
            Row {
                Link("Edit limit") {
                    scope = budget.category
                    text = decimal(budget.limit)
                    coroutineScope.launch { editor.bringIntoView() }
                }
                Link("Remove") { removal = budget }
            }
            HorizontalDivider()
        }
        Column(Modifier.bringIntoViewRequester(editor)) {
            Section(if (existing == null) "New limit" else "Update limit")
            OptionalChoice("Applies to", scope, Category.entries, "All spending", { it.label }) { scope = it }
            Spacer(Modifier.height(12.dp))
            Field("Monthly limit in NPR", text, 20, true) { text = it }
            if (text.isNotBlank() && amount == null) Text("Enter a positive NPR amount.", color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(12.dp))
            save.Feedback()
            Primary("Save limit", amount != null && !save.busy && amount != existing?.limit) {
                if (amount != null) save.run { actions.saveBudget(Budget(scope?.name ?: Budget.ALL, amount)) }
            }
        }
    }
}
