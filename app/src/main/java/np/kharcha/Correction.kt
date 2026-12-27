package np.kharcha

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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
    val label = when {
        creating -> stringResource(R.string.save_entry)
        original.state == State.CONFIRMED -> stringResource(R.string.save_changes)
        else -> stringResource(R.string.save_confirm)
    }
    Editor(save, label, valid, submit = {
        if (value != null && at != null) save.run(finish, closeOnSuccess = true) {
            val updated = original.copy(source = source, value = value, time = at, kind = kind, state = State.CONFIRMED,
                merchant = merchant.trim(), category = category, note = note.trim())
            if (creating) actions.add(updated) else actions.edit(original, updated, learn)
        }
    }, cancel = finish) {
        val title = when {
            creating -> R.string.add_entry
            original.state == State.REVIEW -> R.string.check_entry
            else -> R.string.edit_entry
        }
        if (original.manual && LocalDensity.current.fontScale <= 1.15f) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Title(stringResource(title))
                Caption(stringResource(R.string.nepal_time))
            }
        } else {
            Title(stringResource(title))
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!original.manual) SourceMark(original.source, 22.dp)
                Caption(if (original.manual) stringResource(R.string.nepal_time)
                    else original.source.label + " · " + stringResource(R.string.nepal_time))
            }
        }
        if (original.manual) {
            Spacer(Modifier.height(12.dp))
            Direction(kind) { kind = it }
        }
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(amount, { if (it.length <= 20) amount = it }, Modifier.fillMaxWidth(),
                singleLine = true, shape = controlShape, colors = inputPalette(),
                textStyle = MaterialTheme.typography.headlineMedium,
                label = { Text(stringResource(R.string.entry_amount)) }, prefix = {
                    Text("NPR  ", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done))
            if (original.manual) {
                IconChoices(listOf(Source.CASH, Source.WALLET, Source.BANK), source, { source = it }, label = { it.label }) { option, _ ->
                    SourceMark(option, 24.dp)
                }
            }
            Field(stringResource(R.string.entry_merchant), merchant) { merchant = it }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth >= 340.dp && LocalDensity.current.fontScale <= 1.10f) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1.45f)) { DayField(stringResource(R.string.entry_day), day) { day = it } }
                        Box(Modifier.weight(1f)) { Field(stringResource(R.string.entry_time), clock, 5) { clock = it } }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        DayField(stringResource(R.string.entry_day), day) { day = it }
                        Field(stringResource(R.string.entry_time), clock, 5) { clock = it }
                    }
                }
            }
            SurfaceGroup {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Symbol(R.drawable.ic_arrow_left_right, color = MaterialTheme.colorScheme.primary)
                        Choice(stringResource(R.string.entry_kind), kind, Kind.entries, { it.label }) { kind = it }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val mark = category.mark()
                        Symbol(mark.first, color = mark.second.ink())
                        Choice(stringResource(R.string.category), category, Category.entries, { it.label }) { category = it }
                    }
                }
            }
        }
        if (!creating && category != original.category && merchant.isNotBlank() && !kind.transfer && kind != Kind.INCOME && kind != Kind.CASH) {
            CheckLine("Remember this merchant category", learn) { learn = it }
        }
        Spacer(Modifier.height(12.dp))
        Field(stringResource(R.string.note), note, 500) { note = it }
        if (kind.transfer) Caption("Internal transfers do not count as spending or income.")
        if (original.kind == Kind.MOVE_IN || original.kind == Kind.MOVE_OUT) {
            Caption("Changing the date, time, amount or type unlinks this transfer. The other entry returns to review.")
        }
        if (!valid && amount.isNotEmpty()) Text("Enter a positive NPR amount and a valid date and time in the past.",
            color = MaterialTheme.colorScheme.error)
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
        save.run(close, closeOnSuccess = true) { actions.delete(entry) }
    }
    if (entry.possibleDuplicate) Caption("This looks similar to another payment. Check both before confirming.")
    if (entry.state == State.REVIEW) Caption("This entry is awaiting confirmation and does not affect totals.")
    if (entry.state == State.EXCLUDED) Caption("Excluded from spending and income.")
    Spacer(Modifier.height(16.dp))
    save.Feedback()
    Primary(if (entry.state == State.REVIEW) "Review and confirm" else stringResource(R.string.edit_entry), !save.busy, edit)
    if (entry.state != State.EXCLUDED) {
        Link("Exclude from totals") {
            save.run { actions.edit(entry, entry.copy(state = State.EXCLUDED), false) }
        }
    } else {
        Link("Return to review") {
            save.run { actions.edit(entry, entry.copy(state = State.REVIEW), false) }
        }
    }
    TextButton(onClick = { delete = true }, enabled = !save.busy,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
        Symbol(R.drawable.ic_trash_2, 18.dp)
        Spacer(Modifier.width(6.dp))
        Text("Delete entry")
    }
}

@Composable
private fun Direction(kind: Kind, choose: (Kind) -> Unit) {
    val ink = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(controlShape).background(ink.surfaceContainer)
        .padding(4.dp).selectableGroup()) {
        listOf(Kind.PAYMENT, Kind.INCOME).forEach { target ->
            val income = target == Kind.INCOME
            val selected = kind.incoming == income && !kind.transfer && kind != Kind.REFUND && kind != Kind.CASH
            val color = if (selected) ink.onPrimary else ink.onSurfaceVariant
            Row(Modifier.weight(1f).clip(controlShape).background(if (selected) ink.primary else Color.Transparent)
                .selectable(selected = selected, onClick = { choose(target) }, role = Role.RadioButton)
                .heightIn(min = 48.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                if (LocalDensity.current.fontScale < 1.2f) {
                    Symbol(if (income) R.drawable.ic_arrow_down_left else R.drawable.ic_arrow_up_right, 18.dp, color)
                }
                Text(if (income) stringResource(R.string.income) else stringResource(R.string.expense), style = MaterialTheme.typography.labelLarge, color = color)
            }
        }
    }
}
