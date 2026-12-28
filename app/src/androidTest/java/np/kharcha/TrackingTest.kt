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

    @Test fun bankAlertsRequireConsentAndPauseWhenMessagingAppChanges() {
        val access = mutableStateOf(Access(true, Source.providers.toSet(), false, AlertFixture.APP))
        val approved = mutableStateOf<String?>(null)
        val status = mutableStateOf(Connection(connected = true))
        val dark = mutableStateOf(false)
        ui.setContent {
            KharchaTheme(dark.value) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(edge)) {
                        Tracking(access.value, status.value, approved.value) { approved.value = it }
                    }
                }
            }
        }
        val toggle = ui.onNodeWithText("NIC ASIA text alerts")
        ui.onNodeWithContentDescription("eSewa notification settings").performScrollTo().assertIsDisplayed()
        toggle.performScrollTo().assertIsOff().performClick()
        ui.onNodeWithText("example.messages", substring = true).assertIsDisplayed()
        ui.onNodeWithText("Cancel").performClick()
        toggle.assertIsOff().performClick()
        ui.onNodeWithText("Enable bank alerts").performClick()
        toggle.assertIsOn()
        ui.onNodeWithText("NIC ASIA MoBank").assertDoesNotExist()
        ui.onNodeWithText("Waiting for a visible", substring = true).performScrollTo().assertIsDisplayed()
        ui.runOnIdle {
            check(approved.value == AlertFixture.APP)
            status.value = status.value.copy(lastBankAlert = AlertFixture.time)
        }
        ui.onNodeWithText("Messaging app notification settings").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(recordedTime(AlertFixture.time)).assertIsDisplayed()
        ui.captureFixture("bank-alerts")
        ui.runOnIdle { dark.value = true }
        ui.captureFixture("bank-alerts-night")
        ui.runOnIdle { access.value = access.value.copy(messagingApp = "new.default") }
        ui.onNodeWithText("Paused because", substring = true).performScrollTo().assertIsDisplayed()
        toggle.performScrollTo().performClick().assertIsOff()
        ui.runOnIdle {
            check(approved.value == null)
            access.value = access.value.copy(available = setOf(Source.WALLET), messagingApp = null)
        }
        toggle.assertIsNotEnabled()
        ui.onNodeWithText("couldn’t verify", substring = true).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Default apps").performScrollTo().assertIsDisplayed()
        ui.captureFixture("messaging-default-night")
        ui.runOnIdle { dark.value = false }
        ui.captureFixture("messaging-default")
        ui.runOnIdle { access.value = access.value.copy(granted = false, messagingApp = AlertFixture.APP) }
        toggle.assertIsNotEnabled()
    }

    @Test fun retryFindsTheDefaultWithoutAutomaticallyApprovingIt() {
        var system = Access(false, emptySet(), false)
        val access = AccessState { system }
        val approved = mutableStateOf<String?>(null)
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.6f)) {
                KharchaTheme(true) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(edge)) {
                            Tracking(access.current, Connection(true), approved.value, access::recheck) { approved.value = it }
                        }
                    }
                }
            }
        }
        val toggle = ui.onNodeWithText("NIC ASIA text alerts")
        val retry = ui.onNodeWithText("Check again")
        toggle.assertIsNotEnabled()
        ui.onNodeWithText("Grant notification access", substring = true).performScrollTo().assertIsDisplayed()
        retry.assertDoesNotExist()
        ui.runOnIdle {
            system = system.copy(granted = true)
            access.recheck()
        }
        ui.onNodeWithText("Default apps").performScrollTo().assertIsDisplayed()
        retry.performScrollTo().performClick()
        toggle.assertIsNotEnabled()
        ui.onNodeWithText("In Android Settings, check", substring = true).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Default apps").performScrollTo().assertIsDisplayed()
        ui.captureFixture("bank-alerts-retry-large")
        ui.runOnIdle { system = system.copy(messagingApp = AlertFixture.APP) }
        retry.performScrollTo().performClick()
        retry.assertDoesNotExist()
        toggle.performScrollTo().assertIsEnabled().assertIsOff().performClick()
        ui.onNodeWithText("Enable bank alerts").performClick()
        ui.runOnIdle {
            check(approved.value == AlertFixture.APP)
            system = system.copy(messagingApp = null)
            access.recheck()
        }
        ui.onNodeWithText("Alerts paused.", substring = true).performScrollTo().assertIsDisplayed()
        toggle.performScrollTo().assertIsOn().performClick().assertIsOff().assertIsNotEnabled()
    }

    @Test fun consentCannotFollowADifferentAppOrRevokedAccess() {
        var system = Access(true, emptySet(), false, AlertFixture.APP)
        val access = AccessState { system }
        ui.setContent {
            KharchaTheme(false) {
                Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(edge)) {
                    Tracking(access.current, Connection(), recheckAccess = access::recheck) {
                        error("Consent for a stale source must not be saved")
                    }
                }
            }
        }
        val toggle = ui.onNodeWithText("NIC ASIA text alerts")
        toggle.performScrollTo().performClick()
        ui.runOnIdle { system = system.copy(messagingApp = "example.replacement") }
        ui.onNodeWithText("Enable bank alerts").performClick()
        ui.onNodeWithText("Your default SMS app changed", substring = true).performScrollTo().assertIsDisplayed()
        toggle.performScrollTo().assertIsOff().performClick()
        ui.onNodeWithText("example.replacement", substring = true).assertExists()
        ui.runOnIdle { system = system.copy(granted = false) }
        ui.onNodeWithText("Enable bank alerts").performClick()
        toggle.assertIsOff().assertIsNotEnabled()
    }

    @Test fun largerTextKeepsBankConsentAndSwitchReachable() {
        val approved = mutableStateOf<String?>(null)
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.6f)) {
                KharchaTheme(true) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(edge)) {
                            Tracking(Access(true, emptySet(), false, AlertFixture.APP), Connection(),
                                approved.value) { approved.value = it }
                        }
                    }
                }
            }
        }
        val toggle = ui.onNodeWithText("NIC ASIA text alerts")
        toggle.performScrollTo().assertIsDisplayed().performClick()
        ui.onNodeWithText("Enable bank alerts").assertIsDisplayed().performClick()
        toggle.performScrollTo().assertIsOn().performClick().assertIsOff()
    }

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
        ui.onAllNodesWithText("None yet").assertCountEquals(1)
        ui.captureFixture("tracking")
        ui.runOnIdle { access.value = Access(true, setOf(Source.WALLET), false) }
        ui.onNodeWithText("Granted").assertExists()
        ui.onNodeWithText("Disconnected").assertExists()
        ui.runOnIdle { status.value = Connection(connected = true) }
        ui.onNodeWithText("Connected").assertExists()
        ui.onAllNodesWithText("None yet").assertCountEquals(1)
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
