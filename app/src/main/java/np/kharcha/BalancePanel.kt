package np.kharcha

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.format.DateTimeFormatter
import java.util.Locale

private val abbreviated = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val quiet = Color(0xFFC1E4D6)

@Composable
private fun Accumulated(month: Metrics) {
    val levels = remember(month) {
        var value = 0L
        listOf(0L) + List(month.dates.days.toInt()) { i ->
            value = Math.addExact(value, month.daily[month.dates.start.plusDays(i.toLong())] ?: 0)
            value
        }
    }
    val description = "Cumulative spending. " + levels.drop(1).mapIndexed { i, amount ->
        month.dates.start.plusDays(i.toLong()).format(abbreviated) + " " + money(amount)
    }.joinToString(". ")
    Canvas(Modifier.fillMaxWidth().height(80.dp).padding(vertical = 8.dp, horizontal = 5.dp)
        .semantics { contentDescription = description }) {
        val high = levels.max().toFloat()
        val low = levels.min().toFloat()
        val scale = size.height / (high - low).coerceAtLeast(1f)
        val points = levels.mapIndexed { index, level ->
            Offset(size.width * index / levels.lastIndex, size.height - (level - low) * scale)
        }
        for (i in 0..2) {
            val y = i * size.height / 2f
            drawLine(quiet.copy(alpha = .16f), Offset(0f, y), Offset(size.width, y), .7.dp.toPx())
        }
        val line = Path().apply {
            moveTo(0f, points.first().y)
            for (i in 1..points.lastIndex) {
                val a = points[i - 1]
                val b = points[i]
                val middle = (a.x + b.x) / 2f
                cubicTo(middle, a.y, middle, b.y, b.x, b.y)
            }
        }
        val area = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(ice.copy(alpha = .28f), ice.copy(alpha = .015f))))
        drawPath(line, ice, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(ice.copy(alpha = .23f), 8.dp.toPx(), points.last())
        drawCircle(pine, 4.dp.toPx(), points.last())
        drawCircle(ice, 3.5.dp.toPx(), points.last(), style = Stroke(2.dp.toPx()))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(month.dates.start.format(abbreviated), style = MaterialTheme.typography.bodySmall, color = quiet)
        Text("Month to date", style = MaterialTheme.typography.bodySmall, color = quiet)
        Text(month.dates.end.format(abbreviated), style = MaterialTheme.typography.bodySmall, color = quiet)
    }
}

@Composable
private fun PanelValue(label: String, value: Long, incoming: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Symbol(if (incoming) R.drawable.ic_arrow_down_left else R.drawable.ic_activity, 16.dp, ice)
            Text(label, style = MaterialTheme.typography.bodySmall, color = quiet)
        }
        Text(money(value), style = MaterialTheme.typography.titleSmall, color = Color.White)
    }
}

@Composable
internal fun SpendingPanel(report: Overview, onClick: () -> Unit) {
    val totals = report.month.totals
    val figure = money(totals.spent).removePrefix("NPR ")
    val numberStyle = when {
        figure.length > 14 -> MaterialTheme.typography.headlineSmall
        figure.length > 10 -> MaterialTheme.typography.headlineMedium
        else -> MaterialTheme.typography.displaySmall
    }
    EmeraldSurface {
        Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Open analytics", onClick = onClick).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Spent this month", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = quiet)
                Symbol(R.drawable.ic_arrow_up_right, 20.dp, ice)
            }
            Text(buildAnnotatedString {
                withStyle(MaterialTheme.typography.titleMedium.copy(color = ice).toSpanStyle()) { append("NPR  ") }
                append(figure)
            }, style = numberStyle, color = Color.White)
            if (report.previous.count > 0) {
                val change = totals.spent - report.previous.totals.spent
                val label = when {
                    change == 0L -> "Same as last month"
                    change > 0L -> money(change) + " more than last month"
                    else -> money(-change) + " less than last month"
                }
                Text(label, color = quiet, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(12.dp))
            Accumulated(report.month)
            HorizontalDivider(Modifier.padding(vertical = 16.dp), color = quiet.copy(alpha = .23f))
            val wideValues = maxOf(money(totals.net).length, money(totals.income).length) > 13
            if (LocalDensity.current.fontScale > 1.18f || wideValues) {
                PanelValue("Monthly income", totals.income, true)
                Spacer(Modifier.height(8.dp))
                PanelValue("Net cash flow", totals.net, false)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PanelValue("Monthly income", totals.income, true, Modifier.weight(1f))
                    PanelValue("Net cash flow", totals.net, false, Modifier.weight(1f))
                }
            }
        }
    }
}
