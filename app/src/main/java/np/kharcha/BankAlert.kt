package np.kharcha

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

/** The messaging app and sender are separate gates. Never pass arbitrary messages to Parser.parse. */
internal object BankAlert {
    private val spaces = Regex("""[\s\p{Z}]+""")
    private val format = Regex(
        """Your [0-9]{2,6}[#*X]{2,10}[0-9]{2,6} has been (Credited|Debited) (?:by|with|for) NPR """ +
            """([0-9,]+(?:\.[0-9]{1,2})?) on ([0-9]{2}/[0-9]{2}/[0-9]{4} [0-9]{2}:[0-9]{2}:[0-9]{2})""" +
            """, Remarks: (.{1,400}?) NIC ASIA BANK\.?""", RegexOption.IGNORE_CASE
    )
    private val otherActivity = Regex(
        """\b(?:npr|rs\.?)(?![a-z])|\b(?:credited|debited|received|paid|sent|withdrawn|charged|deducted|fees?|balance|""" +
            """refund\w*|nic asia bank)\b|रु|जम्मा|भुक्तानी""",
        RegexOption.IGNORE_CASE
    )
    private val date = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss", Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)

    fun sender(label: CharSequence?): Boolean {
        if (label == null || label.length !in 10..32) return false
        // Some Android versions wrap the whole display name in direction marks.
        return label.toString().trim { it.isWhitespace() || it in "\u200e\u200f\u2066\u2067\u2068\u2069" } == "NICA_ALERT"
    }

    private fun compact(text: String) = text.replace(spaces, " ").trim()

    // Expanded content must agree with any shorter preview, including its amount.
    fun consistent(short: String, full: String): Boolean {
        if (short.isBlank()) return true
        if (!Parser.safePreview(short)) return false
        val prefix = compact(short).removeSuffix("…").removeSuffix("...").trimEnd()
        return prefix.isNotEmpty() && compact(full).startsWith(prefix)
    }

    // Android Messages can put earlier alerts above the current one in EXTRA_BIG_TEXT.
    // Take only the complete current preview, never a transaction found by searching history.
    fun fromPreviews(short: String, big: String, latest: String?, postedAt: Long): Detection? {
        if (!Parser.safePreview(short) || big.length > 4096) return null
        val current = latest ?: short
        if (latest != null && !consistent(short, latest)) return null
        if (big.isBlank()) return parse(current, postedAt)
        if (current.isNotBlank() && big.length > current.length) {
            // Limit work to the tail. A long stack can contain older alerts outside the preview limit.
            val expanded = big.takeLast(current.length + 80).trimEnd().replace("\r\n", "\n")
            val suffix = "\n" + current.trim().replace("\r\n", "\n")
            if (expanded.endsWith(suffix) &&
                expanded.removeSuffix(suffix).trimEnd().removeSuffix(".").endsWith("NIC ASIA BANK", true)
            ) return parse(current, postedAt)
        }
        if (latest != null) return if (consistent(big, latest)) parse(latest, postedAt) else null
        return if (consistent(short, big)) parse(big, postedAt) else null
    }

    fun parse(text: String, postedAt: Long): Detection? {
        if (postedAt <= 0 || !Parser.safePreview(text)) return null
        val match = format.matchEntire(compact(text)) ?: return null
        val (direction, number, timestamp, remarks) = match.destructured
        if (otherActivity.containsMatchIn(remarks)) return null
        val amount = paisa(number) ?: return null
        val time = try {
            LocalDateTime.parse(timestamp, date).atZone(kathmandu).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
            return null
        }
        if (time <= 0 || time > postedAt) return null
        val incoming = direction.equals("credited", ignoreCase = true)
        val description = remarks.lowercase().replace('_', ' ').replace("e-sewa", "esewa")
        val kind = providerKind(Source.BANK, description, incoming)
        // No account digits, remarks, sender, reference or raw text leave this parser.
        return Detection(Source.BANK, time, amount, kind, if (kind.transfer) State.REVIEW else State.CONFIRMED)
    }
}
