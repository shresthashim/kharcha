package np.kharcha

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun History(rows: List<Entry>, review: Boolean, open: (Entry) -> Unit) {
    // Keep search text and private notes out of the saved-state bundle.
    var query by remember { mutableStateOf("") }
    val filters = Filters(text = query, state = if (review) State.REVIEW else null)
    val groups by produceState<Map<LocalDate, List<Entry>>?>(null, rows, filters) {
        value = withContext(Dispatchers.Default) {
            rows.filter(filters::accepts).groupBy { dateOf(it.time) }
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = edge, vertical = 16.dp)) {
        item {
            Title(if (review) "Review" else "Transactions")
            if (review) Caption("These entries do not affect your totals until confirmed.")
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(query, { query = it.take(100) }, singleLine = true,
                label = { Text("Search transactions") }, modifier = Modifier.fillMaxWidth(), shape = controlShape)
        }
        if (groups == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (groups?.isEmpty() == true) item {
            Empty(
                when {
                    query.isNotEmpty() -> "No matches"
                    review -> "Nothing to review"
                    else -> "No transactions yet"
                },
                if (query.isNotEmpty()) "Try a different name or amount." else "New entries will appear here."
            )
        }
        groups.orEmpty().forEach { (day, entries) ->
            item(key = day.toString()) { Section(day.shortDate()) }
            items(entries, key = { it.id }) { entry -> EntryLine(entry) { open(entry) } }
        }
    }
}

@Composable
fun Details(entry: Entry) {
    Page {
        Title(entry.merchant.ifBlank { entry.kind.label })
        Caption(recordedTime(entry.time) + " · Nepal time")
        Spacer(Modifier.height(16.dp))
        Amount(entry.value)
        Section("Record")
        Fact("Source", entry.source.label)
        Fact("Type", entry.kind.label)
        Fact("Category", entry.category.label)
        Fact("Status", entry.state.name.lowercase().replaceFirstChar { it.uppercase() })
        Fact("Origin", if (entry.batchId == null) "Notification" else "Statement")
        if (entry.reference.isNotBlank()) Fact("Reference", entry.reference)
        entry.balance?.let {
            Section("Balance reported at this time")
            Text(money(it))
            Caption("From the recorded notification. This amount may have changed.")
        }
        if (entry.note.isNotBlank()) {
            Section("Note")
            Text(entry.note)
        }
    }
}

@Composable
fun Analytics(view: Dashboard) {
    val metrics = view.summary.month
    Page {
        Title("Analytics")
        Caption(metrics.dates.start.shortDate() + " – " + metrics.dates.end.shortDate())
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
        Section("Cash flow")
        with(metrics.totals) {
            Fact("Income", money(income))
            Fact("Refunds", money(refunds))
            Fact("ATM withdrawals", money(cash))
            Fact("Net cash flow", money(net))
        }
        Caption("Refunds reduce spending. Withdrawals reduce tracked cash flow separately. Internal transfers are excluded.")
        Section("By category")
        Breakdown(metrics)
        Section("By source")
        Source.entries.forEach { Fact(it.label, money(metrics.sources[it] ?: 0L)) }
        Spacer(Modifier.height(16.dp))
        Caption("Only confirmed records are included. Missed transactions can change these totals.")
    }
}
