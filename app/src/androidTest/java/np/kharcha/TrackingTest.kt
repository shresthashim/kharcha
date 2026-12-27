package np.kharcha

import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test

// Only call inside the isolated synthetic host. Never capture the ledger activity.
fun ComposeContentTestRule.captureFixture(name: String, node: SemanticsMatcher? = null) {
    if (InstrumentationRegistry.getArguments().getString("captureFixtures") != "true") return
    waitForIdle()
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val image = (if (node == null) onRoot() else onNode(node)).captureToImage().asAndroidBitmap()
    if (Build.VERSION.SDK_INT < 29) {
        // A disposable API 28 emulator can copy private files using adb run-as.
        context.openFileOutput("fixture-$name.png", android.content.Context.MODE_PRIVATE).use {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        return
    }
    // Gradle uninstalls the test package before returning control to the host.
    val resolver = context.contentResolver
    val attributes = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "$name.png")
        put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
        put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/KharchaFixtures")
    }
    val target = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, attributes))
    checkNotNull(resolver.openOutputStream(target)).use {
        check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
    }
}

class TrackingTest {
    @get:Rule val ui = createComposeRule()

    @Test fun distinguishesAccessFromConnectivityAndDetection() {
        val access = mutableStateOf(Access(false, emptySet(), false))
        val status = mutableStateOf(Connection())
        ui.setContent {
            KharchaTheme(false) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(edge)) {
                        Tracking(access.value, status.value)
                    }
                }
            }
        }
        ui.onNodeWithText("Off").assertIsDisplayed()
        ui.onNodeWithText("Disconnected").assertIsDisplayed()
        ui.onAllNodesWithText("None yet").assertCountEquals(2)
        ui.captureFixture("tracking")
        ui.runOnIdle { access.value = Access(true, setOf(Source.WALLET), false) }
        ui.onNodeWithText("Granted").assertExists()
        ui.onNodeWithText("Disconnected").assertExists()
        ui.runOnIdle { status.value = Connection(connected = true) }
        ui.onNodeWithText("Connected").assertExists()
        ui.onAllNodesWithText("None yet").assertCountEquals(2)
        ui.runOnIdle { access.value = access.value.copy(granted = false) }
        ui.onNodeWithText("Disconnected").assertExists()
        ui.onNodeWithText("Open notification access").performScrollTo().assertIsDisplayed()
    }

    @Test fun largeTypeCanReachAccessControls() {
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.6f)) {
                KharchaTheme(true) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(edge)) {
                            Tracking(Access(true, emptySet(), true), Connection(recoveryFailed = true))
                        }
                    }
                }
            }
        }
        ui.onNodeWithText("Restricted").performScrollTo().assertIsDisplayed()
        ui.captureFixture("tracking-large-dark")
        ui.onNodeWithText("Manage notification access").performScrollTo().assertIsDisplayed()
    }
}
