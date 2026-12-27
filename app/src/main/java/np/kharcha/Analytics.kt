package np.kharcha

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Title("Analytics") }
            if (LocalDensity.current.fontScale < 1.15f) Link("Monthly limits", budgets)
        }
        if (LocalDensity.current.fontScale >= 1.15f) Link("Monthly limits", budgets)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Symbol(R.drawable.ic_calendar_days, 22.dp, MaterialTheme.colorScheme.primary)
            Choice("Period", period, RangeChoice.entries, { it.label }) { period = it }
        }
        if (period == RangeChoice.CUSTOM) {
            Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DayField("From", from) { from = it }
                DayField("Through", through) { through = it }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (dates == null) {
            Text("Enter a valid range ending on or before today.", color = MaterialTheme.colorScheme.error)
            return@Page
        }
        val metrics = result
        if (metrics == null || metrics.dates != dates) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            return@Page
        }
        if (metrics.count == 0) {
            Empty("No confirmed records", "Spending and income will appear after payments are confirmed.")
            return@Page
        }
        SurfaceGroup {
            Column(Modifier.padding(16.dp)) {
                Caption("Net spending")
                Amount(metrics.totals.spent)
                Spacer(Modifier.height(12.dp))
                Trend(metrics)
            }
        }
        Spacer(Modifier.height(12.dp))
        Fact("Daily average", money(metrics.average))
        HorizontalDivider()
        metrics.peak?.let { Fact("Highest day · " + it.key.shortDate(), money(it.value)) }
        if (metrics.unusual) Caption("Your highest day was at least three times the average of your other spending days.")
        if (period == RangeChoice.MONTH && view.summary.previous.count > 0) {
            Fact("Last month", money(view.summary.previous.totals.spent))
            Fact("Change so far", money(metrics.totals.spent - view.summary.previous.totals.spent))
        }
        Section("Cash flow")
        SurfaceGroup {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                with(metrics.totals) {
                    Fact("Income", money(income))
                    Fact("Refunds", money(refunds))
                    Fact("Cash withdrawals", money(cash))
                    HorizontalDivider()
                    Fact("Net cash flow", money(net))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Caption("Refunds reduce spending. Withdrawals reduce tracked cash flow separately. Internal transfers are excluded.")
        if (metrics.categories.isNotEmpty()) {
            Section("By category")
            Breakdown(metrics)
        }
        Section("By source")
        Source.entries.forEach { source ->
            Row(verticalAlignment = Alignment.CenterVertically,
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
        Emblem(R.drawable.ic_target to Accent.MINT, 52.dp)
        Spacer(Modifier.height(12.dp))
        Title("Monthly limits")
        Spacer(Modifier.height(4.dp))
        Caption("Limits repeat each month. Warnings appear here and on Home.")
        Section(view.summary.today.monthLabel())
        if (view.data.budgets.isEmpty()) Caption("No limits set")
        view.data.budgets.sortedBy { it.category?.ordinal ?: -1 }.forEach { budget ->
            val usage = budget.status(view.summary.month)
            SurfaceGroup {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    val ink = if (usage.remaining < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    ProgressLine(budget.category?.label ?: "All spending", usage.used, budget.limit, ink)
                    Caption(usage.percent + "% of " + money(budget.limit))
                    Text(if (usage.remaining < 0) "Over limit by " + money(-usage.remaining)
                        else money(usage.remaining) + " left", color = ink, style = MaterialTheme.typography.titleMedium)
                    Row {
                        Link("Edit limit") {
                            scope = budget.category
                            text = decimal(budget.limit)
                            coroutineScope.launch { editor.bringIntoView() }
                        }
                        Link("Remove") { removal = budget }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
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
