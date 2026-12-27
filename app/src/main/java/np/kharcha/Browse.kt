package np.kharcha

import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
    val selection = remember(filters) { mutableStateMapOf<Long, Entry>() }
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
            save.run(::clear) { actions.deleteMany(chosen) }
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (selecting) {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(horizontal = 16.dp, vertical = 6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${chosen.size} selected", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = ::clear, enabled = !save.busy) { Text("Cancel") }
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
                    val icons = LocalDensity.current.fontScale <= 1.05f
                    val compact = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    FilledTonalButton(onClick = { editing = true }, enabled = chosen.isNotEmpty() && !save.busy,
                        shape = controlShape, contentPadding = compact) {
                        if (icons) {
                            Symbol(R.drawable.ic_pencil, 16.dp)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Edit")
                    }
                    FilledTonalButton(onClick = { deleting = true }, enabled = chosen.isNotEmpty() && !save.busy,
                        shape = controlShape, contentPadding = compact,
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer)) {
                        if (icons) {
                            Symbol(R.drawable.ic_trash_2, 16.dp)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Delete")
                    }
                }
                save.Feedback()
            }
            HorizontalDivider()
        }
        LazyColumn(Modifier.fillMaxSize(), state = lazyState, contentPadding = PaddingValues(horizontal = edge, vertical = 12.dp)) {
            if (!selecting) item {
                Column {
                    val active = filters.copy(text = "") != Filters(state = if (review) State.REVIEW else null)
                    val large = LocalDensity.current.fontScale > 1.08f
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val compact = maxWidth < 312.dp || large
                        Column {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween) {
                                Title(if (review) "Review" else "Transactions")
                                if (!compact && !review) AddButton(add)
                            }
                            if (review) Caption("These entries do not affect totals until confirmed.")
                            Spacer(Modifier.height(14.dp))
                            OutlinedTextField(filters.text, { onFilters(filters.copy(text = it.take(100))) },
                                singleLine = true, label = { Text("Search transactions") },
                                modifier = Modifier.fillMaxWidth(), shape = controlShape,
                                colors = inputPalette(),
                                leadingIcon = { Symbol(R.drawable.ic_search, 19.dp) },
                                trailingIcon = if (filters.text.isEmpty()) null else {
                                    { IconButton(onClick = { onFilters(filters.copy(text = "")) }) {
                                        Symbol(R.drawable.ic_x, 18.dp, description = "Clear search")
                                    } }
                                })
                            if (large && !review) {
                                Spacer(Modifier.height(12.dp))
                                AddButton(add)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { filtering = true }, contentPadding = PaddingValues(4.dp)) {
                                    if (!compact || review) {
                                        Symbol(R.drawable.ic_sliders_horizontal, 16.dp)
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(if (active) "Filtered" else "Filters")
                                }
                                if (compact && !large && !review) Link("Add entry", add)
                                if (!groups.isNullOrEmpty()) TextButton(onClick = { selecting = true },
                                    contentPadding = PaddingValues(4.dp)) {
                                    if (!compact || review) {
                                        Symbol(R.drawable.ic_list_checks, 18.dp)
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text("Select")
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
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
                item(key = day.toString()) {
                    Text(day.shortDate(), Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() },
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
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
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Emblem(entry.mark(), 60.dp)
            Title(entry.merchant.ifBlank { entry.kind.label })
            Caption(recordedTime(entry.time) + " · Nepal time")
            Amount(entry.value)
        }
        Section("Record")
        SurfaceGroup {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Caption("Source", Modifier.weight(1f))
                    SourceMark(entry.source, 24.dp)
                    Text(entry.source.label, style = MaterialTheme.typography.titleSmall)
                }
                Spacer(Modifier.height(4.dp))
                Fact("Type", entry.kind.label)
                Fact("Category", entry.category.label)
                HorizontalDivider()
                Fact("Status", entry.state.label())
                Fact("Origin", when {
                    entry.manual -> "Manual"
                    entry.batchId != null -> "Statement"
                    else -> "Notification"
                })
                if (entry.reference.isNotBlank()) Fact("Reference", entry.reference)
            }
        }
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
