package np.kharcha

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
fun LocalDate.shortDate(): String = format(dayFormat)
fun LocalDate.monthLabel(): String = format(monthFormat)

@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = edge, top = 16.dp, end = edge, bottom = 40.dp),
            content = content
        )
    }
}

@Composable
fun Primary(text: String, enabled: Boolean = true, action: () -> Unit) {
    Button(
        onClick = action, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = controlShape
    ) { Text(text, textAlign = TextAlign.Center) }
}

@Composable
fun Link(text: String, action: () -> Unit) {
    TextButton(onClick = action, shape = controlShape, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(text)
    }
}

@Composable
fun Empty(title: String, description: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = edge), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Emblem(R.drawable.ic_receipt_text to Accent.MINT, 48.dp)
        Text(title, style = MaterialTheme.typography.titleLarge)
        Caption(description)
    }
}

@Composable
fun Amount(value: Long) {
    val text = money(value)
    val scale = LocalDensity.current.fontScale
    val style = when {
        text.length > 17 || scale > 1.45f -> MaterialTheme.typography.titleLarge
        text.length > 13 || scale > 1.1f -> MaterialTheme.typography.headlineMedium
        else -> MaterialTheme.typography.headlineLarge
    }
    Text(
        text, style = style.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
fun EntryLine(row: Entry, selected: Boolean? = null, onLongPress: (() -> Unit)? = null, onClick: () -> Unit) {
    val symbol = if (row.kind.incoming) "+" else "−"
    val amount = symbol + money(row.value)
    val label = row.merchant.ifBlank { row.kind.label }
    val detail = when {
        row.state == State.EXCLUDED -> "Excluded"
        row.possibleDuplicate -> "Possible repeat"
        row.state == State.REVIEW -> "Review"
        row.kind.transfer || row.kind.incoming || row.kind == Kind.CASH -> row.kind.label
        else -> row.category.label
    }
    val ink = MaterialTheme.colorScheme
    val color = when {
        row.state == State.EXCLUDED -> ink.onSurfaceVariant
        row.state == State.REVIEW -> Accent.AMBER.ink()
        row.kind.incoming && !row.kind.transfer -> ink.primary
        else -> ink.onSurface
    }
    val amountStyle = MaterialTheme.typography.titleSmall.copy(
        textDecoration = if (row.state == State.EXCLUDED) TextDecoration.LineThrough else TextDecoration.None
    )
    val stacked = LocalDensity.current.fontScale > 1.16f || amount.length > 15
    val detailText = listOf(row.source.label, detail).distinct().joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().clip(controlShape)
            .background(if (selected == true) ink.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
            .combinedClickable(
                onClick = onClick, onLongClick = onLongPress, onLongClickLabel = if (onLongPress == null) null else "Select entry"
            ).semantics {
                if (selected != null) stateDescription = if (selected) "Selected" else "Not selected"
            }.heightIn(min = 70.dp).padding(horizontal = if (selected != null) 8.dp else 0.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected != null) {
            Checkbox(selected, null, modifier = Modifier.size(26.dp))
        } else Emblem(row.mark())
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                    maxLines = if (stacked) 2 else 1, overflow = TextOverflow.Ellipsis)
                if (!stacked) Text(amount, style = amountStyle, color = color)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (row.source != Source.CASH) SourceMark(row.source, 15.dp)
                Text(detailText, style = MaterialTheme.typography.bodySmall, color = ink.onSurfaceVariant, maxLines = 2,
                    overflow = TextOverflow.Ellipsis)
            }
            if (stacked) Text(amount, style = amountStyle, color = color)
        }
    }
    if (selected == null) HorizontalDivider(Modifier.padding(start = 50.dp), thickness = .5.dp)
    else Spacer(Modifier.height(4.dp))
}

