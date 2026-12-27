package np.kharcha

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun Home(view: Dashboard, access: Access, status: Connection, navigate: (String) -> Unit) {
    val report = view.summary
    val month = report.month
    val rows = view.data.rows
    val tracking = when {
        !access.granted -> "Notification access off"
        !status.connected -> "Listener disconnected"
        status.captureFailed || status.recoveryFailed -> "Check tracking"
        access.restricted -> "Background restricted"
        access.available.isEmpty() -> "No supported apps found"
        view.data.lastSeen.isEmpty() -> "Waiting for first detection"
        else -> "Listener connected"
    }
    Page {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(report.today.monthLabel(), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Link("Add entry") { navigate("add") }
        }
        Text(tracking, Modifier.fillMaxWidth().clickable { navigate("tracking") }
            .heightIn(min = 48.dp).padding(vertical = 12.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        HorizontalDivider()
        if (report.pending > 0) Link("Review " + report.pending + if (report.pending == 1) " entry" else " entries") {
            navigate("review")
        }
        if (rows.isEmpty()) {
            Empty("Your ledger is empty", "Add a payment by hand or enable detection for eSewa and NIC ASIA.")
            if (!access.granted) AccessButton(false) else Link("Check tracking health") { navigate("tracking") }
            return@Page
        }
        Spacer(Modifier.height(16.dp))
        Caption("Spent this month")
        Amount(month.totals.spent)
        Spacer(Modifier.height(8.dp))
        if (report.previous.count > 0) {
            val change = month.totals.spent - report.previous.totals.spent
            val comparison = when {
                change == 0L -> "Same as last month"
                change > 0L -> money(change) + " more than last month"
                else -> money(-change) + " less than last month"
            }
            Caption(comparison)
        } else Caption("No records for last month")
        Spacer(Modifier.height(20.dp))
        Trend(month)
        Spacer(Modifier.height(12.dp))
        Fact("Today", money(month.daily[report.today] ?: 0L))
        Fact("This week", money(report.week.spent))
        Fact("Monthly income", money(month.totals.income))
        Fact("Net cash flow", money(month.totals.net))
        view.data.budgets.forEach { budget ->
            val remaining = budget.status(month).remaining
            if (remaining < 0L) {
                Text((budget.category?.label ?: "Monthly spending") + " over limit by " + money(-remaining),
                    Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.error)
            }
        }
        HorizontalDivider(Modifier.padding(top = 12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Text("Recent entries", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Link("See all") { navigate("history") }
        }
        rows.take(4).forEach { row -> EntryLine(row) { navigate("entry/" + row.id) } }
        Section("Spending by source")
        Source.entries.forEach { Fact(it.label, money(month.sources[it] ?: 0)) }
        if (month.categories.isNotEmpty()) {
            Section("Top categories")
            month.highest?.let { Caption("Highest spending · " + it.key.label) }
            Breakdown(month, 3)
        }
        Link("See analytics") { navigate("analytics") }
        if (report.balances.isNotEmpty()) {
            Section("Reported balances")
            Caption("From past notifications. These amounts may have changed.")
            report.balances.forEach { (source, row) ->
                Fact(source.label, money(checkNotNull(row.balance)))
                Caption(recordedTime(row.balanceTime ?: row.time))
            }
        }
        Spacer(Modifier.height(16.dp))
        Caption("Totals use confirmed records only. Missing notifications can leave gaps.")
    }
}

@Composable
fun Breakdown(report: Metrics, limit: Int = Int.MAX_VALUE) {
    val highest = report.highest?.value ?: 0L
    report.categories.toList().sortedByDescending { it.second }.take(limit).forEach { (category, value) ->
        ProgressLine(category.label, value, highest)
    }
}
