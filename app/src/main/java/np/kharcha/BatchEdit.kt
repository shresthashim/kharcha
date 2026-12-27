package np.kharcha

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate

data class Changes(
    val category: Category? = null,
    val kind: Kind? = null,
    val state: State? = null,
    val source: Source? = null,
    val amount: Long? = null,
    val day: LocalDate? = null,
    val merchant: String? = null,
    val note: String? = null
) {
    internal fun timeFor(row: Entry): Long {
        if (day == null) return row.time
        val time = Instant.ofEpochMilli(row.time).atZone(kathmandu).toLocalTime()
        return day.atTime(time).atZone(kathmandu).toInstant().toEpochMilli()
    }

    fun applyTo(row: Entry): Entry {
        return row.copy(
            category = category ?: row.category, kind = kind ?: row.kind,
            state = state ?: row.state, source = source ?: row.source, value = amount ?: row.value,
            time = timeFor(row), merchant = merchant ?: row.merchant, note = note ?: row.note
        )
    }
}

@Composable
fun <T : Any> OptionalChoice(label: String, selected: T?, items: List<T>, fallback: String = "Keep existing",
    name: (T) -> String, choose: (T?) -> Unit
) = Choice(label, selected, listOf(null) + items, { it?.let(name) ?: fallback }, choose)

@Composable
fun BatchEdit(rows: List<Entry>, actions: LedgerActions, finish: () -> Unit) {
    var changes by remember { mutableStateOf(Changes()) }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var learn by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val save = rememberSaveState()
    val validTimes = rows.all { changes.timeFor(it) in 1..System.currentTimeMillis() }
    val updated = remember(changes, rows, validTimes) { if (validTimes) rows.map(changes::applyTo) else emptyList() }
    val valid = changes != Changes() && updated != rows &&
        (amount.isEmpty() || changes.amount != null) && (date.isEmpty() || changes.day != null) &&
        validTimes
    BackHandler { if (!save.busy) finish() }
    if (confirm) Confirm(
        "Apply to ${rows.size} entries?", "Only the fields you chose will change. Each selected entry will receive the same chosen values.",
        "Apply changes", { confirm = false }
    ) {
        confirm = false
        save.run(finish, closeOnSuccess = true) { actions.editMany(rows, updated, learn && changes.category != null) }
    }
    Editor(save, stringResource(R.string.save_changes), valid, submit = { confirm = true }, cancel = finish) {
        Title("Edit ${rows.size} entries")
        Caption("Leave a field unchanged to keep each entry’s current value.")
        OptionalChoice(stringResource(R.string.category), changes.category, Category.entries, name = { it.label }) {
            changes = changes.copy(category = it)
        }
        if (changes.category != null) {
            CheckLine("Remember categories for these merchants", learn) { learn = it }
        }
        OptionalChoice("Status", changes.state, State.entries, name = { it.label() }) {
            changes = changes.copy(state = it)
        }
        OptionalChoice(stringResource(R.string.entry_kind), changes.kind, Kind.entries, name = { it.label }) {
            changes = changes.copy(kind = it)
        }
        if (rows.all { it.manual }) {
            OptionalChoice(stringResource(R.string.source), changes.source, Source.entries, name = { it.label }) {
                changes = changes.copy(source = it)
            }
        }
        Spacer(Modifier.height(12.dp))
        Field("New amount per entry in NPR", amount, 20, true) {
            amount = it
            changes = changes.copy(amount = paisa(it))
        }
        Spacer(Modifier.height(12.dp))
        DayField("New date", date) {
            date = it
            changes = changes.copy(day = parseDay(it))
        }
        Caption("Date changes preserve each time of day.")
        CheckLine("Replace merchant", changes.merchant != null) {
            changes = changes.copy(merchant = if (it) "" else null)
        }
        changes.merchant?.let { text ->
            Field("Merchant or leave blank to clear", text) { changes = changes.copy(merchant = it.trimStart()) }
        }
        CheckLine("Replace note", changes.note != null) {
            changes = changes.copy(note = if (it) "" else null)
        }
        changes.note?.let { text ->
            Field("Note or leave blank to clear", text, 500) { changes = changes.copy(note = it) }
        }
        if (rows.any { it.kind.transfer }) Caption("Changing amounts, dates, types or status can unlink transfers.")
        if (amount.isNotBlank() && changes.amount == null) Caption("Enter a positive amount with up to two decimal places.")
        if (date.isNotBlank() && (changes.day == null || !validTimes)) {
            Caption("Use a valid date that keeps every entry in the past.")
        }
    }
}

fun State.label() = when (this) {
    State.CONFIRMED -> "Confirmed"
    State.REVIEW -> "Review"
    State.EXCLUDED -> "Excluded"
}
