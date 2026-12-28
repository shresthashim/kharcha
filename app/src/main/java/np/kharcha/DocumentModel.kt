package np.kharcha

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal interface DocumentStreams {
    fun input(uri: Uri): InputStream
    fun output(uri: Uri): OutputStream
}

internal class DeviceStreams(private val resolver: ContentResolver) : DocumentStreams {
    override fun input(uri: Uri) = checkNotNull(resolver.openInputStream(uri))
    override fun output(uri: Uri) = checkNotNull(resolver.openOutputStream(uri, "wt"))
}

internal sealed interface DocumentStep {
    data object Idle : DocumentStep
    class Picking(val task: DocumentTask, val dates: Dates?) : DocumentStep
    class Chosen(val request: Picking, val uris: List<Uri>) : DocumentStep
    data object Working : DocumentStep
    class Preview(
        val statement: StatementPreview,
        val formats: List<StatementFormat>,
        val unsettled: Int
    ) : DocumentStep
    class Message(val title: String, val text: String, val error: Boolean = false) : DocumentStep
}

// A picker can outlive the unlocked UI. Hold only an in-memory request until the ledger is visible again.
// Never persist the URI grant, path, preview, or stream in the navigation back stack or saved state.
internal class DocumentModel(
    private val ledger: Ledger,
    private val scope: CoroutineScope,
    private val files: DocumentStreams,
    private val renderer: Report
) {
    var step by mutableStateOf<DocumentStep>(DocumentStep.Idle)
        private set

    fun choose(task: DocumentTask, dates: Dates?, launch: (DocumentTask) -> Unit) {
        if (step != DocumentStep.Idle) return
        step = DocumentStep.Picking(task, dates)
        try {
            launch(task)
        } catch (_: RuntimeException) {
            step = DocumentStep.Message("Files unavailable", "Check that the Android file picker is enabled.", true)
        }
    }

    fun returned(uris: List<Uri>) {
        val request = step as? DocumentStep.Picking ?: return
        step = when {
            uris.isEmpty() -> DocumentStep.Idle
            uris.size > MAX_IMPORT_FILES -> DocumentStep.Message("Too many files",
                "Choose up to $MAX_IMPORT_FILES statements at a time.", true)
            request.task != DocumentTask.IMPORT && uris.size != 1 ->
                DocumentStep.Message("Choose one file", "Select a single destination for the export.", true)
            !uris.all(::onDevice) -> DocumentStep.Message("Choose on-device storage",
                "Use Downloads or a folder on this device. Kharcha cannot open this location.", true)
            else -> DocumentStep.Chosen(request, uris.distinct())
        }
    }

    fun reset() {
        if (step is DocumentStep.Message || step is DocumentStep.Preview) step = DocumentStep.Idle
    }

    fun process(rows: List<Entry>) {
        val choice = step as? DocumentStep.Chosen ?: return
        run {
            when (choice.request.task) {
                DocumentTask.IMPORT -> preview(choice.uris)
                DocumentTask.CSV -> {
                    ledger.prepareExport(rows)
                    files.output(choice.uris.single()).use { StatementCsv.write(rows, it) }
                    DocumentStep.Message("CSV saved", "Keep your file private. It includes notes and transaction details.")
                }
                DocumentTask.PDF -> {
                    val report = rows.metrics(checkNotNull(choice.request.dates))
                    files.output(choice.uris.single()).use { renderer.write(report, it) }
                    DocumentStep.Message("PDF saved", "Your spending report includes confirmed entries for the chosen dates.")
                }
            }
        }
    }

    private suspend fun preview(uris: List<Uri>): DocumentStep.Preview {
        val now = System.currentTimeMillis()
        val rows = mutableListOf<StatementRow>()
        val formats = mutableListOf<StatementFormat>()
        var skipped = 0
        for ((index, uri) in uris.withIndex()) {
            val parsed = try {
                files.input(uri).use { StatementFile.read(it, now) }
            } catch (e: StatementProblem) {
                if (uris.size == 1) throw e
                throw StatementProblem("File ${index + 1} of ${uris.size}. ${e.reason}")
            }
            skipped += parsed.skipped
            statementCheck(rows.size + parsed.rows.size + skipped <= StatementCsv.MAX_ROWS,
                "Select up to 5,000 transactions in total.")
            formats.add(parsed.format)
            rows.addAll(parsed.rows)
        }
        return DocumentStep.Preview(ledger.preview(rows), formats, skipped)
    }

    fun confirm() {
        val preview = step as? DocumentStep.Preview ?: return
        if (preview.statement.newCount == 0) return
        run {
            val added = ledger.importStatement(preview.statement)
            val title = when (added) {
                0 -> "Already imported"
                1 -> "1 entry added"
                else -> "$added entries added"
            }
            DocumentStep.Message(title, "Check Transactions for the results. Possible repeats go to Review.")
        }
    }

    private fun run(block: suspend () -> DocumentStep) {
        step = DocumentStep.Working
        scope.launch(Dispatchers.Main.immediate) {
            step = try {
                withContext(Dispatchers.IO) { block() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: StatementProblem) {
                DocumentStep.Message("Check your statement", e.reason, true)
            } catch (_: Exception) {
                DocumentStep.Message("File unavailable",
                    "Check storage space and file access. Discard any incomplete output and try again.", true)
            }
        }
    }
}
