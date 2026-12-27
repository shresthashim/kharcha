package np.kharcha

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.ContextCompat
import java.io.OutputStream
import java.time.format.DateTimeFormatter
import java.util.Locale

// A single A4 statement summary. The compact report omits merchant, note and account details.
internal class Report(private val context: Context) {
    fun write(metrics: Metrics, target: OutputStream) {
        val emerald = Color.rgb(0, 93, 71)
        val black = Color.rgb(19, 39, 33)
        val grey = Color.rgb(77, 93, 85)
        val pale = Color.rgb(222, 240, 231)
        val date = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
        val pdf = PdfDocument()
        try {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
            try {
                val canvas = page.canvas
                val pen = Paint(Paint.ANTI_ALIAS_FLAG)
                fun label(text: String, x: Int, y: Int, size: Int = 11, color: Int = black,
                    bold: Boolean = false, right: Boolean = false
                ) {
                    pen.color = color
                    pen.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    pen.textSize = size.toFloat()
                    pen.textAlign = if (right) Paint.Align.RIGHT else Paint.Align.LEFT
                    canvas.drawText(text, x.toFloat(), y.toFloat(), pen)
                }
                fun line(y: Int) {
                    pen.color = pale
                    pen.strokeWidth = 1f
                    canvas.drawLine(40f, y.toFloat(), 555f, y.toFloat(), pen)
                }
                fun mark(asset: Int, x: Int, y: Int, size: Int) {
                    ContextCompat.getDrawable(context, asset)?.apply {
                        setBounds(x, y, x + size, y + size)
                        if (asset == R.drawable.ic_banknote) setTint(emerald)
                        draw(canvas)
                    }
                }
                fun fact(key: String, value: Long, y: Int, x: Int = 40) {
                    label(key, x, y, color = grey)
                    label(money(value), 555, y, bold = true, right = true)
                }

                mark(R.drawable.kharcha, 40, 30, 30)
                label("Kharcha", 78, 53, 21, emerald, true)
                label("Spending report", 555, 52, 13, black, true, true)
                line(70)
                label(metrics.dates.start.format(date) + " to " + metrics.dates.end.format(date) + "   /   Nepal time", 40, 95)
                val count = if (metrics.count == 1) "1 confirmed entry" else metrics.count.toString() + " confirmed entries"
                label(count, 555, 95, 11, grey, right = true)
                pen.color = emerald
                canvas.drawRoundRect(40f, 114f, 555f, 194f, 12f, 12f, pen)
                label("Net spending", 58, 139, 11, pale)
                label(money(metrics.totals.spent), 58, 173, 24, Color.WHITE, true)
                with(metrics.totals) {
                    fact("Income", income, 220)
                    fact("Refunds", refunds, 240)
                    fact("Cash withdrawals", cash, 260)
                    fact("Net cash flow", net, 280)
                }
                fact("Average per day", metrics.average, 300)
                line(315)
                label("Spending by source", 40, 342, 14, emerald, true)
                Source.entries.forEachIndexed { i, source ->
                    val y = 366 + i * 19
                    val icon = when (source) {
                        Source.WALLET -> R.drawable.esewa
                        Source.BANK -> R.drawable.mobank
                        Source.CASH -> R.drawable.ic_banknote
                    }
                    mark(icon, 40, y - 11, 14)
                    fact(source.label, metrics.sources[source] ?: 0L, y, 61)
                }
                line(421)
                label("Spending by category", 40, 448, 14, emerald, true)
                if (metrics.categories.isEmpty()) label("No spending in this period.", 40, 474, color = grey)
                val largest = metrics.categories.values.maxOrNull() ?: 0L
                metrics.categories.entries.sortedByDescending { it.value }.forEachIndexed { i, entry ->
                    val y = 474 + i * 20
                    fact(entry.key.label, entry.value, y)
                    if (entry.value > 0 && largest > 0) {
                        val top = y - 6f
                        pen.color = pale
                        canvas.drawRoundRect(238f, top, 370f, top + 4, 2f, 2f, pen)
                        pen.color = emerald
                        val width = 132f * entry.value.toFloat() / largest
                        canvas.drawRoundRect(238f, top, 238f + width, top + 4, 2f, 2f, pen)
                    }
                }
                line(737)
                label("Only confirmed records are included. Missed transactions can change these figures.", 40, 760, 10, grey)
                label("Refunds reduce spending. Cash withdrawals are separate. Internal transfers are excluded.", 40, 778, 10, grey)
                label("NPR   /   Kharcha", 40, 812, 10, emerald, true)
                label("1 / 1", 555, 812, 10, grey, right = true)
            } finally {
                pdf.finishPage(page)
            }
            pdf.writeTo(target)
        } finally {
            pdf.close()
        }
    }
}
