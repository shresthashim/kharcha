package np.kharcha

import java.io.ByteArrayOutputStream
import java.util.zip.InflaterInputStream

// Deliberately narrow reader for the original MoBank export. Follow the classic cross-reference
// table and page tree, never scan arbitrary attachments, metadata or image streams for transactions.
// Unsupported encodings, edited/encrypted documents and missing pages fail before the preview.
internal object PdfText {
    private const val PAGE_LIMIT = 200
    private const val SIZE_LIMIT = 12 * 1024 * 1024
    private const val ERROR = "Choose a smaller NIC ASIA MoBank statement PDF."
    private val root = Regex("""/Root\s+(\d+)\s+0\s+R\b""")
    private val pages = Regex("""/Pages\s+(\d+)\s+0\s+R\b""")
    private val contents = Regex("""/Contents\s+(\d+)\s+0\s+R\b""")
    private val reference = Regex("""(\d+)\s+0\s+R\b""")
    private val type = Regex("""/Type\s*/(Page|Pages|Catalog)\b""")
    private val count = Regex("""/Count\s+(\d+)\b""")
    private val length = Regex("""/Length\s+(\d+)\b""")
    private val flate = Regex("""/Filter\s*(?:/FlateDecode\b|\[\s*/FlateDecode\s*])""")
    private val wrappedFlate = Regex("""/Filter\s*\[\s*/ASCII85Decode\s*/FlateDecode\s*]""")
    private val stream = Regex("""\bstream\r?\n""")
    private val forbidden = Regex("""/(?:Encrypt|Prev|XRefStm|JavaScript|OpenAction|ObjStm)\b""")

    fun cells(bytes: ByteArray): List<List<String>> {
        val pdf = String(bytes, Charsets.ISO_8859_1)
        val end = pdf.lastIndexOf("startxref")
        require(end > 0 && pdf.trimEnd().endsWith("%%EOF"))
        val offset = pdf.substring(end + 9, pdf.lastIndexOf("%%EOF")).trim().toInt()
        require(offset in 1 until end && pdf.startsWith("xref", offset))
        val trailer = pdf.indexOf("trailer", offset)
        require(trailer in offset until end && end - trailer < 8192)
        val info = pdf.substring(trailer, end)
        require(!forbidden.containsMatchIn(info))
        val objects = index(pdf, offset, trailer)
        fun objectData(id: Int) = objects.getValue(id)
        val catalog = objectData(root.number(info))
        require(type.find(catalog)?.groupValues?.get(1) == "Catalog" && !forbidden.containsMatchIn(catalog))

        val order = mutableListOf<Int>()
        val visited = mutableSetOf<Int>()
        fun visit(id: Int, level: Int) {
            require(level <= 8 && visited.add(id))
            val node = objectData(id)
            require(node.length <= 64 * 1024 && !forbidden.containsMatchIn(node))
            when (type.find(node)?.groupValues?.get(1)) {
                "Page" -> {
                    require(order.size < PAGE_LIMIT)
                    order.add(contents.number(node))
                }
                "Pages" -> {
                    val before = order.size
                    val kids = node.substringAfter("/Kids").substringAfter('[').substringBefore(']')
                    require(reference.replace(kids, "").isBlank())
                    for (child in reference.findAll(kids)) visit(child.groupValues[1].toInt(), level + 1)
                    require(count.number(node) == order.size - before)
                }
                else -> error("Invalid page tree")
            }
        }
        visit(pages.number(catalog), 0)
        require(order.isNotEmpty() && order.distinct().size == order.size)
        var left = SIZE_LIMIT
        var fields = 0
        return order.map { id ->
            val body = objectData(id)
            val marker = requireNotNull(stream.find(body))
            val dictionary = body.substring(0, marker.range.first)
            require("/DecodeParms" !in dictionary && "/Subtype" !in dictionary)
            val start = marker.range.last + 1
            val size = length.number(dictionary)
            require(size in 1..body.length - start && body.substring(start + size).trim() == "endstream")
            val data = body.substring(start, start + size).toByteArray(Charsets.ISO_8859_1)
            val decoded = if ("/Filter" in dictionary) {
                val compressed = when {
                    flate.containsMatchIn(dictionary) -> data
                    wrappedFlate.containsMatchIn(dictionary) -> ascii85(data)
                    else -> error("Unsupported compression")
                }
                InflaterInputStream(compressed.inputStream()).use { it.readLimited(minOf(left, 1024 * 1024), ERROR) }
            } else data
            left -= decoded.size
            require(left >= 0)
            textValues(String(decoded, Charsets.ISO_8859_1)) {
                statementCheck(++fields <= 12 * StatementCsv.MAX_ROWS + 4_000, ERROR)
            }
        }
    }

