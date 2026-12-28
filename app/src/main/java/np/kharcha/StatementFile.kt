package np.kharcha

import java.io.ByteArrayOutputStream
import java.io.InputStream

internal enum class StatementFormat { CSV, ESEWA_XLS, ESEWA_XLSX, MOBANK_PDF }

internal class StatementFile(
    val format: StatementFormat,
    val rows: List<StatementRow>,
    val skipped: Int = 0
) {
    companion object {
        // The picker can return a generic MIME type, a double extension, or a URI with no name.
        // Let the file signature choose the decoder. Only the statement schema can identify a layout.
        fun read(input: InputStream, now: Long): StatementFile {
            val bytes = input.readLimited(StatementCsv.MAX_BYTES, "Choose a statement up to 2 MiB.")
            val format = when {
                bytes.startsWith(0xd0, 0xcf, 0x11, 0xe0, 0xa1, 0xb1, 0x1a, 0xe1) -> StatementFormat.ESEWA_XLS
                bytes.startsWith(0x50, 0x4b, 0x03, 0x04) -> StatementFormat.ESEWA_XLSX
                bytes.startsWith(0x25, 0x50, 0x44, 0x46, 0x2d) -> StatementFormat.MOBANK_PDF
                else -> StatementFormat.CSV
            }
            try {
                return when (format) {
                    StatementFormat.ESEWA_XLS -> esewaStatement(XlsSheet.read(bytes), format, now)
                    StatementFormat.ESEWA_XLSX -> esewaStatement(XlsxSheet.read(bytes), format, now)
                    StatementFormat.MOBANK_PDF -> mobankStatement(PdfText.cells(bytes), now)
                    StatementFormat.CSV -> StatementFile(format, StatementCsv.parse(bytes, now))
                }
            } catch (e: StatementProblem) {
                throw e
            } catch (_: Exception) {
                // Parser exceptions can contain account details or cell contents. Never expose them.
                throw StatementProblem(when (format) {
                    StatementFormat.MOBANK_PDF -> "Choose the original, unlocked NIC ASIA MoBank statement PDF with selectable text."
                    StatementFormat.CSV -> "Choose a Kharcha CSV, an eSewa Excel statement or a NIC ASIA MoBank PDF."
                    else -> "Choose the original eSewa statement as an unlocked XLS or XLSX workbook with one sheet."
                })
            }
        }

        private fun ByteArray.startsWith(vararg signature: Int) =
            size >= signature.size && signature.indices.all { this[it] == signature[it].toByte() }
    }
}

internal fun InputStream.readLimited(limit: Int, error: String): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val n = read(buffer)
        if (n == -1) break
        if (n <= 0 || n > limit - output.size()) throw StatementProblem(error)
        output.write(buffer, 0, n)
    }
    return output.toByteArray()
}
