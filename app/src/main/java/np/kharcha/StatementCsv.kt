package np.kharcha

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

class StatementProblem(val reason: String) : IllegalArgumentException(reason)

data class StatementRow(
    val number: Int,
    val detection: Detection,
    val category: Category?,
    val note: String,
    val identifier: String
) {
    val keys get() = detection.receipts(identifier)
}

internal fun Entry.exportId() = "K" + digest("portable", id, source, time, value, kind, reference)

// One exact local format. No guessing the provider, currency, day or direction.
object StatementCsv {
    const val MAX_BYTES = 2 * 1024 * 1024
    const val MAX_ROWS = 5_000
    private val mandatory = listOf("date", "time", "source", "type", "amount_npr")
    private val columns = mandatory + listOf("merchant", "reference", "category", "note", "status", "record_id")
    private val clock = DateTimeFormatter.ofPattern("HH:mm:ss.SSS", Locale.ENGLISH)
    private val identity = Regex("K[A-Za-z0-9_-]{43}")
    private val ref = Regex("[A-Za-z0-9][A-Za-z0-9_./-]{0,63}")
    private val formula = setOf('=', '+', '-', '@', '＝', '＋', '－', '＠')

    fun read(input: InputStream, now: Long): List<StatementRow> {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read == 0 || read + bytes.size() > MAX_BYTES) throw StatementProblem("Choose a CSV up to 2 MiB.")
            bytes.write(buffer, 0, read)
        }
        val text = try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray())).toString().removePrefix("\uFEFF")
        } catch (_: CharacterCodingException) {
            throw StatementProblem("Save the CSV as UTF-8.")
        }
        val records = split(text)
        val header = records.firstOrNull()?.map { it.trim().lowercase() }.orEmpty()
        if (!header.containsAll(mandatory) || !columns.containsAll(header) || header.size != header.distinct().size) {
            throw StatementProblem("Use the Kharcha CSV header with date, time, source, type and amount_npr.")
        }
        if (records.size < 2) throw StatementProblem("The file has no transactions.")
        val counts = mutableMapOf<String, Int>()
        return records.drop(1).mapIndexed { index, fields ->
            val number = index + 2
            fun reject(field: String): Nothing = throw StatementProblem("Check $field in record $number.")
            if (fields.size != header.size) reject("the number of fields")
            val item = header.zip(fields).toMap()
            fun field(name: String) = item[name].orEmpty().trim()
            val date = parseDay(field("date")) ?: reject("the date")
            val time = try {
                LocalTime.parse(field("time"))
            } catch (_: DateTimeParseException) {
                reject("the time")
            }
            if (time.nano % 1_000_000 != 0) reject("the time precision")
            val at = date.atTime(time).atZone(kathmandu).toInstant().toEpochMilli()
            if (at !in 1..now) reject("the Nepal date and time")
            val source = Source.entries.find { it.name.equals(field("source"), true) || it.label.equals(field("source"), true) }
                ?: reject("the source")
            val kind = Kind.entries.find { it.name.equals(field("type"), true) || it.label.equals(field("type"), true) }
                ?: reject("the transaction type")
            val amount = paisa(field("amount_npr")) ?: reject("the positive NPR amount")
            val reference = field("reference")
            if (reference.isNotBlank() && (!ref.matches(reference) || source == Source.CASH)) reject("the reference")
            val merchant = unprotect(item["merchant"].orEmpty())
            val note = unprotect(item["note"].orEmpty())
            if (merchant.length > 100 || note.length > 500) reject("the merchant or note length")
            val category = field("category").takeIf { it.isNotEmpty() }?.let { label ->
                Category.entries.find { it.name.equals(label, true) || it.label.equals(label, true) } ?: reject("the category")
            }
            val state = if (field("status").isBlank()) {
                if (kind.transfer) State.REVIEW else State.CONFIRMED
            } else State.entries.find { it.name.equals(field("status"), true) } ?: reject("the status")
            val supplied = field("record_id")
            if (supplied.isNotEmpty() && !identity.matches(supplied)) reject("the record ID")
            val fingerprint = digest(source, at, kind, amount, merchantKey(merchant), reference.uppercase())
            val ordinal = counts.getOrDefault(fingerprint, 0)
            counts[fingerprint] = ordinal + 1
            val identifier = supplied.ifEmpty { digest("csv", fingerprint, ordinal) }
            StatementRow(number, Detection(source, at, amount, kind, state, merchant, reference), category, note, identifier)
        }
    }

    private fun split(text: String): List<List<String>> {
        val result = mutableListOf<List<String>>()
        val fields = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var closed = false
        fun malformed(): Nothing = throw StatementProblem("Check CSV quoting and columns in record " + (result.size + 1) + ".")
        fun finishField() {
            if (fields.size >= columns.size) malformed()
            fields.add(field.toString())
            field.clear()
            closed = false
        }
        fun finishRecord() {
            finishField()
            if (result.size > MAX_ROWS) throw StatementProblem("Import up to 5,000 records at a time.")
            result.add(fields.toList())
            fields.clear()
        }
        var i = 0
        while (i < text.length) {
            val c = text[i++]
            if (c.isISOControl() && c !in "\n\r\t") malformed()
            when {
                quoted && c == '"' && text.getOrNull(i) == '"' -> {
                    field.append('"')
                    i++
                }
                quoted && c == '"' -> {
                    quoted = false
                    closed = true
                }
                quoted -> field.append(c)
                c == ',' -> finishField()
                c == '\n' || c == '\r' -> {
                    if (c == '\r' && text.getOrNull(i) == '\n') i++
                    finishRecord()
                }
                closed -> malformed()
                c == '"' && field.isEmpty() -> quoted = true
                c == '"' -> malformed()
                else -> field.append(c)
            }
            if (field.length > 1024) malformed()
        }
        if (quoted) malformed()
        if (fields.isNotEmpty() || field.isNotEmpty() || closed) finishRecord()
        return result
    }

    private fun risky(text: String) = text.startsWith("'") || text.trimStart().firstOrNull() in formula ||
        text.startsWith('\t') || text.startsWith('\r') || text.startsWith('\n')

    private fun unprotect(text: String) =
        if (text.startsWith("'") && risky(text.drop(1))) text.drop(1) else text

    private fun csv(text: String): String {
        val value = if (risky(text)) "'$text" else text
        return "\"" + value.replace("\"", "\"\"") + "\""
    }

    fun write(rows: List<Entry>, target: OutputStream) {
        val writer = target.bufferedWriter(Charsets.UTF_8)
        writer.write(columns.joinToString(",") + "\r\n")
        rows.forEach { row ->
            val moment = Instant.ofEpochMilli(row.time).atZone(kathmandu)
            val fields = listOf(
                moment.toLocalDate().toString(), moment.format(clock), row.source.label, row.kind.name,
                decimal(row.value), row.merchant, row.reference, row.category.name, row.note, row.state.name, row.exportId()
            )
            writer.write(fields.joinToString(",", transform = ::csv) + "\r\n")
        }
        writer.flush()
    }
}
