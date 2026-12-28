package np.kharcha

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

internal const val SHEET_LIMIT = StatementCsv.MAX_ROWS + 64
internal const val MAX_STRINGS = SHEET_LIMIT * 8
internal const val MAX_CELL = 1024

// Sparse cells are common in the report heading and totals. Never allocate by workbook dimensions.
internal class StatementSheet {
    var date1904 = false
    val rows = sortedMapOf<Int, MutableMap<Int, String>>()

    fun put(row: Int, column: Int, value: String) {
        if (value.isBlank()) return
        require(row in 1..SHEET_LIMIT && column in 0..7 && value.length <= MAX_CELL)
        val cells = rows.getOrPut(row) { mutableMapOf() }
        require(cells.put(column, value.trim()) == null)
    }
}

private val header = listOf("reference code", "date time", "description", "dr", "cr", "status", "balance (npr)")
private val unsettled = setOf("pending", "canceled", "cancelled", "time out", "timeout", "failed", "rejected", "reversed")
private val summaryLabels = unsettled + setOf("complete", "total")
private val referenceCode = Regex("""[A-Za-z0-9][A-Za-z0-9_./-]{0,63}""")
private val serialDate = Regex("""[0-9]{4,5}(?:\.[0-9]{1,16})?""")

// Excel's 1900 and 1904 date systems are distinct. Restrict serials to modern dates and
// round the time once to milliseconds, the same precision used by the ledger.
private fun sheetTime(text: String, date1904: Boolean, now: Long): Long? {
    if (!serialDate.matches(text)) return statementTime(text, now)
    val epoch = if (date1904) LocalDate.of(1904, 1, 1) else LocalDate.of(1899, 12, 30)
    val millis = text.toBigDecimal().multiply(BigDecimal(86_400_000)).setScale(0, RoundingMode.HALF_UP).longValueExact()
    val date = epoch.atStartOfDay().plusNanos(millis % 86_400_000 * 1_000_000).plusDays(millis / 86_400_000)
    return date.atZone(kathmandu).toInstant().toEpochMilli().takeIf { it in 1..now }
}

internal fun esewaStatement(sheet: StatementSheet, format: StatementFormat, now: Long): StatementFile {
    val layoutError = "Choose an eSewa Statement Report with Reference Code, Date Time, Dr., Cr., Status and Balance (NPR)."
    val headers = sheet.rows.filterValues { cells ->
        val labels = cells.values.map { it.lowercase().removeSuffix(".") }
        labels.containsAll(header) && labels.all { it in header || it == "channel" } && labels.distinct().size == labels.size
    }
    statementCheck(headers.size == 1 && headers.keys.single() <= 32, layoutError)
    val start = headers.keys.single()
    val columns = headers.getValue(start).entries.associate { it.value.lowercase().removeSuffix(".") to it.key }
    val postings = mutableListOf<Posting>()
    val identities = mutableSetOf<String>()
    var skipped = 0
    var totalSeen = false
    var debit = 0L
    var credit = 0L
    var otherDebit = 0L
    var otherCredit = 0L
    val counts = mutableMapOf<String, Int>()
    for ((line, cells) in sheet.rows) {
        if (line <= start) continue
        fun value(column: String) = cells[columns.getValue(column)].orEmpty()
        val status = value("status").lowercase()
        val details = value("description")
        if (totalSeen) {
            // The provider appends status counts in columns A and B, never additional transactions.
            val label = cells[0]?.lowercase().orEmpty()
            val count = cells[1]?.removeSuffix(".0")?.toIntOrNull()
            statementCheck(cells.keys.all { it < 2 } && label in summaryLabels && label !in counts &&
                count != null && count in 0..StatementCsv.MAX_ROWS,
                "Unexpected rows after the eSewa totals. Choose one complete report.")
            counts[label] = checkNotNull(count)
            continue
        }
        if (details.equals("total", true) && status.isEmpty() && value("reference code").isEmpty()) {
            val dr = statementMoney(value("dr"))
            val cr = statementMoney(value("cr"))
            statementCheck((dr == debit && cr == credit) || (dr == debit + otherDebit && cr == credit + otherCredit),
                "The eSewa totals do not match. Download the complete report and try again.")
            totalSeen = true
            continue
        }
        statementCheck(postings.size + skipped < StatementCsv.MAX_ROWS, "Import up to 5,000 records at a time.")
        if (status in unsettled) {
            otherDebit += statementMoney(value("dr"), true) ?: 0
            otherCredit += statementMoney(value("cr"), true) ?: 0
            skipped++
            continue
        }
        statementCheck(status == "complete", "Check the status in eSewa row $line.")
        val at = sheetTime(value("date time"), sheet.date1904, now)
            ?: throw StatementProblem("Check the Nepal date and time in eSewa row $line.")
        val reference = value("reference code")
        statementCheck(referenceCode.matches(reference), "Check the reference code in eSewa row $line.")
        val posting = providerPosting(line, Source.WALLET, at, details, value("dr"), value("cr"),
            value("balance (npr)"), reference)
        // Separate fees and opposite legs may legitimately share a provider reference.
        statementCheck(identities.add(posting.row.keys.first()),
            "A payment reference repeats within this report. Check eSewa row $line.")
        postings.add(posting)
        if (posting.delta < 0) debit -= posting.delta else credit += posting.delta
    }
    statementCheck(totalSeen, "The eSewa totals are missing. Choose the complete Statement Report.")
    statementCheck(counts.getOrDefault("total", postings.size + skipped) == postings.size + skipped &&
        counts.getOrDefault("complete", postings.size) == postings.size,
        "The eSewa transaction count does not match. Choose the complete report.")
    postings.reconcileBalances()
    return StatementFile(format, postings.map { it.row }, skipped)
}
