package np.kharcha

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
internal fun Documents(view: Dashboard, model: DocumentModel, picker: (DocumentTask) -> Unit) {
    val phase = model.step
    BackHandler(phase is DocumentStep.Preview || phase is DocumentStep.Message) { model.reset() }
    when (phase) {
        DocumentStep.Idle -> DocumentOptions(view) { task, range -> model.choose(task, range, picker) }
        is DocumentStep.Preview -> StatementReview(phase, model::confirm, model::reset)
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
        Spacer(Modifier.height(20.dp))
        SurfaceGroup {
            FileFormats(StatementFormat.entries)
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                Primary(stringResource(R.string.choose_statements)) { request(DocumentTask.IMPORT, null) }
                Spacer(Modifier.height(10.dp))
                Caption(pluralStringResource(R.plurals.preview_hint, MAX_IMPORT_FILES, MAX_IMPORT_FILES))
            }
        }
        Link(stringResource(if (formatVisible) R.string.hide_format else R.string.show_format)) {
            formatVisible = !formatVisible
        }
        if (formatVisible) {
            Caption(stringResource(R.string.statement_guide))
            Spacer(Modifier.height(8.dp))
            Caption(stringResource(R.string.statement_limits))
            Spacer(Modifier.height(12.dp))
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
private fun FileFormats(formats: List<StatementFormat>) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val xls = StatementFormat.ESEWA_XLS in formats
        val xlsx = StatementFormat.ESEWA_XLSX in formats
        if (xls || xlsx) {
            val label = when {
                xls && xlsx -> stringResource(R.string.esewa_excel)
                xls -> "XLS"
                else -> "XLSX"
            }
            FileFormat(Source.WALLET.label, label) { SourceMark(Source.WALLET, 32.dp) }
        }
        if (StatementFormat.MOBANK_PDF in formats) {
            FileFormat(stringResource(R.string.mobank), "PDF") { SourceMark(Source.BANK, 32.dp) }
        }
        if (StatementFormat.CSV in formats) {
            FileFormat("Kharcha", "CSV") {
                Image(painterResource(R.drawable.kharcha), null, Modifier.size(32.dp))
            }
        }
    }
}

@Composable
private fun FileFormat(provider: String, extension: String, mark: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        mark()
        Text(provider, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) {
            Text(extension, Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun PreviewCounts(phase: DocumentStep.Preview) {
    val counts = listOfNotNull(
        stringResource(R.string.new_entries) to phase.statement.newCount,
        stringResource(R.string.skipped_matches) to phase.statement.duplicates,
        if (phase.unsettled > 0) stringResource(R.string.skipped_unsettled) to phase.unsettled else null
    )
    if (LocalDensity.current.fontScale > 1.16f) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for ((label, count) in counts) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Caption(label, Modifier.weight(1f))
                    Text(count.toString(), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    } else {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((label, count) in counts) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(count.toString(), style = MaterialTheme.typography.titleLarge)
                    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PreviewSummary(phase: DocumentStep.Preview) {
    val preview = phase.statement
    val providerFile = phase.formats.any { it != StatementFormat.CSV }
    SurfaceGroup {
        if (providerFile) {
            FileFormats(phase.formats)
            HorizontalDivider(thickness = .5.dp)
        }
        PreviewCounts(phase)
        if (providerFile && preview.newCount > 0) {
            HorizontalDivider(thickness = .5.dp)
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Fact(stringResource(R.string.outgoing_new), money(preview.debits))
                Fact(stringResource(R.string.incoming_new), money(preview.credits))
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    val hints = listOfNotNull(
        if (StatementFormat.MOBANK_PDF in phase.formats) stringResource(R.string.verify_pdf_source) else null,
        if (providerFile && preview.newCount > 0) stringResource(R.string.amount_hint) else null
    )
    Caption(if (hints.isEmpty()) stringResource(R.string.review_hint) else hints.joinToString(" "))
}

@Composable
private fun StatementReview(phase: DocumentStep.Preview, confirm: () -> Unit, cancel: () -> Unit) {
    val preview = phase.statement
    var showMatches by remember(phase) { mutableStateOf(preview.newCount == 0) }
    val shown = remember(phase, showMatches) {
        if (showMatches) preview.rows else preview.rows.filterNot { it.duplicate }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize().padding(horizontal = edge)) {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 16.dp)) {
                item {
                    Title(stringResource(R.string.preview_statement))
                    Spacer(Modifier.height(14.dp))
                    PreviewSummary(phase)
                    if (preview.newCount > 0 && preview.duplicates > 0) {
                        Link(stringResource(if (showMatches) R.string.hide_matches else R.string.show_matches)) {
                            showMatches = !showMatches
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                items(shown) { line -> StatementLine(line) }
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
    val signed = (if (entry.kind.incoming) "+" else "−") + money(entry.value)
    val ink = MaterialTheme.colorScheme
    val amountColor = when {
        line.duplicate || entry.state == State.EXCLUDED -> ink.onSurfaceVariant
        entry.kind.incoming && !entry.kind.transfer -> ink.primary
        else -> ink.onSurface
    }
    val stacked = LocalDensity.current.fontScale > 1.16f || signed.length > 15
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SourceMark(entry.source, 36.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(entry.merchant.ifBlank { entry.kind.label }, Modifier.weight(1f), style = style.titleSmall)
                if (!stacked) Text(signed, style = style.titleSmall, color = amountColor)
            }
            if (stacked) Text(signed, style = style.titleSmall, color = amountColor)
            Caption(entry.source.label + " · " + recordedTime(entry.time))
            val summary = listOfNotNull(entry.kind.label.takeIf { entry.merchant.isNotBlank() },
                item.category?.label, entry.reference.ifEmpty { null })
            if (summary.isNotEmpty()) Caption(summary.joinToString(" · "))
            if (item.note.isNotBlank()) Caption(item.note)
            val status = when {
                line.duplicate -> R.string.skipped
                entry.state == State.EXCLUDED -> R.string.excluded
                entry.state == State.REVIEW -> R.string.in_review
                else -> null
            }
            if (status != null) Text(stringResource(status), color = Accent.AMBER.ink(), style = style.labelLarge)
        }
    }
    HorizontalDivider(Modifier.padding(start = 48.dp), thickness = .5.dp)
}
