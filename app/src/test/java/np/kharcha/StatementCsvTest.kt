package np.kharcha

import java.io.ByteArrayOutputStream
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class StatementCsvTest {
    private val header = "date,time,source,type,amount_npr"
    private val row = "2026-02-18,09:30,eSewa,PAYMENT,125.25"
    private val now = LocalDate.of(2026, 3, 1).atStartOfDay(kathmandu).toInstant().toEpochMilli()
    private fun read(text: String) = StatementCsv.read(text.byteInputStream(), now)
    private fun bad(text: String) = assertThrows(StatementProblem::class.java) { read(text) }

    @Test fun amountsAndCalendarAreUnambiguous() {
        val csv = "\uFEFF$header,merchant,category\r\n$row,\"Cafe, A\",FOOD\r\n" +
            "2026-02-19,14:03,NIC ASIA,INCOME,\"1,20,125.50\",,Uncategorized\r\n"
        val lines = read(csv)
        assertEquals(12525L, lines.first().detection.value)
        assertEquals("Cafe, A", lines.first().detection.merchant)
        assertEquals(Category.FOOD, lines.first().category)
        assertEquals(12012550L, lines.last().detection.value)
        assertEquals(Kind.INCOME, lines.last().detection.kind)
        assertEquals(LocalDate.of(2026, 2, 19), dateOf(lines.last().detection.time))
    }

    @Test fun rejectsMalformedOrAmbiguousFilesWithoutEchoingData() {
        for (badRow in listOf(
            row + ",extra", row.replace("125.25", "1.001"), row.replace("125.25", "-42"),
            row.replace("125.25", "0"), row.replace("09:30", "24:00"), row.replace("2026-02-18", "2026-02-29"),
            row.replace("2026", "2027"), row.replace("eSewa", "Unrelated"), row.replace("PAYMENT", "PENDING")
        )) bad("$header\n$badRow")
        bad("$header,type\n$row,PAYMENT")
        bad("$header,account\n$row,extra")
        bad("$header,note\n$row,\"unfinished")
        bad("$header,note\n$row,\"x\"other")
        bad("$header,merchant\n$row,broken\"")
        bad("$header,note\n$row,value\u0000")
        bad("$header\n")
        bad("")
        val error = bad("$header,merchant\n$row," + "sample".repeat(25))
        assertFalse(error.reason.contains("sample"))
    }

    @Test fun boundsWorkAndRequiresUtf8() {
        assertThrows(StatementProblem::class.java) {
            StatementCsv.read(byteArrayOf(0xc3.toByte(), 0x28).inputStream(), now)
        }
        assertThrows(StatementProblem::class.java) {
            StatementCsv.read(ByteArray(StatementCsv.MAX_BYTES + 1).inputStream(), now)
        }
        bad("$header\n" + "$row\n".repeat(StatementCsv.MAX_ROWS + 1))
    }

    @Test fun protectsSpreadsheetCellsAndRoundTripsFreeTextAndPaisa() {
        val names = listOf("=1+2", "   @sample", "+example", "-demo", "'literal", "\t=TEST", "खाजा")
        val entries = names.mapIndexed { index, name ->
            Entry(index + 10L, Source.CASH, now - 86400123L, 103, Kind.PAYMENT, State.EXCLUDED,
                merchant = name, category = Category.FOOD, note = "Line 1\n\"Tea, lunch\"", manual = true)
        }
        val out = ByteArrayOutputStream()
        StatementCsv.write(entries, out)
        val csv = out.toString("UTF-8")
        assertTrue(csv.contains("\"'=1+2\""))
        assertTrue(csv.contains("\"'   @sample\""))
        val parsed = read(csv)
        assertEquals(names, parsed.map { it.detection.merchant })
        assertEquals(entries.map { it.note }, parsed.map { it.note })
        assertTrue(parsed.all { it.detection.time == entries.first().time && it.detection.value == 103L })
        assertTrue(parsed.all { it.category == Category.FOOD && it.detection.state == State.EXCLUDED })
        assertEquals(entries.size, parsed.map { it.identifier }.distinct().size)
    }

    @Test fun importIdentitiesSurviveSortingButKeepDeliberateRepeats() {
        val other = row.replace("125.25", "999")
        val first = read("$header\n$row\n$row\n$other")
        val reverse = read("$header\n$other\n$row\n$row")
        assertEquals(3, first.map { it.keys }.distinct().size)
        assertEquals(first.map { it.keys }.toSet(), reverse.map { it.keys }.toSet())
        assertEquals(State.REVIEW, read("$header\n" + row.replace("PAYMENT", "LOAD")).single().detection.state)
    }
}
