package np.kharcha

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal fun ByteArray.littleEndian() = ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN)
internal fun ByteBuffer.unsignedShort() = short.toInt() and 0xffff
internal fun ByteBuffer.unsignedByte() = get().toInt() and 0xff

// A bounded MS-CFB reader for the one Workbook stream of a BIFF8 export.
// With the 2 MiB input limit, all FAT sector indices fit in the header's 109 slots.
internal class CompoundWorkbook(private val bytes: ByteArray) {
    private val file = bytes.littleEndian()
    private val sectorSize = when (file.getShort(26).toInt()) {
        3 -> 512
        4 -> 4096
        else -> error("Unsupported workbook")
    }
    private val count = bytes.size / sectorSize - 1
    private val fat: ByteBuffer

    init {
        require(bytes.size % sectorSize == 0 && count > 0)
        require(file.getShort(28).toInt() == -2 && file.getShort(30).toInt() == sectorSize.countTrailingZeroBits())
        require(file.getShort(32).toInt() == 6 && file.getInt(56) == 4096 && file.getInt(72) == 0)
        val n = file.getInt(44)
        require(n in 1..109 && n * sectorSize / 4 >= count)
        val blocks = ByteArrayOutputStream()
        val used = mutableSetOf<Int>()
        repeat(n) { i ->
            val id = file.getInt(76 + 4 * i)
            require(id in 0 until count && used.add(id))
            blocks.write(bytes, (id + 1) * sectorSize, sectorSize)
        }
        fat = blocks.toByteArray().littleEndian()
    }

    private fun chain(
        start: Int, length: Int? = null, data: ByteArray = bytes, table: ByteBuffer = fat,
        size: Int = sectorSize, base: Int = sectorSize
    ): ByteArray {
        val sectors = (data.size - base) / size
        if (length != null) require(length in 1..sectors * size)
        val seen = BooleanArray(sectors)
        val result = ByteArrayOutputStream()
        var id = start
        while (id != -2) {
            require(id in seen.indices && !seen[id])
            seen[id] = true
            val n = if (length == null) size else minOf(size, length - result.size())
            require(n > 0)
            result.write(data, base + id * size, n)
            id = table.getInt(id * 4)
        }
        require(length == null || result.size() == length)
        return result.toByteArray()
    }

    fun read(): ByteArray {
        val directory = chain(file.getInt(48)).littleEndian()
        require(directory.get(66).toInt() == 5)
        var stream = -1
        for (offset in 128 until directory.limit() step 128) {
            val type = directory.get(offset + 66).toInt()
            if (type == 0) continue
            val length = directory.getShort(offset + 64).toInt()
            require(length in 2..64 && length % 2 == 0)
            val name = String(directory.array(), offset, length - 2, Charsets.UTF_16LE)
            require(name.uppercase() !in setOf("VBA", "_VBA_PROJECT_CUR", "ENCRYPTEDPACKAGE", "ENCRYPTIONINFO"))
            if (type == 2 && name.equals("Workbook", true)) {
                require(stream == -1)
                stream = offset
            }
        }
        require(stream >= 0)
        fun length(offset: Int): Int {
            val value = directory.getLong(offset + 120)
            require(value in 1..bytes.size.toLong())
            return value.toInt()
        }
        val start = directory.getInt(stream + 116)
        val length = length(stream)
        if (length >= 4096) return chain(start, length)
        val miniCount = file.getInt(64)
        require(miniCount in 1..count)
        val miniFat = chain(file.getInt(60), miniCount * sectorSize).littleEndian()
        val miniStream = chain(directory.getInt(116), length(0))
        return chain(start, length, miniStream, miniFat, 64, 0)
    }
}
