package np.kharcha

import android.content.Context
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class EntryFlowTest {
    @get:Rule val ui = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, LedgerDb::class.java).build()
    private val ledger = Ledger { db }
    private val actions = LedgerActions.from(ledger)

    private fun launch() {
        val today = LocalDate.now(kathmandu)
        ui.setContent {
            val data by remember { ledger.observe() }.collectAsState(LedgerState())
            KharchaTheme(false) {
                LedgerApp(
                    Dashboard(data, data.rows.overview(today)), Access(false, emptySet(), false),
                    Connection(), Options(true), actions, testPrivacy
                ) {}
            }
        }
    }

    private fun waitFor(label: String) {
        ui.waitUntil(10_000) { ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        ui.waitForIdle()
    }

    private fun rows() = runBlocking { ledger.observe().first().rows }

    @After fun close() = db.close()

    @Test fun manualIncomeCanBeAddedEditedAndRemoved() {
        launch()
        ui.onNodeWithText("Add entry").performClick()
        ui.onNodeWithText("Income").performClick()
        ui.onNodeWithText("NIC ASIA").performScrollTo().performClick().assertIsSelected()
        ui.onNodeWithText("Amount in NPR").performTextInput("120.25")
        ui.onNodeWithText("Merchant or recipient").performTextInput("Demo studio")
        ui.onNodeWithText("Merchant or recipient").performImeAction()
        ui.onNodeWithText("Amount in NPR").assertTextContains("120.25")
        ui.onNodeWithText("Add entry").performScrollTo()
        ui.captureFixture("manual")
        ui.onNodeWithText("Save entry").assertIsEnabled().assertIsDisplayed().performClick()
        ui.waitUntil(10_000) { rows().size == 1 }
        waitFor("Spent this month")
        assertEquals(12025L, rows().totals().income)
        assertEquals(Source.BANK, rows().single().source)
        ui.onNodeWithText("Transactions").performClick()
        waitFor("Demo studio")
        ui.onNodeWithText("Demo studio").performClick()
        ui.onNodeWithText("Manual").assertExists()
        ui.onNodeWithText("Edit entry").performScrollTo().performClick()
        ui.onNodeWithText("NIC ASIA").assertIsSelected()
        ui.onNodeWithText("Cash").performScrollTo().performClick().assertIsSelected()
        ui.onNodeWithText("Amount in NPR").performTextReplacement("75.50")
        ui.onNodeWithText("Amount in NPR").performImeAction()
        ui.onNodeWithText("Amount in NPR").assertTextContains("75.50")
        ui.onNodeWithText("Save changes").assertIsEnabled().assertIsDisplayed().performClick()
        ui.waitUntil(10_000) { rows().single().value == 7550L }
        waitFor("NPR 75.50")
        assertEquals(7550L, rows().single().value)
        assertEquals(Source.CASH, rows().single().source)
        ui.onNodeWithText("Delete entry").performScrollTo().performClick()
        ui.onNodeWithText("Cancel").performClick()
        assertEquals(1, rows().size)
        ui.onNodeWithText("Delete entry").performScrollTo().performClick()
        ui.onNodeWithText("Delete").performClick()
        waitFor("No transactions yet")
        assertTrue(rows().isEmpty())
    }

    @Test fun selectingOneRowUsesTheFullEditorAndLeavesItsNeighbourAlone() {
        runBlocking {
            for (name in listOf("First place", "Second place")) {
                ledger.addManual(Entry(
                    source = Source.BANK, time = 1_700_000_000_000, value = 2500L,
                    kind = Kind.PAYMENT, state = State.CONFIRMED, merchant = name, manual = true
                ))
            }
        }
        val untouched = rows().first()
        launch()
        ui.onNodeWithText("Transactions").performClick()
        waitFor("First place")
        ui.onNodeWithText("Select").performClick()
        ui.onNodeWithText("First place").performClick()
        ui.onNodeWithText("1 selected").assertIsDisplayed()
        ui.onNodeWithText("Edit").performClick()
        ui.onNodeWithText("NIC ASIA").assertIsSelected()
        ui.onNodeWithText("Cash").performScrollTo().performClick().assertIsSelected()
        ui.onNodeWithText("Note").performScrollTo().performTextInput("Lunch")
        ui.onNodeWithText("Note").performImeAction()
        ui.onNodeWithText("Save changes").assertIsEnabled().performClick()
        waitFor("Search transactions")
        waitFor("First place")
        assertEquals("Lunch", rows().last().note)
        assertEquals(Source.CASH, rows().last().source)
        assertEquals(2500L, rows().last().value)
        assertEquals(untouched, rows().first())
        ui.onNodeWithText("First place").performTouchInput { longClick() }
        ui.onNodeWithText("Delete").performClick()
        ui.onNodeWithText("Delete this entry?").assertExists()
        ui.onNode(hasText("Delete") and hasAnyAncestor(isDialog())).performClick()
        ui.waitUntil(5000) { rows().size == 1 }
        waitFor("Search transactions")
        assertEquals(untouched, rows().single())
    }

    @Test fun selectAllEditsAndDeletesOnlyFilteredRows() {
        runBlocking {
            listOf("Hidden shop", "Cafe one", "Cafe two").forEachIndexed { i, name ->
                ledger.addManual(Entry(
                    source = Source.CASH, time = 1_700_000_000_000L + i, value = 1200L + i, kind = Kind.PAYMENT,
                    state = State.CONFIRMED, merchant = name, manual = true
                ))
            }
        }
        launch()
        ui.onNodeWithText("Transactions").performClick()
        waitFor("Cafe two")
        ui.onNodeWithText("Search transactions").performTextInput("Cafe")
        ui.waitUntil(5000) { ui.onAllNodesWithText("Hidden shop").fetchSemanticsNodes().isEmpty() }
        waitFor("Cafe two")
        ui.onNodeWithText("Select").performClick()
        ui.onNodeWithText("Select all").performClick()
        ui.onNodeWithText("2 selected").assertIsDisplayed()
        ui.captureFixture("selection")
        ui.onNodeWithText("Edit").performClick()
        ui.onNodeWithText("New amount per entry in NPR").performScrollTo().performTextInput("42")
        ui.captureFixture("batch-edit")
        ui.onNodeWithText("Save changes").assertIsEnabled().performClick()
        ui.onNodeWithText("Apply changes").performClick()
        waitFor("Search transactions")
        assertEquals(listOf(4200L, 4200L, 1200L), rows().map { it.value })
        ui.onNodeWithText("Cafe two").performTouchInput { longClick() }
        ui.onNodeWithText("1 selected").assertIsDisplayed()
        ui.onNodeWithText("Cafe one").performClick()
        ui.onNodeWithText("2 selected").assertIsDisplayed()
        ui.onNodeWithText("Delete").performClick()
        ui.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(3, rows().size)
        ui.onNodeWithText("Delete").performClick()
        ui.onNode(hasText("Delete") and hasAnyAncestor(isDialog())).performClick()
        waitFor("No matches")
        assertEquals("Hidden shop", rows().single().merchant)
    }

    @Test fun monthlyWarningTracksEditsAndDeletes() {
        val amount = Entry(
            source = Source.CASH, time = System.currentTimeMillis(), value = 14000,
            kind = Kind.PAYMENT, state = State.CONFIRMED, merchant = "Demo", manual = true
        )
        runBlocking { ledger.addManual(amount) }
        launch()
        waitFor("Spent this month")
        ui.onNodeWithText("Analytics").performClick()
        ui.onNodeWithText("Monthly limits").performClick()
        ui.onNodeWithText("Monthly limit in NPR").performScrollTo().performTextInput("100")
        ui.onNodeWithText("Save limit").performScrollTo().performClick()
        waitFor("Over limit by NPR 40.00")
        ui.onNodeWithText("Monthly limits").performScrollTo()
        ui.captureFixture("limits")
        val old = rows().single()
        runBlocking { ledger.edit(old, old.copy(value = 6500)) }
        waitFor("NPR 35.00 left")
        runBlocking { ledger.delete(rows().single()) }
        waitFor("NPR 100.00 left")
        ui.onNodeWithText("Remove").performScrollTo().performClick()
        ui.onNode(hasText("Remove") and hasAnyAncestor(isDialog())).performClick()
        waitFor("No limits set")
    }
}
