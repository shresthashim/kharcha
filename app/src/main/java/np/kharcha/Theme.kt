package np.kharcha

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val pine = Color(0xFF064D3E)
internal val ice = Color(0xFFB4F3CC)
private val day = lightColorScheme(
    primary = Color(0xFF006B50), onPrimary = Color.White,
    primaryContainer = Color(0xFFD8F4E6), onPrimaryContainer = Color(0xFF00543F),
    secondary = Color(0xFF356455), secondaryContainer = Color(0xFFDBF0E8),
    onSecondaryContainer = Color(0xFF104F3C),
    background = Color(0xFFF8F9F6), surface = Color(0xFFF8F9F6),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF3F5F1),
    surfaceContainer = Color(0xFFEDF1ED), surfaceContainerHigh = Color(0xFFE6ECE8),
    surfaceContainerHighest = Color(0xFFE1E9E4), surfaceVariant = Color(0xFFE9EFEA),
    onBackground = Color(0xFF16241F), onSurface = Color(0xFF16241F),
    onSurfaceVariant = Color(0xFF56645E),
    outline = Color(0xFF798881), outlineVariant = Color(0xFFDBE2DE),
    error = Color(0xFFAA302F), errorContainer = Color(0xFFFBE5E2), onErrorContainer = Color(0xFF8F2624)
)
private val night = darkColorScheme(
    primary = Color(0xFF83E2B7), onPrimary = Color(0xFF003624),
    primaryContainer = Color(0xFF1C493B), onPrimaryContainer = Color(0xFFB4F3D4),
    secondary = Color(0xFFA2D4BE), secondaryContainer = Color(0xFF244E40),
    onSecondaryContainer = Color(0xFFB4F3D4),
    background = Color(0xFF101613), surface = Color(0xFF101613),
    surfaceContainerLowest = Color(0xFF19211E), surfaceContainerLow = Color(0xFF18201D),
    surfaceContainer = Color(0xFF202A26), surfaceContainerHigh = Color(0xFF29352F),
    surfaceContainerHighest = Color(0xFF324139), surfaceVariant = Color(0xFF202A26),
    onBackground = Color(0xFFF2F6F2), onSurface = Color(0xFFF2F6F2),
    onSurfaceVariant = Color(0xFFACBDB4),
    outline = Color(0xFF86988E), outlineVariant = Color(0xFF303D37),
    error = Color(0xFFFFAAA2), errorContainer = Color(0xFF4A2424), onErrorContainer = Color(0xFFFFB5AE)
)

val edge = 20.dp
val controlShape = RoundedCornerShape(14.dp)
internal val panelShape = RoundedCornerShape(20.dp)
internal val isNight: Boolean @Composable get() = MaterialTheme.colorScheme.surface.luminance() < .45f

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private val manrope = FontFamily(
    listOf(400, 500, 600, 700, 800).map { weight ->
        Font(R.font.manrope, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))
    }
)

private fun type(size: Int, height: Int, weight: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = manrope, fontSize = size.sp, fontWeight = FontWeight(weight),
    letterSpacing = tracking.sp, lineHeight = height.sp, fontFeatureSettings = "tnum"
)

private val ledgerType = Typography(
    displaySmall = type(36, 44, 800, -1.4),
    headlineLarge = type(32, 40, 800, -1.1),
    headlineMedium = type(27, 35, 800, -0.9),
    headlineSmall = type(24, 32, 700, -0.6),
    titleLarge = type(21, 28, 700, -0.6),
    titleMedium = type(17, 24, 700, -0.35),
    titleSmall = type(15, 21, 700, -0.2),
    bodyLarge = type(16, 24, 500, -0.12),
    bodyMedium = type(14, 21, 500),
    bodySmall = type(12, 17, 500),
    labelLarge = type(14, 20, 700, -0.15),
    labelMedium = type(12, 17, 700),
    labelSmall = type(11, 16, 600)
)

@Composable
fun KharchaTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) night else day,
        typography = ledgerType,
        shapes = Shapes(small = controlShape, medium = RoundedCornerShape(16.dp), large = panelShape),
        content = content
    )
}

@Composable
fun Title(text: String) {
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
}

@Composable
fun Section(text: String) {
    Text(text, Modifier.padding(top = 24.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium)
}

@Composable
fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun Fact(label: String, value: String) {
    val style = MaterialTheme.typography.titleSmall
    if (LocalDensity.current.fontScale > 1.2f || value.length > 25) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Caption(label)
            Text(value, style = style)
        }
    } else {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Caption(label, Modifier.weight(1f))
            Text(value, Modifier.widthIn(max = 176.dp), textAlign = TextAlign.End, style = style)
        }
    }
}
