package np.kharcha

import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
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
fun History(
    rows: List<Entry>,
    review: Boolean,
    actions: LedgerActions,
    filters: Filters,
    onFilters: (Filters) -> Unit,
    add: () -> Unit,
    open: (Entry) -> Unit
) {
    var filtering by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val selection = remember { mutableStateMapOf<Long, Entry>() }
    val save = rememberSaveState()
    val lazyState = androidx.compose.foundation.lazy.rememberLazyListState()
    fun clear() {
        selection.clear()
        selecting = false
        editing = false
        deleting = false
    }
    fun toggle(row: Entry) {
        if (!save.busy) {
            selecting = true
            if (selection.remove(row.id) == null) selection[row.id] = row
        }
    }
    // Drop the previous result synchronously so Select all never targets the old query.
    val groups by key(filters) {
        produceState<Map<LocalDate, List<Entry>>?>(null, rows) {
            value = withContext(Dispatchers.Default) {
                rows.filter(filters::accepts).groupBy { dateOf(it.time) }
            }
        }
    }
    LaunchedEffect(filters) { lazyState.scrollToItem(0) }
    if (filtering) {
        FilterPanel(filters, review, { filtering = false }) {
            onFilters(it)
            filtering = false
        }
        return
    }
    val chosen = selection.values.toList()
    if (editing && chosen.isNotEmpty()) {
        if (chosen.size == 1) EditEntry(chosen.single(), actions, ::clear)
        else BatchEdit(chosen, actions, ::clear)
        return
    }
    BackHandler(selecting) { if (!save.busy) clear() }
    if (deleting) {
        val count = chosen.size
        val question = if (count == 1) "Delete this entry?" else "Delete $count entries?"
        val details = if (count == 1) money(chosen.single().value) + " · " + chosen.single().source.label
            else "Only the $count selected records will be removed."
        Confirm(question, "$details This cannot be undone.", "Delete", { deleting = false }) {
            deleting = false
            save.run {
                actions.deleteMany(chosen)
                clear()
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (selecting) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${chosen.size} selected", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Link("Cancel", ::clear)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val matches = groups.orEmpty().values
                    val all = chosen.isNotEmpty() && chosen.size == matches.sumOf { it.size }
                    Link(if (all) "Clear" else "Select all") {
                        if (!save.busy) {
                            selection.clear()
                            if (!all) matches.forEach { list -> list.forEach { selection[it.id] = it } }
                        }
                    }
                    TextButton(onClick = { editing = true }, enabled = chosen.isNotEmpty() && !save.busy) { Text("Edit") }
                    TextButton(onClick = { deleting = true }, enabled = chosen.isNotEmpty() && !save.busy,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                        Text("Delete")
                    }
                }
                save.Feedback()
            }
            HorizontalDivider()
        }
        LazyColumn(Modifier.fillMaxSize(), state = lazyState, contentPadding = PaddingValues(horizontal = edge, vertical = 12.dp)) {
            if (!selecting) item {
                Title(if (review) "Review" else "Transactions")
                if (review) Caption("These entries do not affect your totals until confirmed.")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val active = filters.copy(text = "") != Filters(state = if (review) State.REVIEW else null)
                    Link(if (active) "Filtered" else "Filters") { filtering = true }
                    if (!review) Link("Add entry", add)
                    if (!groups.isNullOrEmpty()) Link("Select") { selecting = true }
                }
                OutlinedTextField(filters.text, { onFilters(filters.copy(text = it.take(100))) }, singleLine = true,
                    label = { Text("Search transactions") }, modifier = Modifier.fillMaxWidth(), shape = controlShape)
            }
            if (groups == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (groups?.isEmpty() == true) item {
                val constrained = filters != Filters(state = if (review) State.REVIEW else null)
                Empty(
                    when {
                        constrained -> "No matches"
                        review -> "Nothing to review"
                        else -> "No transactions yet"
                    },
                    if (constrained) "Change your search or filters." else "New entries will appear here."
                )
                if (constrained) Link("Clear search and filters") {
                    onFilters(Filters(state = if (review) State.REVIEW else null))
                }
            }
            groups.orEmpty().forEach { (day, entries) ->
                item(key = day.toString()) { Section(day.shortDate()) }
                items(entries, key = { it.id }) { row ->
                    EntryLine(row, if (selecting) row.id in selection else null, { toggle(row) }) {
                        if (selecting) toggle(row) else open(row)
                    }
                }
            }
        }
    }
}

@Composable
fun Details(entry: Entry, actions: LedgerActions, edit: () -> Unit, close: () -> Unit) {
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
        Fact("Origin", when {
            entry.manual -> "Manual"
            entry.batchId != null -> "Statement"
            else -> "Notification"
        })
        if (entry.reference.isNotBlank()) Fact("Reference", entry.reference)
        entry.balance?.let {
            Section("Reported balance")
            Caption(recordedTime(entry.balanceTime ?: entry.time))
            Text(money(it))
            Caption("From the recorded notification. This amount may have changed.")
        }
        if (entry.note.isNotBlank()) {
            Section("Note")
            Text(entry.note)
        }
        EntryActions(entry, actions, edit, close)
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
