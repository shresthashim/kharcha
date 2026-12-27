package np.kharcha

import android.view.WindowManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

private val testDay = LocalDate.of(2026, 5, 23)
private val access = Access(true, Source.providers.toSet(), false)
private val connected = Connection(connected = true)
internal val testPrivacy = PrivacyActions({ false }, {}, {}, {}, {})
private val testActions = LedgerActions({ 0L }, { _, _, _ -> }, { }, { }, { })

internal fun demo(): Dashboard {
    val names = listOf("Juniper Cafe", "Orchard Mart", "Valley Taxi", "Cedar Books", "River Pharmacy")
    val costs = listOf(36500L, 124050L, 23000L, 64000L, 29000L, 87000L, 14600L, 50000L, 34100L, 12900L, 51000L)
    val rows = costs.mapIndexed { index, amount ->
        val name = names[index % names.size]
        Entry(
            index + 1L, Source.entries[index % 2],
            testDay.minusDays(index * 2L).atTime(12, 15).atZone(kathmandu).toInstant().toEpochMilli(),
            amount, Kind.QR, State.CONFIRMED, name, "FIXTURE-" + index.toString().padStart(2, '0'),
            category = classify(name, Kind.QR, null)
        )
    } + Entry(
        20, Source.BANK, testDay.withDayOfMonth(1).atStartOfDay(kathmandu).toInstant().toEpochMilli(),
        3400000, Kind.INCOME, State.CONFIRMED
    )
    val data = LedgerState(rows = rows, lastSeen = mapOf(Source.WALLET to rows.first().time))
    return Dashboard(data, rows.overview(testDay))
}

class AppTest {
    @get:Rule val ui = createComposeRule()

    @Test fun fixtureNavigationAndSearch() {
        val theme = mutableStateOf(ThemeChoice.LIGHT)
        val view = demo()
        ui.setContent {
            KharchaTheme(theme.value == ThemeChoice.DARK) {
                LedgerApp(view, access, connected, Options(true, theme.value), testActions, testPrivacy) { theme.value = it }
            }
        }
        ui.onNodeWithText("Spent this month").assertIsDisplayed()
        ui.captureFixture("home")
        ui.runOnIdle { theme.value = ThemeChoice.DARK }
        ui.captureFixture("home-dark")
        ui.onNodeWithText("Transactions").performClick()
        ui.onNodeWithText("Search transactions").assertIsDisplayed()
        ui.waitUntil(5000) { ui.onAllNodesWithText("Juniper Cafe").fetchSemanticsNodes().isNotEmpty() }
        ui.captureFixture("history")
        ui.onNodeWithText("Search transactions").performTextInput("FIXTURE-01")
        ui.waitUntil(5000) { ui.onAllNodesWithText("Juniper Cafe").fetchSemanticsNodes().isEmpty() }
        ui.waitUntil(5000) { ui.onAllNodesWithText("Orchard Mart").fetchSemanticsNodes().size == 1 }
        ui.onNodeWithText("Orchard Mart").performClick()
        ui.onNodeWithText("Record").assertExists()
        ui.captureFixture("details")
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("Analytics").performClick()
        ui.onNodeWithText("Net spending").assertExists()
        ui.captureFixture("analytics")
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithText("Tracking health").performClick()
        ui.onNodeWithText("Connected").assertExists()
    }

