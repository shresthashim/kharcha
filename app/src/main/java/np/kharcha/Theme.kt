package np.kharcha

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private val day = lightColorScheme(
    primary = Color(0xFF00684D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5F1E4),
    onPrimaryContainer = Color(0xFF004934),
    background = Color(0xFFFAF9F5),
    surface = Color(0xFFFAF9F5),
    surfaceContainer = Color(0xFFF0F0EA),
    surfaceContainerHigh = Color(0xFFEAEAE4),
    onBackground = Color(0xFF19221D),
    onSurface = Color(0xFF19221D),
    onSurfaceVariant = Color(0xFF526059),
    outline = Color(0xFF65716B),
    outlineVariant = Color(0xFFD8DED7)
)
private val night = darkColorScheme(
    primary = Color(0xFF78DCB7),
    onPrimary = Color(0xFF003826),
    primaryContainer = Color(0xFF174536),
    onPrimaryContainer = Color(0xFFB2F1D6),
    background = Color(0xFF141716),
    surface = Color(0xFF141716),
    surfaceContainer = Color(0xFF202523),
    surfaceContainerHigh = Color(0xFF272C2A),
    onBackground = Color(0xFFF2F2EC),
    onSurface = Color(0xFFF2F2EC),
    onSurfaceVariant = Color(0xFFB6C2BB),
    outline = Color(0xFF94A198),
    outlineVariant = Color(0xFF363E3A)
)

val edge = 24.dp
val controlShape = RoundedCornerShape(10.dp)

@Composable
fun KharchaTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) night else day,
        shapes = Shapes(small = controlShape, medium = RoundedCornerShape(16.dp)),
        content = content
    )
}

@Composable
fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Medium)
}

@Composable
fun Section(text: String) {
    Text(text, Modifier.padding(top = 20.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
}

@Composable
fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun Fact(label: String, value: String) {
    val style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.Medium)
    if (LocalDensity.current.fontScale > 1.2f) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Caption(label)
            Text(value, style = style)
        }
    } else {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Caption(label, Modifier.weight(1f))
            Text(value, Modifier.weight(1.25f), textAlign = TextAlign.End, style = style)
        }
    }
}
