package np.kharcha

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

fun decimal(value: Long) = BigDecimal.valueOf(value, 2).toPlainString()

internal fun parseDay(text: String): LocalDate? = try {
    LocalDate.parse(text).takeIf { it.year in 1970..9999 }
} catch (_: DateTimeParseException) {
    null
}

@Composable
internal fun inputPalette() = OutlinedTextFieldDefaults.colors(
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
fun DayField(label: String, value: String, change: (String) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    val current = parseDay(value)
    if (choosing) CalendarDialog(current, { choosing = false }) {
        change(it.toString())
        choosing = false
    }
    OutlinedTextField(
        value, { change(it.take(10)) }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text(label) }, placeholder = { Text("YYYY-MM-DD") }, shape = controlShape, colors = inputPalette(),
        isError = value.isNotEmpty() && current == null,
        trailingIcon = {
            IconButton(onClick = { choosing = true }) {
                Symbol(R.drawable.ic_calendar_days, description = stringResource(R.string.choose_date, label))
            }
        }
    )
}

// Material date picker values represent UTC calendar days. Transfer the date itself to Nepal time.
private const val DAY_MILLIS = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarDialog(current: LocalDate?, dismiss: () -> Unit, choose: (LocalDate) -> Unit) {
    val today = LocalDate.now(kathmandu)
    val date = current?.coerceAtMost(today) ?: today
    val allowed = remember(today) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis in 0L..today.toEpochDay() * DAY_MILLIS
        }
    }
    val calendar = rememberDatePickerState(
        initialSelectedDateMillis = date.toEpochDay() * DAY_MILLIS,
        yearRange = 1970..today.year,
        selectableDates = allowed
    )
    DatePickerDialog(
        onDismissRequest = dismiss,
        confirmButton = {
            TextButton(onClick = {
                calendar.selectedDateMillis?.let { choose(LocalDate.ofEpochDay(it / DAY_MILLIS)) }
            }, enabled = calendar.selectedDateMillis != null) { Text(stringResource(R.string.use_date)) }
        },
        dismissButton = { Link(stringResource(android.R.string.cancel), dismiss) }
    ) {
        DatePicker(calendar, title = null, headline = null, showModeToggle = false)
    }
}

@Composable
fun Field(label: String, value: String, length: Int = 100, numeric: Boolean = false, change: (String) -> Unit) {
    OutlinedTextField(
        value, { if (it.length <= length) change(it) }, Modifier.fillMaxWidth(),
        singleLine = true, shape = controlShape, colors = inputPalette(), label = { Text(label) },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text, imeAction = ImeAction.Done
        )
    )
}

@Composable
fun CheckLine(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(checked, role = Role.Checkbox, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Checkbox(checked, onCheckedChange = null)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

class SaveState(private val scope: CoroutineScope) {
    var busy by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    var completed by mutableStateOf(false)
        private set

    fun run(onSaved: () -> Unit = {}, closeOnSuccess: Boolean = false, work: suspend () -> Unit) {
        if (busy || completed) return
        busy = true
        failed = false
        // A database write can complete on a test or worker dispatcher. Navigation needs Android's main thread.
        scope.launch(Dispatchers.Main.immediate) {
            try {
                work()
                // The exiting screen may still receive taps while its navigation animation finishes.
                completed = closeOnSuccess
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failed = true
                return@launch
            } finally {
                busy = false
            }
            // A committed write must never be reported as a failed save if the screen changes.
            onSaved()
        }
    }
}

@Composable
fun rememberSaveState(): SaveState {
    val scope = rememberCoroutineScope()
    return remember(scope) { SaveState(scope) }
}

@Composable
fun SaveState.Feedback() {
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (failed) Text("Could not save. Reopen the entry and try again.", color = MaterialTheme.colorScheme.error)
}

@Composable
fun Confirm(title: String, text: String, action: String, dismiss: () -> Unit, confirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss, title = { Text(title) }, text = { Text(text) },
        confirmButton = {
            Button(onClick = confirm, shape = controlShape,
                colors = if (action == "Apply changes") ButtonDefaults.buttonColors()
                else ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError)) { Text(action) }
        },
        dismissButton = { Link("Cancel", dismiss) }
    )
}
