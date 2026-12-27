package np.kharcha

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

// Keep the primary action reachable over the keyboard. In a very short viewport, retain all
// controls in the scroll range so a landscape keyboard cannot trap the editor.
@Composable
internal fun Editor(
    save: SaveState,
    label: String,
    valid: Boolean,
    submit: () -> Unit,
    cancel: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val large = LocalDensity.current.fontScale > 1.4f
    val controls = @Composable {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            save.Feedback()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (!large) {
                    TextButton(onClick = cancel, enabled = !save.busy, shape = controlShape,
                        modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(android.R.string.cancel)) }
                }
                Box(Modifier.weight(1f)) {
                    Primary(label, valid && !save.busy && !save.completed, action = submit)
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val short = maxHeight < 224.dp
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize().padding(horizontal = edge)) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 16.dp)
            ) {
                content()
                if (large) Link(stringResource(android.R.string.cancel)) { if (!save.busy) cancel() }
                if (short) controls()
            }
            if (!short) {
                HorizontalDivider(thickness = .5.dp)
                controls()
            }
        }
    }
}
