package np.kharcha

private val columns = listOf("Transaction Date", "Description", "Withdraw", "Deposit", "Balance")
private val pageNumber = Regex("""Page \d+ (?:of|/) \d+""", RegexOption.IGNORE_CASE)
private const val bankLayout = "Choose the original NIC ASIA MoBank Electronic Account Statement PDF in NPR."
private const val incomplete = "Check the page order and balances. Choose a complete NIC ASIA MoBank PDF."

// The original report uses individual text objects for cells. S.N is drawn last even
// though it appears first on screen. Accept either drawing order, consistently.
internal fun mobankStatement(pages: List<List<String>>, now: Long): StatementFile {
    val first = pages.first()
    val header = first.indexOf(columns.first())
    statementCheck(header in 1..100 && "Electronic Account Statement" in first.take(header), bankLayout)
    val summary = first.take(header)
    val currency = summary.indexOf("Currency Code :")
    statementCheck(currency >= 0 && summary.getOrNull(currency + 1) == "NPR", bankLayout)
    fun summaryAmount(label: String): Long {
        val index = summary.indexOf(label)
        if (index < 0) throw StatementProblem(bankLayout)
        return summary.getOrNull(index + 1)?.let { statementMoney(it) } ?: throw StatementProblem(bankLayout)
    }
    val opening = summaryAmount("Opening Balance :")
    val closing = summaryAmount("Closing Balance :")
    val serialFirst = first.getOrNull(header - 1) == "S.N"
    val expected = if (serialFirst) listOf("S.N") + columns else columns + "S.N"
    val fields = mutableListOf<String>()
    for ((pageIndex, page) in pages.withIndex()) {
        val start = page.indexOf(expected.first())
        if (start >= 0) {
            statementCheck(start <= 100 && page.drop(start).take(6) == expected, bankLayout)
            // Repeated page headings are allowed. Never discard earlier payments as a heading.
            val heading = page.take(start)
            statementCheck(heading.none { statementTime(it, Long.MAX_VALUE) != null }, incomplete)
            val code = heading.indexOf("Currency Code :")
            if (code >= 0) statementCheck(heading.getOrNull(code + 1) == "NPR", bankLayout)
        } else statementCheck(pageIndex > 0, bankLayout)
        val body = if (start < 0) page else page.drop(start + 6)
        fields.addAll(if (body.lastOrNull()?.matches(pageNumber) == true) body.dropLast(1) else body)
    }
    fun checkBalance(index: Int, label: String, expectedValue: Long) {
        statementCheck(index >= 0 && index + 4 < fields.size && fields[index + 1] == label &&
            fields[index + 2] == "-" && fields[index + 3] == "-" &&
            statementMoney(fields[index + 4]) == expectedValue, incomplete)
    }
    checkBalance(0, "Opening Balance", opening)
    val end = fields.size - 5
    checkBalance(end, "Closing Balance", closing)
    val from = parseDay(fields.first()) ?: throw StatementProblem(incomplete)
    val to = parseDay(fields[end]) ?: throw StatementProblem(incomplete)
    statementCheck(from <= to, incomplete)

    val postings = mutableListOf<Posting>()
    val identities = mutableSetOf<String>()
    var i = 5
    while (i < end) {
        val number = postings.size + 1
        statementCheck(number <= StatementCsv.MAX_ROWS, "Import up to 5,000 records at a time.")
        statementCheck(i + 6 <= end, incomplete)
        if (serialFirst) statementCheck(fields[i++].toIntOrNull() == number, incomplete)
        val at = statementTime(fields[i++], now)
            ?: throw StatementProblem("Check the Nepal date and time in bank row $number.")
        statementCheck(dateOf(at) in from..to, incomplete)
        val description = fields[i++]
        val debit = fields[i++]
        val credit = fields[i++]
        val after = fields[i++]
        if (!serialFirst) statementCheck(fields[i++].toIntOrNull() == number, incomplete)
        val posting = providerPosting(number, Source.BANK, at, description, debit, credit, after)
        statementCheck(identities.add(posting.row.identifier),
            "Two bank rows are indistinguishable. Check the statement and enter them manually.")
        postings.add(posting)
    }
    postings.reconcileBalances(opening, closing)
    return StatementFile(StatementFormat.MOBANK_PDF, postings.map { it.row })
}
