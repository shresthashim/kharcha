package np.kharcha

import java.time.LocalDate
import np.kharcha.StatementFixtures as Example
import org.junit.Assert.*
import org.junit.Test

class ProviderStatementTest {
    private val now = LocalDate.of(2025, 1, 11).atStartOfDay(kathmandu).toInstant().toEpochMilli()
    private fun read(bytes: ByteArray) = StatementFile.read(bytes.inputStream(), now)
    private fun bad(bytes: ByteArray) {
        val failure = assertThrows(StatementProblem::class.java) { read(bytes) }
        assertFalse(failure.reason.contains("DEMO"))
        assertFalse(failure.reason.contains("Juniper"))
    }

    @Test fun detectsAllFormatsWithoutFileNames() {
        val xls = read(legacyWorkbook())
        val xlsx = read(Example.xlsx())
        val csv = read("date,time,source,type,amount_npr\n2025-01-10,11:56,Cash,PAYMENT,25".toByteArray())
        assertEquals(StatementFormat.CSV, csv.format)
        assertEquals(StatementFormat.ESEWA_XLS, xls.format)
        assertEquals(StatementFormat.ESEWA_XLSX, xlsx.format)
        assertEquals(xls.rows, xlsx.rows)
        assertEquals(1, xlsx.skipped)
        assertEquals(2, xls.rows.size)
        assertEquals(12025L, xls.rows[0].detection.value)
        assertEquals("Juniper Cafe", xls.rows[0].detection.merchant)
        assertEquals("DEMO02", xls.rows[0].detection.reference)
        assertEquals(Kind.LOAD, xls.rows[1].detection.kind)
        assertEquals(State.REVIEW, xls.rows[1].detection.state)
        assertTrue(xls.rows.all { it.note.isBlank() && it.detection.balance == null })
    }

    @Test fun sharedTextMiniStreamsNumericDatesAndAmountsMatchTheOriginalLayout() {
        val expected = read(legacyWorkbook(mini = true)).rows
        assertEquals(expected, read(Example.xlsx(shared = true)).rows)
        val serial = LocalDate.of(2025, 1, 10).toEpochDay() + 25569
        val rows = Example.wallet.map { line -> line.map { if (it == "2025-01-10 12:00:00.0") "$serial.5" else it } }
        assertEquals(expected, read(Example.xlsx(rows, numeric = setOf("B5", "D5", "E5", "G5"))).rows)
        val macRows = rows.map { line -> line.map { if (it == "$serial.5") "${serial - 1462}.5" else it } }
        val workbook = """<workbook><workbookPr date1904="1"/><sheets><sheet name="Data"/></sheets></workbook>"""
        assertEquals(expected, read(Example.xlsx(macRows, parts = mapOf("xl/workbook.xml" to workbook),
            numeric = setOf("B5"))).rows)
    }

    @Test fun walletChecksSummaryCountsAndDistinguishesFeesFromRepeatedPayments() {
        fun summary(count: String) = Example.xlsx(Example.wallet.dropLast(1) + listOf(listOf("Complete", count)))
        bad(summary("3"))
        bad(summary("unknown"))
        bad(Example.xlsx(Example.wallet + listOf(Example.wallet.last())))
        val first = Example.wallet[4]
        val next = first.toMutableList().apply {
            set(1, "2025-01-10 12:01:00.0")
            set(6, "259.50")
        }
        fun report() = Example.xlsx(Example.wallet.take(3) + listOf(next, first, Example.wallet[5],
            listOf("", "", "Total", "240.50", "500.00"), listOf("Total", "3")))
        bad(report())
        next[2] = "Service fee"
        val payments = read(report()).rows
        assertEquals(listOf(Kind.FEE, Kind.PAYMENT, Kind.LOAD), payments.map { it.detection.kind })
        assertEquals(3, payments.map { it.keys.first() }.distinct().size)
    }

    @Test fun walletRejectsUnrecognizedStatusIncorrectAmountsAndIncompleteReports() {
        fun altered(before: String, after: String) = Example.xlsx(Example.wallet.map { it.map { s ->
            if (s == before) after else s
        } })
        bad(altered("Balance (NPR)", "Balance (USD)"))
        bad(altered("COMPLETE", "PROCESSING"))
        bad(altered("120.25", "120.255"))
        bad(altered("379.75", "379.76"))
        bad(altered("2025-01-10 12:00:00.0", "2025-02-10 12:00:00.0"))
        bad(altered("DEMO01", ""))
        bad(Example.xlsx(Example.wallet.take(6)))
        bad(Example.xlsx(Example.wallet.filterIndexed { i, _ -> i != 4 }))
        bad(Example.xlsx(Example.wallet + listOf(Example.wallet[4])))
    }

