package np.kharcha

import java.nio.ByteBuffer
import java.nio.ByteOrder

// Tiny, synthetic BIFF8/CFB writer. Exercise both storage sizes and an SST string split
// across a CONTINUE boundary with a switch from compressed to UTF-16 characters.
internal fun legacyWorkbook(mini: Boolean = false, cycle: Boolean = false, formula: Boolean = false): ByteArray {
    val rows = StatementFixtures.wallet
    val values = rows.flatten().distinct()
    val data = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN)
    fun record(id: Int, write: ByteBuffer.() -> Unit = {}) {
        data.putShort(id.toShort())
        val pos = data.position()
        data.putShort(0)
        data.write()
        data.putShort(pos, (data.position() - pos - 2).toShort())
    }
    fun section(type: Int) = record(0x0809) { putShort(0x0600); putShort(type.toShort()) }
    section(5)
    var sheetPosition = 0
    record(0x0085) {
        sheetPosition = position()
        putInt(0); putShort(0); put(1); put(0); put(65)
    }
    record(0x00fc) {
        putInt(rows.sumOf { it.size }); putInt(values.size)
        putShort(values[0].length.toShort()); put(0)
        put(values[0].take(3).toByteArray())
    }
    record(0x003c) {
        put(1)
        put(values[0].drop(3).toByteArray(Charsets.UTF_16LE))
        for (value in values.drop(1)) {
            putShort(value.length.toShort()); put(0); put(value.toByteArray())
        }
    }
    record(0x000a)
    data.putInt(sheetPosition, data.position())
    section(0x10)
    rows.forEachIndexed { r, cells ->
        cells.forEachIndexed { c, value ->
            record(if (formula && r == 4 && c == 3) 6 else 0x00fd) {
                putShort(r.toShort()); putShort(c.toShort()); putShort(0); putInt(values.indexOf(value))
            }
        }
    }
    record(0x000a)
    val size = if (mini) data.position() else data.capacity()
    val sectors = (size + 511) / 512
    val file = ByteBuffer.allocate((3 + sectors + if (mini) 1 else 0) * 512).order(ByteOrder.LITTLE_ENDIAN)
    file.putLong(0, 0xe11ab1a1e011cfd0UL.toLong())
    file.putShort(24, 62); file.putShort(26, 3); file.putShort(28, -2)
    file.putShort(30, 9); file.putShort(32, 6); file.putInt(44, 1); file.putInt(48, 1)
    file.putInt(56, 4096); file.putInt(60, if (mini) sectors + 2 else -2)
    file.putInt(64, if (mini) 1 else 0); file.putInt(68, -2); file.putInt(76, 0)
    for (i in 80 until 1024 step 4) file.putInt(i, -1)
    file.putInt(512, -3); file.putInt(516, -2)
    for (i in 0 until sectors) {
        file.putInt(520 + i * 4, if (cycle) 2 else if (i == sectors - 1) -2 else i + 3)
    }
    fun directory(pos: Int, name: String, type: Int, first: Int, bytes: Int) {
        file.position(pos)
        file.put(name.toByteArray(Charsets.UTF_16LE))
        file.putShort(pos + 64, (name.length * 2 + 2).toShort()); file.put(pos + 66, type.toByte())
        file.putInt(pos + 116, first); file.putLong(pos + 120, bytes.toLong())
    }
    directory(1024, "Root Entry", 5, if (mini) 2 else -2, if (mini) sectors * 512 else 0)
    directory(1152, "Workbook", 2, if (mini) 0 else 2, size)
    file.position(1536)
    file.put(data.array(), 0, size)
    if (mini) {
        file.putInt(520 + sectors * 4, -2)
        file.position(1536 + sectors * 512)
        val count = (size + 63) / 64
        for (i in 0 until count) file.putInt(if (i == count - 1) -2 else i + 1)
    }
    return file.array()
}
