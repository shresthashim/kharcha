package np.kharcha

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
fun Home(view: Dashboard, access: Access, status: Connection, bankAlertApp: String? = null, navigate: (String) -> Unit) {
    val report = view.summary
    val month = report.month
    val rows = view.data.rows
    val tracking = when {
        !access.granted -> "Notification access off"
        !status.connected -> "Listener disconnected"
        status.captureFailed || status.recoveryFailed -> "Check tracking"
        access.restricted -> "Background restricted"
        bankAlertApp != null && bankAlertApp != access.messagingApp -> "Bank alerts paused"
        access.available.isEmpty() && bankAlertApp == null ->
            if (access.messagingApp != null) "Set up NIC ASIA text alerts" else "No supported apps found"
        view.data.lastSeen.isEmpty() && status.lastBankAlert == null -> "Waiting for detection"
        else -> "Listener connected"
    }
    Page {
        if (LocalDensity.current.fontScale > 1.18f) {
            Brand()
            Spacer(Modifier.height(12.dp))
            AddButton { navigate("add") }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Brand()
                AddButton { navigate("add") }
            }
        }
        Row(Modifier.fillMaxWidth().clickable { navigate("tracking") }.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val dot = when {
                tracking == "Listener connected" -> MaterialTheme.colorScheme.primary
                !access.granted -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> Accent.AMBER.ink()
            }
            Box(Modifier.size(7.dp).background(dot, CircleShape))
            Text(tracking, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Symbol(R.drawable.ic_chevron_right, 16.dp, MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (rows.isEmpty()) {
            EmeraldSurface {
                Column {
                    Column(Modifier.padding(start = 20.dp, top = 20.dp, end = 20.dp)) {
                        Text(report.today.monthLabel(), style = MaterialTheme.typography.labelLarge, color = ice)
                        Spacer(Modifier.height(8.dp))
                        Text("Your ledger is empty", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        Spacer(Modifier.height(6.dp))
                        Text("Your monthly spending will appear here after your first entry.",
                            style = MaterialTheme.typography.bodyMedium, color = Color(0xFFD1EEE2))
                    }
                    Peaks(Modifier.fillMaxWidth().height(134.dp))
                }
            }
            Section("Start tracking")
            SurfaceGroup {
                Shortcut(R.drawable.ic_pencil, "Record a payment", "Add cash, income or an expense.") { navigate("add") }
                HorizontalDivider(Modifier.padding(start = 48.dp))
                Shortcut(R.drawable.ic_file_down, stringResource(R.string.statement_import),
                    stringResource(R.string.import_sources)) { navigate("documents") }
                HorizontalDivider(Modifier.padding(start = 48.dp))
                Shortcut(R.drawable.ic_activity, "Automatic detection", "eSewa and NIC ASIA alerts") { navigate("tracking") }
            }
            Spacer(Modifier.height(16.dp))
            if (!access.granted) AccessButton(false) else Link("Check tracking health") { navigate("tracking") }
            return@Page
        }
        SpendingPanel(report) { navigate("analytics") }
        if (report.pending > 0) {
            Shortcut(R.drawable.ic_circle_alert, "Review " + report.pending + if (report.pending == 1) " entry" else " entries",
                "Excluded from totals until confirmed") { navigate("review") }
        }
        Spacer(Modifier.height(12.dp))
        SurfaceGroup {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Fact("Today", money(month.daily[report.today] ?: 0L))
                HorizontalDivider(thickness = .5.dp)
                Fact("This week", money(report.week.spent))
            }
        }
        view.data.budgets.forEach { budget ->
            val remaining = budget.status(month).remaining
            if (remaining < 0L) {
                Text((budget.category?.label ?: "Monthly spending") + " over limit by " + money(-remaining),
                    Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.error)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Text("Recent entries", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Link("See all") { navigate("history") }
        }
        rows.take(4).forEach { row -> EntryLine(row) { navigate("entry/" + row.id) } }
        Section("Spending by source")
        SurfaceGroup {
            Source.entries.forEach { source ->
                Row(Modifier.padding(horizontal = 16.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SourceMark(source, 28.dp)
                    Fact(source.label, money(month.sources[source] ?: 0))
                }
            }
        }
        if (month.categories.isNotEmpty()) {
            Section("Top categories")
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val mark = category.mark()
            Emblem(mark, 36.dp)
            Column(Modifier.weight(1f)) { ProgressLine(category.label, value, highest, mark.second.ink()) }
        }
    }
}