    @Test fun interruptedOversizedAndExecutableWorkbookContentStopsBeforePreview() {
        bad(legacyWorkbook(cycle = true))
        bad(legacyWorkbook(formula = true))
        bad(legacyWorkbook().copyOf(1440))
        bad(Example.xlsx().let { it.copyOf(it.size - 10) })
        bad(Example.xlsx(parts = mapOf("xl/worksheets/sheet2.xml" to "<worksheet/>")))
        bad(Example.xlsx(parts = mapOf("xl/vbaProject.bin" to "DEMO")))
        bad(Example.xlsx(parts = mapOf("xl/workbook.xml" to "<!DOCTYPE workbook><workbook/>")))
        bad(Example.xlsx(parts = mapOf("xl/worksheets/sheet1.xml" to "<worksheet><f>DEMO</f></worksheet>")))
        bad(Example.xlsx(parts = mapOf("xl/extra.xml" to " ".repeat(13 * 1024 * 1024))))
        bad(ByteArray(StatementCsv.MAX_BYTES + 1))
    }

    @Test fun pdfUsesTransactionColumnsSkipsBalanceRowsAndStripsSensitiveDescriptions() {
        val file = read(Example.pdf())
        assertEquals(StatementFormat.MOBANK_PDF, file.format)
        assertEquals(3, file.rows.size)
        val entries = file.rows.map { it.detection }
        assertEquals(listOf(Kind.QR, Kind.FUND, Kind.INCOME), entries.map { it.kind })
        assertEquals(listOf(7500L, 50000L, 20000L), entries.map { it.value })
        assertTrue(entries.all { it.source == Source.BANK && it.reference.isEmpty() && it.balance == null })
        assertTrue(entries.all { it.merchant.isEmpty() })
        assertEquals(State.REVIEW, entries[1].state)
        assertEquals(3, file.rows.map { it.identifier }.distinct().size)
        assertEquals(file.rows, read(Example.pdf(compressed = false)).rows)
    }

    @Test fun pdfSupportsRepeatedHeadersAndChecksEveryPage() {
        val a = Example.report + Example.header + Example.start + Example.bank.first() + "Page 1 of 2"
        val b = Example.header + Example.bank.drop(1).flatten() + Example.end
        assertEquals(read(Example.pdf()).rows, read(Example.pdf(listOf(a, b))).rows)
        bad(Example.pdf(listOf(a)))
        bad(Example.pdf(listOf(b, a)))
        bad(Example.pdf(listOf(a, b, b)))
    }

    @Test fun pdfAcceptsSerialNumbersDrawnFirstWithoutChangingIdentity() {
        fun serialFirst(list: List<String>) = list.takeLast(1) + list.dropLast(1)
        val page = Example.report + serialFirst(Example.header) + Example.start +
            Example.bank.flatMap(::serialFirst) + Example.end
        assertEquals(read(Example.pdf()).rows, read(Example.pdf(listOf(page))).rows)
        bad(Example.pdf(listOf(Example.report + Example.header + Example.start +
            Example.bank.flatMap(::serialFirst) + Example.end)))
    }

    @Test fun pdfAcceptsWrappedCompressionAndRejectsIncompleteStreams() {
        fun encode(bytes: ByteArray): String = bytes.asList().chunked(4).joinToString("", postfix = "~>") { part ->
            var value = part.fold(0L) { acc, byte -> acc * 256 + (byte.toInt() and 255) } shl (8 * (4 - part.size))
            val digits = CharArray(5)
            for (i in digits.indices.reversed()) {
                digits[i] = '!' + (value % 85).toInt()
                value /= 85
            }
            digits.concatToString(0, part.size + 1)
        }
        assertEquals(read(Example.pdf()).rows, read(Example.pdf(wrap = ::encode)).rows)
        bad(Example.pdf(wrap = { encode(it).dropLast(1) }))
        bad(Example.pdf(wrap = { "uuuuu~>" }))
        bad(Example.pdf(wrap = { "!~>" }))
    }

    @Test fun pdfRequiresNprBothBalanceChecksAndContinuousRows() {
        fun altered(before: String, after: String) = Example.pdf(listOf(Example.page.map {
            if (it == before) after else it
        }))
        bad(altered("NPR", "USD"))
        bad(altered("Withdraw", "Debit"))
        bad(altered("1,200.00", "1,200.01"))
        bad(altered("625.00", "624.50"))
        bad(altered("2", "5"))
        bad(altered("75.00", "-"))
        bad(altered("2025-01-10 13:00:00", "2025-01-10 25:00:00"))
        bad(altered("2025-01-10 09:15:00", "2025-01-09 09:15:00"))
        bad(Example.pdf(listOf(Example.page.dropLast(5))))
        bad(Example.pdf(listOf(Example.report)))
        bad(Example.pdf(trailer = "/Encrypt 7 0 R"))
        bad(Example.pdf().copyOf(200))
        bad("%PDF-1.5\nnot a statement\n%%EOF".toByteArray())
    }

    @Test fun noProviderHeaderIsAFreeFormLedgerNote() {
        for (text in listOf("Paid for 0000000000", "Fund Transferred to Demo/0000", "QR PAYMENT- Demo:00000000")) {
            val entry = providerPosting(1, Source.WALLET, now, text, "42", "0", "500", "DEMO").row
            assertEquals("", entry.detection.merchant)
            assertEquals("", entry.note)
        }
    }
}