    // Some PDF writers wrap the compressed text stream in ASCII85. Its 'z' abbreviation
    // expands to four zero bytes, so bound this intermediate buffer independently.
    private fun ascii85(data: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        var group = 0L
        var digits = 0
        fun emit(size: Int) {
            require(group <= 0xffffffffL && output.size() + size <= StatementCsv.MAX_BYTES)
            repeat(size) { output.write((group shr (24 - it * 8)).toInt()) }
            group = 0
            digits = 0
        }
        for ((index, byte) in data.withIndex()) {
            val ch = byte.toInt().toChar()
            when {
                ch.isWhitespace() -> continue
                ch == 'z' && digits == 0 -> emit(4)
                ch == '~' -> {
                    require(digits != 1 && data.getOrNull(index + 1)?.toInt() == '>'.code)
                    require((index + 2 until data.size).all { data[it].toInt().toChar().isWhitespace() })
                    if (digits > 0) {
                        repeat(5 - digits) { group = group * 85 + 84 }
                        emit(digits - 1)
                    }
                    return output.toByteArray()
                }
                ch in '!'..'u' -> {
                    group = group * 85 + (ch - '!')
                    if (++digits == 5) emit(4)
                }
                else -> error("Invalid ASCII85 data")
            }
        }
        error("Missing ASCII85 terminator")
    }

    private fun Regex.number(data: String) = requireNotNull(find(data)).groupValues[1].toInt()

    private fun index(pdf: String, offset: Int, trailer: Int): Map<Int, String> {
        require(trailer - offset <= 64 * 1024)
        val lines = pdf.substring(offset, trailer).lineSequence().map { it.trim() }
            .filter { it.isNotEmpty() }.iterator()
        require(lines.next() == "xref")
        val range = lines.next().split(' ')
        require(range.size == 2 && range.first() == "0")
        val total = range.last().toInt()
        require(total in 3..2048)
        val offsets = sortedMapOf<Int, Int>()
        for (id in 0 until total) {
            val entry = lines.next()
            require(entry.length == 18)
            if (entry.last() == 'f') continue
            require(entry.endsWith(" 00000 n"))
            val start = entry.take(10).toInt()
            require(start in 1 until offset && offsets.put(start, id) == null)
        }
        require(!lines.hasNext())
        val result = mutableMapOf<Int, String>()
        var end = offset
        for ((start, id) in offsets.entries.reversed()) {
            val header = "$id 0 obj"
            require(pdf.startsWith(header, start) && start + header.length < end)
            val data = pdf.substring(start + header.length, end).trim()
            require(data.endsWith("endobj"))
            result[id] = data.dropLast(6).trim()
            end = start
        }
        return result
    }

    // The provider draws one literal text cell per Tj. Support balanced parentheses, escapes
    // and octal bytes. Refuse other text operators instead of skipping unknown transaction data.
    private fun textValues(data: String, countField: () -> Unit): List<String> {
        val fields = mutableListOf<String>()
        var i = 0
        var inText = false
        fun skipSpace() {
            while (i < data.length && data[i].isWhitespace()) i++
        }
        fun literal(): String = buildString {
            var level = 1
            while (level > 0) {
                when (val ch = data[i++]) {
                    '(' -> { level++; append(ch) }
                    ')' -> if (--level > 0) append(ch)
                    '\\' -> when (val escaped = data[i++]) {
                        in '0'..'7' -> {
                            var n = escaped - '0'
                            repeat(2) {
                                if (i < data.length && data[i] in '0'..'7') n = n * 8 + (data[i++] - '0')
                            }
                            append((n and 255).toChar())
                        }
                        'n', 'r', 't', 'b', 'f' -> append(' ')
                        '\n' -> Unit
                        '\r' -> if (data.getOrNull(i) == '\n') i++
                        else -> append(escaped)
                    }
                    else -> append(ch)
                }
                require(length <= MAX_CELL)
            }
        }
        while (i < data.length) {
            skipSpace()
            if (i == data.length) break
            when (data[i]) {
                '%' -> while (i < data.length && data[i] != '\n' && data[i] != '\r') i++
                '(' -> {
                    require(inText)
                    i++
                    val text = literal().trim()
                    skipSpace()
                    require(data.startsWith("Tj", i))
                    i += 2
                    countField()
                    if (text.isNotEmpty()) fields.add(text)
                }
                else -> {
                    val start = i++
                    while (i < data.length && !data[i].isWhitespace() && data[i] != '(') i++
                    when (data.substring(start, i)) {
                        "BT" -> { require(!inText); inText = true }
                        "ET" -> { require(inText); inText = false }
                        "Tj", "TJ", "'", "\"", "BI" -> error("Unsupported PDF text")
                    }
                }
            }
        }
        require(!inText && fields.isNotEmpty())
        return fields
    }
}
