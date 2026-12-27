package np.kharcha

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun FilterPanel(initial: Filters, review: Boolean, cancel: () -> Unit, apply: (Filters) -> Unit) {
    var filter by remember { mutableStateOf(initial) }
    var from by remember { mutableStateOf(initial.start?.toString().orEmpty()) }
    var through by remember { mutableStateOf(initial.end?.toString().orEmpty()) }
    var low by remember { mutableStateOf(initial.minimum?.let(::decimal).orEmpty()) }
    var high by remember { mutableStateOf(initial.maximum?.let(::decimal).orEmpty()) }
    val start = parseDay(from)
    val end = parseDay(through)
    val minimum = if (low == "0" || low == "0.00") 0L else paisa(low)
    val maximum = paisa(high)
    val validDates = (from.isEmpty() || start != null) && (through.isEmpty() || end != null) &&
        (start == null || end == null || start <= end)
    val validAmounts = (low.isEmpty() || minimum != null) && (high.isEmpty() || maximum != null) &&
        (minimum == null || maximum == null || minimum <= maximum)
    BackHandler { cancel() }
    Page {
        Title("Filters")
        OptionalChoice("Payment source", filter.source, Source.entries, "All sources", { it.label }) {
            filter = filter.copy(source = it)
        }
        OptionalChoice("Transaction type", filter.kind, Kind.entries, "All types", { it.label }) {
            filter = filter.copy(kind = it)
        }
        OptionalChoice("Category", filter.category, Category.entries, "All categories", { it.label }) {
            filter = filter.copy(category = it)
        }
        if (!review) OptionalChoice("Confirmation", filter.state, State.entries, "All statuses", { it.label() }) {
            filter = filter.copy(state = it)
        }
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DayField("From", from) { from = it }
            DayField("Through", through) { through = it }
            if (!validDates) Text("Check the date range.", color = MaterialTheme.colorScheme.error)
            Field("Minimum NPR", low, 20, true) { low = it }
            Field("Maximum NPR", high, 20, true) { high = it }
            if (!validAmounts) Text("Check the amount range.", color = MaterialTheme.colorScheme.error)
            Primary("Apply filters", validDates && validAmounts) {
                apply(filter.copy(start = start, end = end, minimum = minimum, maximum = maximum))
            }
        }
        Link("Clear filters") { apply(Filters(text = initial.text, state = if (review) State.REVIEW else null)) }
        Link("Cancel", cancel)
    }
}
