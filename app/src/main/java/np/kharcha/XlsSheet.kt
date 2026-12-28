package np.kharcha

import java.nio.ByteBuffer
import java.nio.ByteOrder

// MS-XLS BIFF8 records used by eSewa and spreadsheet applications saving the same table.
// Read only cell values. Never evaluate code, links, formulas or cached formula results.
internal object XlsSheet {
    private const val BOF = 0x0809
    private const val EOF = 0x000a
    private const val CONTINUE = 0x003c

    fun read(bytes: ByteArray): StatementSheet {
        val file = CompoundWorkbook(bytes).read().littleEndian()
        val sheet = StatementSheet()
        var offset = -1
        var strings = emptyList<String>()
        readRecords(file, 5) { type, data ->
            when (type) {
                0x002f -> error("Locked workbook")
                0x0022 -> sheet.date1904 = data.unsignedShort() == 1
                0x0085 -> {
                    require(offset == -1)
                    offset = data.int
                    require(data.unsignedShort() == 0) // One visible worksheet.
                }
                0x00fc -> {
                    require(strings.isEmpty())
                    val parts = mutableListOf(data)
                    while (file.remaining() >= 4 && file.getShort(file.position()).toInt() == CONTINUE) {
                        file.short
                        require(parts.size < 512)
                        parts.add(record(file))
                    }
                    strings = SharedStrings(parts).read()
                }
            }
        }
        require(offset in file.position() until file.limit())
        file.position(offset)
        var cells = 0
        readRecords(file, 0x10) { type, data ->
            when (type) {
                0x0006, 0x0205 -> error("Formula or error cell")
                0x00fd, 0x0204, 0x0203, 0x027e, 0x00bd -> {
                    val row = data.unsignedShort() + 1
                    var column = data.unsignedShort()
                    do {
                        require(++cells <= MAX_STRINGS)
                        data.short // XF style index
                        val value = when (type) {
                            0x00fd -> strings[data.int]
                            0x0204 -> SharedStrings(listOf(data)).string()
                            0x0203 -> excelNumber(data.double.toString())
                            else -> rk(data.int)
                        }
                        sheet.put(row, column++, value)
                    } while (type == 0x00bd && data.remaining() > 2)
                    if (type == 0x00bd) require(data.unsignedShort() == column - 1)
                    require(!data.hasRemaining())
                }
            }
        }
        return sheet
    }

    private fun record(file: ByteBuffer): ByteBuffer {
        val length = file.unsignedShort()
        require(length <= 8224 && length <= file.remaining())
        val data = file.slice().order(ByteOrder.LITTLE_ENDIAN)
        data.limit(length)
        file.position(file.position() + length)
        return data
    }

    private fun readRecords(file: ByteBuffer, section: Int, visit: (Int, ByteBuffer) -> Unit) {
        require(file.unsignedShort() == BOF)
        val header = record(file)
        require(header.unsignedShort() == 0x0600 && header.unsignedShort() == section)
        while (true) {
            val type = file.unsignedShort()
            val data = record(file)
            if (type == EOF) return
            require(type != BOF)
            visit(type, data)
        }
    }

    private fun rk(bits: Int): String {
        val number = if (bits and 2 != 0) (bits shr 2).toDouble()
            else Double.fromBits((bits.toLong() and 0xfffffffcL) shl 32)
        return excelNumber((if (bits and 1 != 0) number / 100 else number).toString())
    }

    // The string table can span CONTINUE records. A new encoding flag is present only
    // when a boundary falls inside character data, not between strings or formatting runs.
    private class SharedStrings(private val parts: List<ByteBuffer>) {
        private var index = 0
        private var part = parts.first()

        fun read(): List<String> {
            val total = part.int
            val unique = part.int
            require(unique in 0..MAX_STRINGS && unique <= total)
            return List(unique) { string() }
        }

        fun string(): String {
            if (!part.hasRemaining()) next()
            val count = part.unsignedShort()
            require(count <= MAX_CELL)
            val flags = part.unsignedByte()
            var wide = flags and 1 != 0
            val runs = if (flags and 8 != 0) part.unsignedShort() else 0
            val extra = if (flags and 4 != 0) part.int else 0
            require(extra in 0..StatementCsv.MAX_BYTES)
            val value = buildString(count) {
                repeat(count) {
                    if (!part.hasRemaining()) {
                        next()
                        wide = part.unsignedByte() and 1 != 0
                    }
                    append(if (wide) part.char else part.unsignedByte().toChar())
                }
            }
            var skip = runs * 4 + extra
            while (skip > 0) {
                if (!part.hasRemaining()) next()
                val n = minOf(skip, part.remaining())
                part.position(part.position() + n)
                skip -= n
            }
            return value
        }

        private fun next() {
            part = parts[++index]
            require(part.hasRemaining())
        }
    }
}
