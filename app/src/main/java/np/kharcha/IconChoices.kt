package np.kharcha

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

// Show all three options without a menu. Only stack them if a label would have to wrap.
@Composable
internal fun <T> IconChoices(
    options: List<T>,
    selected: T,
    choose: (T) -> Unit,
    label: @Composable (T) -> String,
    icon: @Composable (T, Color) -> Unit
) {
    val ink = MaterialTheme.colorScheme
    SurfaceGroup {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(4.dp).selectableGroup()) {
            val stacked = maxWidth / options.size < 80.dp * LocalDensity.current.fontScale
            val choices = @Composable { modifier: Modifier ->
                options.forEach { option ->
                    val active = option == selected
                    val color = if (active) ink.onPrimaryContainer else ink.onSurfaceVariant
                    val cell = modifier.clip(controlShape).background(if (active) ink.primaryContainer else Color.Transparent)
                        .selectable(selected = active, role = Role.RadioButton, onClick = { choose(option) })
                        .heightIn(min = 52.dp).padding(horizontal = 6.dp, vertical = 8.dp)
                    if (stacked) {
                        Row(cell, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            icon(option, color)
                            Text(label(option), Modifier.weight(1f), color = color, style = MaterialTheme.typography.labelLarge)
                            if (active) Symbol(R.drawable.ic_check, 18.dp, color)
                        }
                    } else {
                        Column(cell, horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            icon(option, color)
                            Text(label(option), color = color, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            if (stacked) Column { choices(Modifier.fillMaxWidth()) }
            else Row { choices(Modifier.weight(1f)) }
        }
    }
}