    @Test fun customPeriodRefusesReversedDatesAndCountsBothEndpoints() {
        val view = demo()
        ui.setContent {
            KharchaTheme(false) { Analytics(view) {} }
        }
        ui.onNodeWithText("Period").performClick()
        ui.onNodeWithText("Custom dates").performClick()
        ui.onNodeWithText("From").performTextReplacement("2026-05-21")
        ui.onNodeWithText("Through").performTextReplacement("2026-05-20")
        ui.onNodeWithText("Enter a valid range ending on or before today.").assertExists()
        ui.onNodeWithText("Net spending").assertDoesNotExist()
        ui.onNodeWithText("Through").performTextReplacement("2026-05-23")
        ui.waitUntil(5000) { ui.onAllNodesWithText("NPR 1,605.50").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Period").performScrollTo().performClick()
        ui.onNodeWithText("Last month").performClick()
        ui.waitUntil(5000) { ui.onAllNodesWithText("No confirmed records").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun nightWelcomeManualExpenseAndSettings() {
        val screen = mutableIntStateOf(0)
        val view = demo()
        ui.setContent {
            KharchaTheme(true) {
                Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                    when (screen.intValue) {
                        0 -> Welcome(access.copy(granted = false)) { screen.intValue = 1 }
                        1 -> SettingsPage(Options(true, ThemeChoice.DARK), {}, {})
                        2 -> EditEntry(null, testActions) {}
                        3 -> History(view.data.rows, false, testActions, Filters(), {}, {}, {})
                        else -> Home(view, access, connected) {}
                    }
                }
            }
        }
        ui.captureFixture("welcome-night")
        ui.onNodeWithText("Continue without access").performScrollTo().performClick()
        ui.onNodeWithText("Privacy and security").assertExists()
        ui.captureFixture("settings-night")
        ui.runOnIdle { screen.intValue = 2 }
        ui.onNodeWithText("Amount in NPR").performTextInput("249.50")
        ui.onNodeWithText("Cash").assertIsSelected()
        ui.onNodeWithText("eSewa").performScrollTo().performClick().assertIsSelected()
        ui.onNodeWithText("Add entry").performScrollTo()
        ui.captureFixture("expense-night")
        ui.onNodeWithText("Save entry").assertIsEnabled()
        ui.runOnIdle { screen.intValue = 3 }
        ui.waitUntil(5000) { ui.onAllNodesWithText("Juniper Cafe").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Filters").performClick()
        ui.captureFixture("filters-night")
        ui.onNodeWithText("Payment source").performClick()
        ui.onNodeWithText("NIC ASIA").performClick()
        ui.onNodeWithText("Apply filters").performScrollTo().assertIsEnabled()
        ui.runOnIdle { screen.intValue = 4 }
        ui.onNodeWithText("Spending by source").performScrollTo()
        ui.captureFixture("providers-night")
    }

    @Test fun welcomeExplainsAccessAndSkip() {
        var skipped = false
        ui.setContent {
            KharchaTheme(false) {
                Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                    Welcome(access.copy(granted = false)) { skipped = true }
                }
            }
        }
        ui.captureFixture("welcome")
        ui.onNodeWithText("Continue without access").performScrollTo().performClick()
        ui.runOnIdle { assertTrue(skipped) }
    }

    @Test fun emptyHomeAndLargeText() {
        val empty = Dashboard(LedgerState(), emptyList<Entry>().overview(testDay))
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.6f)) {
                KharchaTheme(false) {
                    LedgerApp(empty, access.copy(granted = false), Connection(), Options(true), testActions, testPrivacy) {}
                }
            }
        }
        ui.onNodeWithText("Your ledger is empty").assertExists()
        ui.captureFixture("empty-large")
        ui.onNodeWithText("Open notification access").performScrollTo().assertIsDisplayed()
    }
}

class LaunchTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun realActivityProtectsFirstRunAndOpensAnEmptyLedger() {
        assertTrue(ui.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
        ui.waitUntil(10_000) { ui.onAllNodesWithText("Continue without access").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Continue without access").performScrollTo().performClick()
        ui.waitUntil(15_000) { ui.onAllNodesWithText("Your ledger is empty").fetchSemanticsNodes().isNotEmpty() }
        ui.activityRule.scenario.recreate()
        ui.waitUntil(10_000) { ui.onAllNodesWithText("Your ledger is empty").fetchSemanticsNodes().isNotEmpty() }
        val options = Preferences(ui.activity.applicationContext)
        try {
            kotlinx.coroutines.runBlocking { options.lock(LockDelay.IMMEDIATE) }
            ui.waitUntil(5000) { ui.onAllNodesWithText("Kharcha is locked").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Your ledger is empty").assertDoesNotExist()
            ui.activityRule.scenario.recreate()
            ui.waitUntil(5000) { ui.onAllNodesWithText("Kharcha is locked").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Transactions").assertDoesNotExist()
        } finally {
            kotlinx.coroutines.runBlocking { options.lock(LockDelay.OFF) }
        }
    }
}