@Composable
fun ProgressLine(label: String, value: Long, maximum: Long, ink: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary) {
    val track = MaterialTheme.colorScheme.outlineVariant
    Fact(label, money(value))
    Canvas(Modifier.fillMaxWidth().height(4.dp)) {
        drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2))
        if (value > 0 && maximum > 0) {
            val fraction = (value.toFloat() / maximum).coerceIn(0f, 1f)
            drawRoundRect(ink, size = Size(size.width * fraction, size.height), cornerRadius = CornerRadius(size.height / 2))
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
fun Trend(metrics: Metrics) {
    val values = metrics.daily
    if (values.isEmpty()) {
        Caption(metrics.dates.start.shortDate() + " – " + metrics.dates.end.shortDate())
        Caption("No spending recorded in this period")
        return
    }
    val ink = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val guide = MaterialTheme.colorScheme.outlineVariant
    val start = metrics.dates.start
    val end = metrics.dates.end
    // Bound geometry to a month of bars, even for a multi-year selection.
    val step = (metrics.dates.days + 30L) / 31L
    val count = ((metrics.dates.days + step - 1L) / step).toInt()
    val bins = LongArray(count)
    values.forEach { (date, value) ->
        val index = ((date.toEpochDay() - start.toEpochDay()) / step).toInt()
        bins[index] = Math.addExact(bins[index], value)
    }
    val high = bins.maxOrNull()!!.coerceAtLeast(0L)
    val low = bins.minOrNull()!!.coerceAtMost(0L)
    val description = bins.mapIndexed { i, value ->
        val first = start.plusDays(i * step)
        val last = minOf(first.plusDays(step - 1), end)
        val label = if (step == 1L) first.shortDate() else first.shortDate() + " to " + last.shortDate()
        label + " " + money(value)
    }.joinToString(". ")
    Caption(if (step == 1L) "Daily spending" else "Spending in $step-day intervals")
    Canvas(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(100.dp)
        .semantics { contentDescription = description }) {
        // Values stay in integer paisa until projected to screen coordinates here.
        val scale = size.height / (high.toFloat() - low.toFloat()).coerceAtLeast(1f)
        val baseline = high * scale
        val gap = size.width / bins.size
        val width = minOf(gap * 0.68f, 20.dp.toPx())
        drawLine(guide, Offset(0f, baseline), Offset(size.width, baseline), 1.dp.toPx())
        drawLine(guide.copy(alpha = .5f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2))
        bins.forEachIndexed { i, amount ->
            val x = (i + 0.5f) * gap
            if (amount == 0L) {
                drawCircle(guide, 1.5.dp.toPx(), Offset(x, baseline))
            } else {
                val h = maxOf(1f, abs(amount.toFloat()) * scale)
                val y = if (amount > 0L) baseline - h else baseline
                drawRoundRect(
                    if (amount > 0L) ink else muted, Offset(x - width / 2, y), Size(width, h),
                    CornerRadius(minOf(3.dp.toPx(), h / 2))
                )
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Caption(start.shortDate(), Modifier.weight(1f))
        if (start != end) Text(end.shortDate(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            color = muted, textAlign = TextAlign.End)
    }
    if (low < 0L) Caption("Below the line, refunds exceeded purchases")
}

@Composable
fun <T> Choice(label: String, selected: T, items: List<T>, name: (T) -> String, choose: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.fillMaxWidth().clip(controlShape).clickable { expanded = true }.heightIn(min = 64.dp)
            .padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(name(selected), style = MaterialTheme.typography.titleSmall)
            }
            Symbol(R.drawable.ic_chevron_down, 18.dp, MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }, shape = controlShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
            items.forEach { option ->
                DropdownMenuItem(
                    text = { Text(name(option), style = MaterialTheme.typography.bodyMedium) },
                    leadingIcon = when (option) {
                        is Source -> { { SourceMark(option, 26.dp) } }
                        is Category -> { { Emblem(option.mark(), 30.dp) } }
                        else -> null
                    },
                    trailingIcon = {
                        if (option == selected) Symbol(R.drawable.ic_check, 18.dp, MaterialTheme.colorScheme.primary)
                    },
                    onClick = {
                        choose(option)
                        expanded = false
                    }
                )
            }
        }
    }
    HorizontalDivider(thickness = .75.dp)
}
