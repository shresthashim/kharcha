package np.kharcha

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
    val context = LocalContext.current
    val current = parseDay(value)
    OutlinedTextField(
        value, { change(it.take(10)) }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text(label) }, placeholder = { Text("YYYY-MM-DD") }, shape = controlShape, colors = inputPalette(),
        isError = value.isNotEmpty() && current == null,
        trailingIcon = {
            IconButton(onClick = {
                val date = current ?: LocalDate.now(kathmandu)
                DatePickerDialog(context, { _, year, month, day ->
                    change(LocalDate.of(year, month + 1, day).toString())
                }, date.year, date.monthValue - 1, date.dayOfMonth).show()
            }) { Symbol(R.drawable.ic_calendar_days, description = "Choose $label") }
        }
    )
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
    fun run(onSaved: () -> Unit = {}, work: suspend () -> Unit) {
        if (busy) return
        busy = true
        failed = false
        // A database write can complete on a test or worker dispatcher. Navigation needs Android's main thread.
        scope.launch(Dispatchers.Main.immediate) {
            try {
                work()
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
