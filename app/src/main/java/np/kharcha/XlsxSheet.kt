package np.kharcha

import java.io.StringReader
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler

// Only plain values from a single OOXML worksheet. No formulas, macros, external links,
// embedded files, or paths on disk. Count every decoded ZIP entry, including ignored parts.
internal object XlsxSheet {
    private const val WORKBOOK = "xl/workbook.xml"
    private const val STRINGS = "xl/sharedStrings.xml"
    private const val WORKSHEET = "xl/worksheets/sheet1.xml"
    private const val EXPANDED = 12 * 1024 * 1024

    fun read(bytes: ByteArray): StatementSheet {
        val parts = mutableMapOf<String, ByteArray>()
        val names = mutableSetOf<String>()
        var left = EXPANDED
        // A ZIP stream can return complete local entries even if its directory was truncated.
        require(bytes.size >= 22 && bytes.copyOfRange(bytes.size - 22, bytes.size - 18)
            .contentEquals(byteArrayOf(0x50, 0x4b, 0x05, 0x06)))
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                require(name.length <= 256 && names.add(name) && names.size <= 128)
                require(!name.startsWith("/") && ".." !in name && '\\' !in name)
                require(!name.endsWith(".bin", true) && !name.startsWith("xl/externalLinks/"))
                require(!name.startsWith("xl/worksheets/") || !name.endsWith(".xml") || name == WORKSHEET)
                val data = zip.readLimited(left, "Choose a smaller eSewa workbook.")
                left -= data.size
                if (name == WORKBOOK || name == STRINGS || name == WORKSHEET) parts[name] = data
                zip.closeEntry()
            }
        }
        val sheet = StatementSheet()
        var sheets = 0
        parse(parts.getValue(WORKBOOK), object : Xml() {
            override fun open(tag: String, attrs: Attributes) {
                if (tag == "sheet") sheets++
                if (tag == "workbookPr") sheet.date1904 = attrs.getValue("date1904") in setOf("1", "true")
            }
        })
        require(sheets == 1)
        val strings = Strings()
        parts[STRINGS]?.let { parse(it, strings) }
        parse(parts.getValue(WORKSHEET), Cells(sheet, strings.items))
        return sheet
    }

    private fun parse(data: ByteArray, handler: Xml) {
        val text = data.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
        // Parse a character stream of known encoding. Reject declarations before the parser
        // can fetch a DTD, even on older Android versions without XML security flags.
        require("<!" !in text && '\u0000' !in text)
        SAXParserFactory.newInstance().apply { isNamespaceAware = true }.newSAXParser()
            .parse(InputSource(StringReader(text)), handler)
    }

    private abstract class Xml : DefaultHandler() {
        private var depth = 0
        private var events = 0
        private val value = StringBuilder()
        private var reading = false

        final override fun startElement(uri: String, local: String, name: String, attrs: Attributes) {
            require(++depth <= 40 && ++events <= 250_000 && attrs.length <= 64)
            require(!reading && local != "f")
            reading = local == "t" || local == "v"
            open(local, attrs)
        }

        final override fun endElement(uri: String, local: String, name: String) {
            reading = false
            close(local)
            depth--
        }

        final override fun characters(data: CharArray, start: Int, length: Int) {
            if (reading) {
                require(value.length + length <= MAX_CELL)
                value.append(data, start, length)
            }
        }

        fun take(): String = value.toString().also { value.clear() }
        abstract fun open(tag: String, attrs: Attributes)
        open fun close(tag: String) = Unit
    }

    private class Strings : Xml() {
        val items = mutableListOf<String>()
        override fun open(tag: String, attrs: Attributes) {
            if (tag == "si") take()
        }
        override fun close(tag: String) {
            if (tag == "si") {
                require(items.size < MAX_STRINGS)
                items.add(take())
            }
        }
    }

    private class Cells(val sheet: StatementSheet, val strings: List<String>) : Xml() {
        private val address = Regex("""([A-Z]{1,3})([1-9][0-9]{0,5})""")
        private var column = -1
        private var row = 0
        private var type = ""
        private var values = 0
        private var cells = 0

        override fun open(tag: String, attrs: Attributes) {
            if (tag == "v") require(++values == 1)
            if (tag != "c") return
            require(++cells <= MAX_STRINGS)
            val ref = requireNotNull(address.matchEntire(attrs.getValue("r").orEmpty()))
            column = ref.groupValues[1].singleOrNull()?.minus('A') ?: -1
            row = ref.groupValues[2].toInt()
            type = attrs.getValue("t") ?: "n"
            values = 0
            take()
        }

        override fun close(tag: String) {
            if (tag != "c") return
            val text = take()
            if (text.isEmpty()) return
            val value = when (type) {
                "s" -> strings[text.toInt()]
                "inlineStr", "str", "d" -> text
                "n" -> excelNumber(text)
                else -> error("Unsupported cell")
            }
            sheet.put(row, column, value)
        }
    }
}

internal fun excelNumber(text: String): String {
    require(text.length in 1..40)
    val number = text.toBigDecimal()
    require(number.scale() in -16..20 && number.precision() <= 20)
    return number.stripTrailingZeros().toPlainString()
}
