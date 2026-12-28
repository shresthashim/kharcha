package np.kharcha

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

private val picked = Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload%2Fdemo.csv")
private fun localFile(number: Int) = Uri.parse("content://com.android.providers.downloads.documents/document/$number")
private val other = Uri.parse("content://example.invalid/document/demo")
private val example = """
    date,time,source,type,amount_npr,merchant,reference
    2025-01-10,12:00,eSewa,QR,320.50,Juniper Cafe,DEMO100
    2025-01-10,12:00,eSewa,QR,320.50,Juniper Cafe,DEMO100
    2025-01-10,12:30,NIC ASIA,INCOME,500.00,Demo Studio,DEMO200
""".trimIndent()

private class MemoryFiles : DocumentStreams {
    var opened = 0
    val saved = ByteArrayOutputStream()
    var content = example
    val statements = mutableMapOf<Uri, ByteArray>()
    override fun input(uri: Uri) = (statements[uri]?.inputStream() ?: content.byteInputStream()).also { opened++ }
    override fun output(uri: Uri) = saved.also { opened++ }
}

class DocumentTest {
    @get:Rule val ui = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, LedgerDb::class.java).build()
    private val ledger = Ledger { db }
    private val scope = MainScope()
    private val files = MemoryFiles()
    private val model = DocumentModel(ledger, scope, files, Report(context))

    @After fun close() {
        scope.cancel()
        db.close()
    }

    @Test fun pickerRejectsRemotePathsAndCanceledResults() {
        val contract = LocalDocument()
        for (task in DocumentTask.entries) {
            val intent = contract.createIntent(context, task)
            assertEquals(if (task == DocumentTask.IMPORT) Intent.ACTION_OPEN_DOCUMENT else Intent.ACTION_CREATE_DOCUMENT, intent.action)
            assertTrue(intent.hasCategory(Intent.CATEGORY_OPENABLE))
            assertTrue(intent.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY, false))
            assertEquals(0, intent.flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            assertEquals(task.mime, intent.type)
            assertEquals(task == DocumentTask.IMPORT, intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false))
            if (task == DocumentTask.IMPORT) {
                val types = intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)!!.toList()
                assertTrue(types.containsAll(listOf("text/csv", "application/pdf", "application/vnd.ms-excel",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")))
            }
        }
        val result = Intent().setData(picked)
        assertTrue(contract.parseResult(Activity.RESULT_CANCELED, result).isEmpty())
        assertEquals(listOf(picked), contract.parseResult(Activity.RESULT_OK, result))
        assertTrue(onDevice(picked))
        assertTrue(onDevice(Uri.parse("content://com.android.providers.downloads.documents/document/42")))
        listOf(other, Uri.parse("file:///sample"), Uri.parse("content://com.android.externalstorage.documents"),
            Uri.parse("content://com.android.externalstorage.documents.example/document/42")).forEach {
            assertFalse(onDevice(it))
        }
        // If Android killed the process or the request was canceled, a URI cannot trigger an export.
        model.returned(listOf(picked))
        assertEquals(DocumentStep.Idle, model.step)
        model.choose(DocumentTask.CSV, null) {}
        model.returned(emptyList())
        assertEquals(DocumentStep.Idle, model.step)
        model.choose(DocumentTask.CSV, null) {}
        model.returned(listOf(other))
        assertTrue((model.step as DocumentStep.Message).error)
        assertEquals(0, files.opened)
    }

    @Test fun previewSurvivesPickerLockAndRequiresConfirmation() {
        val day = LocalDate.of(2025, 1, 10)
        val unlocked = mutableStateOf(true)
        val night = mutableStateOf(false)
        val actions = LedgerActions.from(ledger)
        ui.setContent {
            if (unlocked.value) {
                val data by remember { ledger.observe() }.collectAsState(LedgerState())
                KharchaTheme(night.value) {
                    LedgerApp(Dashboard(data, data.rows.overview(day)), Access(false, emptySet(), false),
                        Connection(), Options(true), actions, testPrivacy, model, {
                            if (it == DocumentTask.IMPORT) unlocked.value = false else model.returned(listOf(picked))
                        }) {}
                }
            }
        }
        ui.onNode(hasText("Settings") or hasContentDescription("Settings")).performClick()
        ui.onNodeWithText("Import and export").performScrollTo().performClick()
        ui.onNodeWithText("Choose statements").performScrollTo().performClick()
        ui.runOnIdle {
            model.returned(listOf(picked))
            assertTrue(model.step is DocumentStep.Chosen)
            assertEquals(0, files.opened)
            unlocked.value = true
        }
        waitFor("Import 2 entries")
        ui.onNodeWithText("Matches to skip").assertExists()
        ui.onNodeWithText("Show skipped matches").performScrollTo().performClick()
        ui.onNodeWithText("Hide skipped matches").assertExists().performClick()
        ui.captureFixture("statement")
        assertTrue(runBlocking { ledger.observe().first().rows }.isEmpty())
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("Choose statements").assertExists()
        assertTrue(runBlocking { ledger.observe().first().rows }.isEmpty())
        ui.onNodeWithText("Choose statements").performClick()
        ui.runOnIdle {
            model.returned(listOf(picked))
            unlocked.value = true
        }
        waitFor("Import 2 entries")
        ui.onNodeWithText("Import 2 entries").performClick()
        waitFor("2 entries added")
        val rows = runBlocking { ledger.observe().first().rows }
        assertEquals(2, rows.size)
        assertEquals(32050L, rows.totals().spent)
        assertEquals(50000L, rows.totals().income)
        ui.onNodeWithText("Done").performScrollTo().performClick()
        waitFor("Save transactions as CSV")
        ui.runOnIdle { night.value = true }
        ui.captureFixture("documents-night")
        ui.onNodeWithText("Save transactions as CSV").performScrollTo().performClick()
        waitFor("CSV saved")
        assertEquals(2, StatementCsv.read(files.saved.toByteArray().inputStream(), System.currentTimeMillis()).size)
        ui.onNodeWithText("Done").performScrollTo().performClick()
        ui.onNodeWithText("From").performScrollTo().performTextReplacement("2025-01-11")
        ui.onNodeWithText("Save report as PDF").assertIsNotEnabled()
        ui.onNodeWithText("From").performTextReplacement("2025-01-10")
        files.saved.reset()
        ui.onNodeWithText("Save report as PDF").performScrollTo().assertIsEnabled().performClick()
        waitFor("PDF saved")
        assertEquals("%PDF", files.saved.toByteArray().take(4).toByteArray().toString(Charsets.US_ASCII))
    }

    private fun waitFor(label: String) {
        ui.waitUntil(15_000) { ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        ui.waitForIdle()
    }

    @Test fun malformedFileCannotCommitOrRevealItsContents() {
        files.content = "bad,header,synthetic-detail"
        ui.runOnIdle {
            model.choose(DocumentTask.IMPORT, null) {}
            model.returned(listOf(picked))
            model.process(emptyList())
        }
        ui.waitUntil(10_000) { model.step is DocumentStep.Message }
        val outcome = model.step as DocumentStep.Message
        assertTrue(outcome.error)
        assertFalse(outcome.text.contains("synthetic-detail"))
        assertTrue(runBlocking { ledger.observe().first().rows }.isEmpty())
    }

    @Test fun multipleSelectionRejectsOneRemoteOrExcessFileBeforeOpeningAnything() {
        val selected = ClipData.newRawUri("Demo", localFile(1)).apply { addItem(ClipData.Item(other)) }
        val result = Intent().apply { clipData = selected }
        val uris = LocalDocument().parseResult(Activity.RESULT_OK, result)
        assertEquals(listOf(localFile(1), other), uris)
        val many = (1..MAX_IMPORT_FILES + 1).map(::localFile)
        ui.runOnIdle {
            for (items in listOf(uris, many)) {
                model.choose(DocumentTask.IMPORT, null) {}
                model.returned(items)
                assertTrue((model.step as DocumentStep.Message).error)
                model.reset()
            }
            assertEquals(0, files.opened)
        }
    }

    @Test fun entireSelectionFailsOnOneInvalidReport() {
        files.statements[localFile(1)] = StatementFixtures.xlsx()
        files.statements[localFile(2)] = StatementFixtures.pdf(listOf(StatementFixtures.page.dropLast(5)))
        ui.runOnIdle {
            model.choose(DocumentTask.IMPORT, null) {}
            model.returned(listOf(localFile(1), localFile(2)))
            model.process(emptyList())
        }
        ui.waitUntil(15_000) { model.step is DocumentStep.Message }
        val outcome = model.step as DocumentStep.Message
        assertTrue(outcome.error)
        assertTrue(outcome.text.startsWith("File 2 of 2."))
        assertFalse(outcome.text.contains("DEMO"))
        assertTrue(runBlocking { ledger.observe().first().rows }.isEmpty())
    }

    @Test fun combinedProviderPreviewCommitsOnceReconcilesAndSkipsBothExcelVariants() {
        val day = LocalDate.of(2025, 1, 10)
        val night = mutableStateOf(false)
        files.statements[localFile(1)] = legacyWorkbook()
        files.statements[localFile(2)] = StatementFixtures.pdf()
        val actions = LedgerActions.from(ledger)
        ui.setContent {
            val data by remember { ledger.observe() }.collectAsState(LedgerState())
            KharchaTheme(night.value) {
                LedgerApp(Dashboard(data, data.rows.overview(day)), Access(false, emptySet(), false),
                    Connection(), Options(true), actions, testPrivacy, model, {
                        model.returned(listOf(localFile(1), localFile(2)))
                    }) {}
            }
        }
        ui.onNodeWithText("Import a statement").performScrollTo().performClick()
        waitFor("Choose statements")
        ui.captureFixture("documents")
        ui.onNodeWithText("Choose statements").performScrollTo().performClick()
        waitFor("Import 5 entries")
        val phase = model.step as DocumentStep.Preview
        assertEquals(listOf(StatementFormat.ESEWA_XLS, StatementFormat.MOBANK_PDF), phase.formats)
        assertEquals(1, phase.unsettled)
        assertEquals(69525L, phase.statement.debits)
        assertEquals(70000L, phase.statement.credits)
        assertTrue(runBlocking { ledger.observe().first().rows }.isEmpty())
        ui.captureFixture("provider-statement")
        ui.runOnIdle { night.value = true }
        ui.captureFixture("provider-statement-night")
        ui.onNodeWithText("Import 5 entries").performClick()
        waitFor("5 entries added")
        val data = runBlocking { ledger.observe().first() }
        assertEquals(5, data.rows.size)
        assertEquals(1, data.rows.map { it.batchId }.distinct().size)
        assertTrue(data.lastSeen.isEmpty())
        assertEquals(2, data.rows.count { it.kind == Kind.MOVE_OUT || it.kind == Kind.MOVE_IN })
        assertEquals(19525L, data.rows.totals().spent)
        assertEquals(20000L, data.rows.totals().income)
        files.statements[localFile(1)] = StatementFixtures.xlsx(shared = true)
        ui.onNodeWithText("Done").performScrollTo().performClick()
        ui.onNodeWithText("Choose statements").performScrollTo().performClick()
        waitFor("Statement preview")
        val second = (model.step as DocumentStep.Preview).statement
        assertEquals(5, second.duplicates)
        assertEquals(0, second.newCount)
        ui.onNodeWithText("Import 5 entries").assertDoesNotExist()
        ui.onNodeWithText("Done").performClick()
        assertEquals(data, runBlocking { ledger.observe().first() })
    }

    @Test fun reportRendersAFullPageWithEveryCategory() {
        val view = demo()
        val rows = Category.entries.mapIndexed { i, category ->
            view.data.rows.first().copy(id = i + 1L, category = category, value = (i + 1) * 4125L)
        }
        val file = File(context.filesDir, "demo-report.pdf")
        file.outputStream().use { Report(context).write(rows.metrics(view.summary.month.dates), it) }
        PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
            assertEquals(1, renderer.pageCount)
            renderer.openPage(0).use { page ->
                assertEquals(595, page.width)
                assertEquals(842, page.height)
                val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                assertNotEquals(bitmap.getPixel(300, 10), bitmap.getPixel(300, 125))
                bitmap.recycle()
            }
        }
        if (InstrumentationRegistry.getArguments().getString("captureFixtures") != "true") file.delete()
    }
}
