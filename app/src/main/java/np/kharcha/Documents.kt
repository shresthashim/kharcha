package np.kharcha

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
internal fun Documents(view: Dashboard, model: DocumentModel, picker: (DocumentTask) -> Unit) {
    val phase = model.step
    BackHandler(phase is DocumentStep.Preview || phase is DocumentStep.Message) { model.reset() }
    when (phase) {
        DocumentStep.Idle -> DocumentOptions(view) { task, range -> model.choose(task, range, picker) }
        is DocumentStep.Preview -> StatementReview(phase.statement, model::confirm, model::reset)
        is DocumentStep.Message -> Page {
            Emblem(if (phase.error) R.drawable.ic_circle_alert to Accent.AMBER else R.drawable.ic_circle_check to Accent.MINT, 52.dp)
            Spacer(Modifier.height(18.dp))
            Title(phase.title)
            Spacer(Modifier.height(8.dp))
            Caption(phase.text)
            Spacer(Modifier.height(24.dp))
            Primary(stringResource(if (phase.error) R.string.back_to_files else R.string.done), action = model::reset)
        }
        else -> {
            if (phase is DocumentStep.Chosen) LaunchedEffect(phase) { model.process(view.data.rows) }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
    }
}

@Composable
private fun DocumentOptions(view: Dashboard, request: (DocumentTask, Dates?) -> Unit) {
    val today = view.summary.today
    val rows = view.data.rows
    var formatVisible by remember { mutableStateOf(false) }
    var from by remember { mutableStateOf(today.withDayOfMonth(1).toString()) }
    var to by remember { mutableStateOf(today.toString()) }
    val start = parseDay(from)
    val end = parseDay(to)
    val dates = if (start != null && end != null && start <= end && end <= today) Dates(start, end) else null
    val available = remember(rows, dates) {
        dates != null && rows.any { it.state == State.CONFIRMED && dateOf(it.time) in dates }
    }
    Page {
        Title(stringResource(R.string.documents))
        Section(stringResource(R.string.statement_import))
        SurfaceGroup {
            Shortcut(R.drawable.ic_file_down, stringResource(R.string.choose_csv), stringResource(R.string.preview_hint)) {
                request(DocumentTask.IMPORT, null)
            }
        }
        Link(stringResource(if (formatVisible) R.string.hide_format else R.string.show_format)) {
            formatVisible = !formatVisible
        }
        if (formatVisible) {
            Caption(stringResource(R.string.csv_format))
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.csv_example), style = MaterialTheme.typography.bodySmall)
        }
        Section(stringResource(R.string.export))
        Caption(stringResource(R.string.export_warning))
        Spacer(Modifier.height(14.dp))
        if (rows.isEmpty()) {
            Caption(stringResource(R.string.no_exports))
        } else {
            SurfaceGroup {
                Shortcut(R.drawable.ic_receipt_text, stringResource(R.string.save_csv),
                    pluralStringResource(R.plurals.export_count, rows.size, rows.size)) {
                    request(DocumentTask.CSV, null)
                }
            }
            Section(stringResource(R.string.spending_pdf))
            Caption(stringResource(R.string.pdf_scope))
            Spacer(Modifier.height(12.dp))
            DayField(stringResource(R.string.from_date), from) { from = it }
            Spacer(Modifier.height(8.dp))
            DayField(stringResource(R.string.to_date), to) { to = it }
            Spacer(Modifier.height(12.dp))
            if (!available) {
                Caption(stringResource(if (dates == null) R.string.report_invalid_dates else R.string.no_confirmed))
                Spacer(Modifier.height(12.dp))
            }
            Primary(stringResource(R.string.save_pdf), available) { request(DocumentTask.PDF, dates) }
        }
    }
}

@Composable
private fun StatementReview(preview: StatementPreview, confirm: () -> Unit, cancel: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize().padding(horizontal = edge)) {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 16.dp)) {
                item {
                    Title(stringResource(R.string.preview_statement))
                    Spacer(Modifier.height(14.dp))
                    SurfaceGroup {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            Fact(stringResource(R.string.new_entries), preview.newCount.toString())
                            HorizontalDivider(thickness = .5.dp)
                            Fact(stringResource(R.string.skipped_matches), preview.duplicates.toString())
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Caption(stringResource(R.string.review_hint))
                    Spacer(Modifier.height(8.dp))
                }
                items(preview.rows, key = { it.item.number }) { line -> StatementLine(line) }
            }
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            if (preview.newCount > 0) {
                Primary(pluralStringResource(R.plurals.import_count, preview.newCount, preview.newCount), action = confirm)
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Link(stringResource(if (preview.newCount == 0) R.string.done else android.R.string.cancel), cancel)
            }
        }
    }
}

@Composable
private fun StatementLine(line: PreviewLine) {
    val item = line.item
    val entry = item.detection
    val style = MaterialTheme.typography
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SourceMark(entry.source, 36.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(entry.merchant.ifBlank { entry.kind.label }, style = style.titleSmall)
            Caption(entry.source.label + " · " + recordedTime(entry.time))
            val summary = listOfNotNull(entry.kind.label, item.category?.label, entry.reference.ifEmpty { null })
            Caption(summary.joinToString(" · "))
            if (item.note.isNotBlank()) Caption(item.note)
            val status = when {
                line.duplicate -> R.string.skipped
                entry.state == State.EXCLUDED -> R.string.excluded
                entry.state == State.REVIEW -> R.string.in_review
                else -> null
            }
            val signed = (if (entry.kind.incoming) "+" else "−") + money(entry.value)
            Text(signed, style = style.titleSmall, color = if (line.duplicate) MaterialTheme.colorScheme.onSurfaceVariant
                else if (entry.kind.incoming) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            if (status != null) Text(stringResource(status), color = Accent.AMBER.ink(), style = style.labelLarge)
        }
    }
    HorizontalDivider(Modifier.padding(start = 48.dp), thickness = .5.dp)
}
