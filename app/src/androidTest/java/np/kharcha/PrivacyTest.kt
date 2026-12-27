package np.kharcha

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PrivacyTest {
    @get:Rule val ui = createComposeRule()

    @Test fun unavailableAuthenticationCannotExposeTheLedger() {
        var requests = 0
        val actions = PrivacyActions({ false }, {}, {}, { requests++ }, {})
        ui.setContent { KharchaTheme(true) { Surface(Modifier.fillMaxSize()) { Locked(actions) } } }
        ui.onNodeWithText("Kharcha is locked").assertIsDisplayed()
        ui.onNodeWithText("Transactions").assertDoesNotExist()
        ui.captureFixture("locked")
        ui.onNodeWithText("Unlock").performClick()
        ui.runOnIdle { assertEquals(1, requests) }
        ui.onNodeWithText("Kharcha is locked").assertExists()
    }

    @Test fun changingTheTimeoutRequestsVerificationAndErasureCanBeCancelled() {
        var requested: LockDelay? = null
        var erase = false
        val actions = PrivacyActions({ true }, { requested = it }, {}, {}, { erase = true })
        ui.setContent {
            KharchaTheme(false) {
                Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                    Privacy(Options(true), Access(false, emptySet(), false), actions)
                }
            }
        }
        ui.captureFixture("privacy")
        ui.onNodeWithText("Lock after leaving Kharcha").performScrollTo().performClick()
        ui.onNodeWithText("After 1 minute").performClick()
        ui.runOnIdle { assertEquals(LockDelay.MINUTE, requested) }
        ui.onNodeWithText("Off").assertExists()
        ui.onNodeWithText("Erase all data").performScrollTo().performClick()
        ui.onNodeWithText("Cancel").performClick()
        ui.runOnIdle { assertFalse(erase) }
        ui.onNodeWithText("Erase all data").performClick()
        ui.onNodeWithText("Erase data").performClick()
        ui.runOnIdle { assertTrue(erase) }
    }

    @Test fun notificationAccessMustBeRevokedBeforeLocalReset() {
        ui.setContent {
            KharchaTheme(false) {
                Privacy(Options(true), Access(true, emptySet(), false), testPrivacy)
            }
        }
        ui.onNodeWithText("Erase all data").performScrollTo().assertIsNotEnabled()
    }
}
