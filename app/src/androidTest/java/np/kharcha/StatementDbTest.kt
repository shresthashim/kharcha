package np.kharcha

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class StatementDbTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, LedgerDb::class.java).build()
    private val ledger = Ledger { db }
    private val header = "date,time,source,type,amount_npr,merchant,reference"
    private val base = "2025-01-10,12:00,eSewa,QR,25.50,Sample Cafe"
    private fun parse(vararg rows: String) = StatementCsv.read(
        (listOf(header) + rows).joinToString("\n").byteInputStream(), System.currentTimeMillis()
    )

    @After fun close() = db.close()

    @Test fun previewIsReadOnlyAndRepeatImportsAreIdempotent() = runBlocking {
        val lines = parse("$base,A123", "$base,B234", "$base,A123")
        ledger.record(lines.first().detection, "synthetic", lines.first().detection.time)
        val previous = ledger.observe().first()
        val preview = ledger.preview(lines)
        assertEquals(2, preview.duplicates)
        assertEquals(previous, ledger.observe().first())
        assertEquals(1, ledger.importStatement(preview))
        assertEquals(0, ledger.importStatement(preview))
        val result = ledger.observe().first()
        assertEquals(5100L, result.rows.totals().spent)
        assertEquals(previous.lastSeen, result.lastSeen)
        assertEquals(1, result.rows.count { it.batchId != null })
        assertEquals(0, ledger.record(lines[1].detection, "late", lines[1].detection.time))
    }

    @Test fun cashExportRespectsCorrectionsAndDeletedRowsOnReimport() = runBlocking {
        val payment = Entry(source = Source.CASH, time = 1_700_000_000_123, value = 3456, manual = true,
            kind = Kind.PAYMENT, state = State.CONFIRMED, merchant = "Example Cafe", note = "Tea")
        ledger.addManual(payment)
        val before = ledger.observe().first().rows
        val stream = ByteArrayOutputStream()
        ledger.prepareExport(before)
        StatementCsv.write(before, stream)
        val lines = StatementCsv.read(stream.toByteArray().inputStream(), System.currentTimeMillis())
        ledger.edit(before.single(), before.single().copy(value = 1000))
        assertEquals(0, ledger.preview(lines).newCount)
        assertEquals(1000L, ledger.observe().first().rows.single().value)
        ledger.delete(ledger.observe().first().rows.single())
        assertEquals(0, ledger.importStatement(ledger.preview(lines)))
        assertTrue(ledger.observe().first().rows.isEmpty())
        val fresh = Room.inMemoryDatabaseBuilder(context, LedgerDb::class.java).build()
        try {
            val other = Ledger { fresh }
            assertEquals(1, other.importStatement(other.preview(lines)))
            val row = other.observe().first().rows.single()
            assertEquals(Source.CASH, row.source)
            assertEquals(Category.FOOD, row.category)
            assertEquals("Tea", row.note)
            assertEquals(3456L, row.value)
            assertTrue(other.observe().first().lastSeen.isEmpty())
        } finally {
            fresh.close()
        }
    }

    @Test fun changesDuringPreviewMustNotPartiallyWriteABatch() = runBlocking {
        val rows = parse("$base,A123", "$base,B234")
        val preview = ledger.preview(rows)
        ledger.record(rows.last().detection, "example", rows.last().detection.time)
        assertTrue(runCatching { ledger.importStatement(preview) }.exceptionOrNull() is StatementProblem)
        assertEquals("B234", ledger.observe().first().rows.single().reference)
        val conflict = parse("$base,A123", base.replace("25.50", "12.50") + ",A123")
        assertTrue(runCatching { ledger.preview(conflict) }.exceptionOrNull() is StatementProblem)
        assertEquals(1, ledger.observe().first().rows.size)
    }

    @Test fun mismatchedIdsCannotSilentlyHideAnotherPayment() = runBlocking {
        val lines = parse("$base,A123", "$base,B234")
        ledger.importStatement(ledger.preview(lines))
        val rows = ledger.observe().first().rows
        ledger.prepareExport(rows)
        val a = rows.single { it.reference == "A123" }
        val mismatched = lines.last().copy(identifier = a.exportId())
        assertTrue(runCatching { ledger.preview(listOf(mismatched)) }.exceptionOrNull() is StatementProblem)
        val local = lines.map { it.copy(identifier = "K" + "b".repeat(43)) }
        assertTrue(runCatching { ledger.preview(local) }.exceptionOrNull() is StatementProblem)
        assertEquals(rows, ledger.observe().first().rows)
    }

    @Test fun transfersAndReferenceFreeNearRepeatsPreserveAccounting() = runBlocking {
        val lines = parse(
            "2025-01-10,11:56,NIC ASIA,FUND,5000,Wallet,EX1234",
            "2025-01-10,11:57,eSewa,LOAD,5000,Deposit,EX1234",
            "2025-01-10,11:56,NIC ASIA,FEE,5,Fee,EX1234",
            "$base,", "$base,"
        )
        assertEquals(5, ledger.importStatement(ledger.preview(lines)))
        val data = ledger.observe().first()
        assertEquals(2, data.rows.count { it.kind == Kind.MOVE_IN || it.kind == Kind.MOVE_OUT })
        assertEquals(3050L, data.rows.totals().spent)
        assertEquals(1, data.rows.count { it.possibleDuplicate && it.state == State.REVIEW })
        assertTrue(data.lastSeen.isEmpty())
        assertEquals(0, ledger.preview(lines.reversed()).newCount)
    }
}
