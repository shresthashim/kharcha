package np.kharcha

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class EditorTest {
    @get:Rule val ui = createComposeRule()

    @Test fun repeatedTapsCannotInsertTwiceAndFailedWritesCanRetry() {
        var attempts = 0
        val finished = java.util.concurrent.atomic.AtomicInteger()
        val release = CompletableDeferred<Unit>()
        val actions = LedgerActions({
            attempts++
            if (attempts == 1) error("Synthetic failure")
            release.await()
            1L
        }, { _, _, _ -> }, {}, {}, {})
        ui.setContent {
            KharchaTheme(false) {
                Surface(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                    EditEntry(null, actions) { finished.incrementAndGet() }
                }
            }
        }
        val button = ui.onNodeWithText("Save entry")
        button.assertIsNotEnabled()
        ui.onNodeWithText("Amount in NPR").performTextInput("25")
        button.assertIsDisplayed().assertIsEnabled().performClick()
        ui.onNodeWithText("Could not save.", substring = true).assertExists()
        button.assertIsDisplayed().assertIsEnabled().performClick()
        button.assertIsNotEnabled().performTouchInput { doubleClick() }
        ui.runOnIdle { assertEquals(2, attempts) }
        release.complete(Unit)
        ui.waitUntil(5_000) { finished.get() == 1 }
        // Simulate the last frame when the exiting composable is still visible after saving.
        button.assertIsNotEnabled().performTouchInput { doubleClick() }
        ui.runOnIdle {
            assertEquals(2, attempts)
            assertEquals(1, finished.get())
        }
    }

    @Test fun calendarUsesTheSelectedCivilDateInDarkMode() {
        val value = mutableStateOf("2024-02-29")
        ui.setContent {
            KharchaTheme(true) {
                Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                    Page { DayField("Date", value.value) { value.value = it } }
                }
            }
        }
        ui.onNodeWithContentDescription("Choose Date").performClick()
        ui.onNodeWithText("Use date").assertIsDisplayed().assertIsEnabled()
        ui.captureFixture("calendar-night", isDialog())
        ui.onNodeWithText("Use date").performClick()
        ui.runOnIdle { assertEquals("2024-02-29", value.value) }
        // Never enter an out-of-range year into the picker when a date was typed by hand.
        ui.runOnIdle { value.value = "9999-12-31" }
        ui.onNodeWithContentDescription("Choose Date").performClick()
        ui.onNodeWithText("Use date").assertIsDisplayed().performClick()
        ui.runOnIdle { assertEquals(LocalDate.now(kathmandu).toString(), value.value) }
    }

    @Test fun themeControlsSwitchInOneTapAndWorkAtLargeType() {
        val selected = mutableStateOf(ThemeChoice.SYSTEM)
        val large = mutableStateOf(false)
        ui.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, if (large.value) 1.6f else 1f)) {
                KharchaTheme(selected.value == ThemeChoice.DARK) {
                    Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                        SettingsPage(Options(true, selected.value), { selected.value = it }, {})
                    }
                }
            }
        }
        ui.onNodeWithText("System").performScrollTo().assertIsSelected()
        ui.onNodeWithText("Dark").performClick().assertIsSelected()
        ui.onNodeWithText("Light").performClick().assertIsSelected()
        ui.captureFixture("settings")
        ui.runOnIdle { large.value = true }
        ui.onNodeWithText("Dark").performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
        ui.captureFixture("appearance-large")
        ui.onNodeWithText("System").performScrollTo().performClick().assertIsSelected()
    }

    @Test fun smallWindowKeepsSaveReachableWhenTheNoteIsBeingEdited() {
        var saved: Entry? = null
        val actions = LedgerActions({ saved = it; 1L }, { _, _, _ -> }, {}, {}, {})
        val height = mutableStateOf(380.dp)
        ui.setContent {
            KharchaTheme(true) {
                Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                    Surface(Modifier.width(320.dp).height(height.value)) { EditEntry(null, actions) {} }
                }
            }
        }
        ui.onNodeWithText("Amount in NPR").performScrollTo().performTextInput("111.20")
        ui.onNodeWithText("Note").performScrollTo().performTextInput("Sample coffee")
        ui.onNodeWithText("Save entry").assertIsDisplayed().assertIsEnabled()
        ui.runOnIdle { height.value = 198.dp }
        ui.onNodeWithText("Save entry").performScrollTo().assertIsDisplayed().performClick()
        ui.runOnIdle {
            assertEquals("Sample coffee", saved?.note)
            assertEquals(11120L, saved?.value)
        }
    }
}
