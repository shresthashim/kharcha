package np.kharcha

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class VisualTest {
    @get:Rule val ui = createComposeRule()

    @Test fun bothSchemesKeepSmallTextReadable() {
        val dark = mutableStateOf(false)
        val checks = mutableListOf<Pair<Color, Color>>()
        ui.setContent {
            KharchaTheme(dark.value) {
                val ink = MaterialTheme.colorScheme
                val pairs = listOf(
                    ink.onSurface to ink.surface, ink.onSurfaceVariant to ink.surface,
                    ink.onSurfaceVariant to ink.surfaceContainerLowest, ink.primary to ink.surface,
                    ink.onPrimary to ink.primary, ink.onPrimaryContainer to ink.primaryContainer,
                    ink.error to ink.surface, ink.onErrorContainer to ink.errorContainer,
                    ink.onSecondaryContainer to ink.secondaryContainer, ink.onSurface to ink.primaryContainer,
                    ink.onSurfaceVariant to ink.primaryContainer, ice to pine
                ) + Accent.entries.map { it.ink() to ink.surface }
                SideEffect { checks.addAll(pairs) }
            }
        }
        ui.runOnIdle { dark.value = true }
        ui.waitForIdle()
        assertTrue(checks.size >= 36)
        for ((text, bg) in checks) {
            val a = text.luminance()
            val b = bg.luminance()
            val ratio = (maxOf(a, b) + .05f) / (minOf(a, b) + .05f)
            assertTrue("Text contrast $ratio for $text on $bg", ratio >= 4.5f)
        }
    }

    @Test fun adaptiveLauncherAndProviderArtworkRenderOnDevice() {
        ui.setContent {
            KharchaTheme(false) {
                val context = LocalContext.current
                val image = remember {
                    context.packageManager.getApplicationIcon(context.packageName).toBitmap(192, 192).asImageBitmap()
                }
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) {
                        Image(image, "Android launcher icon", Modifier.size(88.dp))
                        Brand()
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SourceMark(Source.WALLET, 48.dp)
                            SourceMark(Source.BANK, 48.dp)
                        }
                    }
                }
            }
        }
        ui.captureFixture("marks")
    }
}
