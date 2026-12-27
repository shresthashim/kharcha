package np.kharcha

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

private val clockFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    .withResolverStyle(java.time.format.ResolverStyle.STRICT)

private fun parseClock(text: String) = try {
    LocalTime.parse(text, clockFormat)
} catch (_: DateTimeParseException) {
    null
}

@Composable
fun EditEntry(entry: Entry?, actions: LedgerActions, finish: () -> Unit) {
    val creating = entry == null
    val original = remember(entry?.id) {
        entry ?: Entry(source = Source.CASH, time = System.currentTimeMillis(), value = 1,
            kind = Kind.PAYMENT, state = State.CONFIRMED, manual = true)
    }
    var source by remember { mutableStateOf(original.source) }
    val observed = Instant.ofEpochMilli(original.time).atZone(kathmandu)
    var amount by remember { mutableStateOf(if (creating) "" else decimal(original.value)) }
    var merchant by remember { mutableStateOf(original.merchant) }
    var kind by remember { mutableStateOf(original.kind) }
    var category by remember { mutableStateOf(original.category) }
    var note by remember { mutableStateOf(original.note) }
    var day by remember { mutableStateOf(observed.toLocalDate().toString()) }
    var clock by remember { mutableStateOf(observed.format(clockFormat)) }
    var learn by remember { mutableStateOf(true) }
    val value = paisa(amount.trim())
    val date = parseDay(day)
    val time = parseClock(clock)
    val at = if (date == null || time == null) null else if (
        day == observed.toLocalDate().toString() && clock == observed.format(clockFormat)
    ) original.time else date.atTime(time).atZone(kathmandu).toInstant().toEpochMilli()
    val valid = value != null && at != null && at in 1..System.currentTimeMillis()
    val save = rememberSaveState()
    BackHandler { if (!save.busy) finish() }
    Page {
        Title(when {
            creating -> "Add entry"
            original.state == State.REVIEW -> "Check entry"
            else -> "Edit entry"
        })
        if (original.manual) {
            Caption("Manual entry · Nepal time")
            val chips = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!kind.incoming, { kind = Kind.PAYMENT }, { Text("Expense") }, shape = controlShape, colors = chips)
                FilterChip(kind.incoming, { kind = Kind.INCOME }, { Text("Income") }, shape = controlShape, colors = chips)
            }
            Choice("Source", source, Source.entries, { it.label }) { source = it }
        } else Caption(original.source.label + " · Nepal time")
        Spacer(Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Field("Amount in NPR", amount, 20, true) { amount = it }
            Field("Merchant or recipient", merchant) { merchant = it }
            DayField("Date", day) { day = it }
            Field("Time (HH:mm)", clock, 5) { clock = it }
        }
        Choice("Transaction type", kind, Kind.entries, { it.label }) { kind = it }
        Choice("Category", category, Category.entries, { it.label }) { category = it }
        if (!creating && category != original.category && merchant.isNotBlank() && !kind.transfer && kind != Kind.INCOME && kind != Kind.CASH) {
            CheckLine("Remember this merchant category", learn) { learn = it }
        }
        Spacer(Modifier.height(12.dp))
        Field("Note", note, 500) { note = it }
        if (kind.transfer) Caption("Internal transfers do not count as spending or income.")
        if (original.kind == Kind.MOVE_IN || original.kind == Kind.MOVE_OUT) {
            Caption("Changing the date, time, amount or type unlinks this transfer. The other entry returns to review.")
        }
        if (!valid && amount.isNotEmpty()) Text("Enter a positive NPR amount and a valid date and time in the past.",
            color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(16.dp))
        save.Feedback()
        val label = when {
            creating -> "Save entry"
            original.state == State.CONFIRMED -> "Save changes"
            else -> "Save and confirm"
        }
        Primary(label, valid && !save.busy) {
            if (value != null && at != null) save.run(finish) {
                val updated = original.copy(source = source, value = value, time = at, kind = kind, state = State.CONFIRMED,
                    merchant = merchant.trim(), category = category, note = note.trim())
                if (creating) actions.add(updated) else actions.edit(original, updated, learn)
            }
        }
        Link("Cancel", finish)
    }
}

@Composable
fun EntryActions(entry: Entry, actions: LedgerActions, edit: () -> Unit, close: () -> Unit) {
    val save = rememberSaveState()
    var delete by remember { mutableStateOf(false) }
    if (delete) Confirm(
        "Delete this entry?", "Remove " + money(entry.value) + " from " + entry.source.label + "? This cannot be undone.",
        "Delete", { delete = false }
    ) {
        delete = false
        save.run(close) { actions.delete(entry) }
    }
    if (entry.possibleDuplicate) Caption("This looks similar to another payment. Check both before confirming.")
    if (entry.state == State.REVIEW) Caption("This entry is awaiting confirmation and does not affect totals.")
    if (entry.state == State.EXCLUDED) Caption("Excluded from spending and income.")
    Spacer(Modifier.height(16.dp))
    save.Feedback()
    Primary(if (entry.state == State.REVIEW) "Review and confirm" else "Edit entry", !save.busy, edit)
    if (entry.state != State.EXCLUDED) {
        Link("Exclude from totals") {
            save.run { actions.edit(entry, entry.copy(state = State.EXCLUDED), false) }
        }
    } else {
        Link("Return to review") {
            save.run { actions.edit(entry, entry.copy(state = State.REVIEW), false) }
        }
    }
    TextButton(onClick = { delete = true }) { Text("Delete entry", color = MaterialTheme.colorScheme.error) }
}
