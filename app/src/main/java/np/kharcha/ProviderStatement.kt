package np.kharcha

import java.time.LocalDateTime
import java.time.format.DateTimeParseException

internal fun statementCheck(valid: Boolean, reason: String) {
    if (!valid) throw StatementProblem(reason)
}

private val zero = Regex("""0(?:\.0{1,2})?""")
private val timestamp = Regex("""\d{4}-\d{2}-\d{2}[ T]\d{2}:\d{2}:\d{2}(?:\.\d{1,9})?""")

internal fun statementMoney(text: String, empty: Boolean = false): Long? = when {
    empty && text in listOf("", "-") -> 0
    zero.matches(text) -> 0
    else -> paisa(text)
}

internal fun statementTime(text: String, now: Long): Long? {
    if (!timestamp.matches(text)) return null
    return try {
        val moment = LocalDateTime.parse(text.replace(' ', 'T'))
        if (moment.nano % 1_000_000 != 0) return null
        moment.atZone(kathmandu).toInstant().toEpochMilli().takeIf { it in 1..now }
    } catch (_: DateTimeParseException) {
        null
    }
}

internal class Posting(val row: StatementRow, val balance: Long) {
    val delta: Long get() = row.detection.run { if (kind.incoming) value else -value }
}

// Both layouts can be newest first. Verify in statement order or its exact reverse.
// Sorting by the displayed time would reorder simultaneous payments.
internal fun List<Posting>.reconcileBalances(opening: Long? = null, closing: Long? = null) {
    fun consistent(rows: List<Posting>): Boolean {
        var before = opening ?: (rows.first().balance - rows.first().delta)
        for (item in rows) {
            if (before + item.delta != item.balance) return false
            before = item.balance
        }
        return closing == null || before == closing
    }
    statementCheck(isNotEmpty(), "The statement has no completed transactions.")
    statementCheck(consistent(this) || consistent(asReversed()),
        "The running balances do not match. Download the complete statement and try again.")
}

internal fun providerPosting(
    line: Int, source: Source, at: Long, description: String, debit: String, credit: String,
    balance: String, reference: String = ""
): Posting {
    fun reject(): Nothing = throw StatementProblem("Check the amounts in statement row $line.")
    val out = statementMoney(debit, empty = true) ?: reject()
    val incoming = statementMoney(credit, empty = true) ?: reject()
    if ((out == 0L) == (incoming == 0L)) reject()
    val after = statementMoney(balance) ?: reject()
    val kind = providerKind(source, description.lowercase(), incoming > 0)
    val merchant = counterparty(description)
    val state = if (kind.transfer) State.REVIEW else State.CONFIRMED
    val item = Detection(source, at, out + incoming, kind, state, merchant, reference)
    // No bank reference column. Never mistake a wallet/account suffix for a transaction ID.
    // The resulting identifier survives overlapping exports, different page breaks and row numbers.
    val identity = if (reference.isNotBlank()) {
        digest("esewa-statement", reference.uppercase())
    } else {
        digest("mobank-statement", at, out, incoming, after)
    }
    return Posting(StatementRow(line, item, null, "", identity, moBank = source == Source.BANK), after)
}

private val fee = Regex("""\b(?:fee|fees|charges?|commission|service tax)\b""")
private val qr = Regex("""\bqr\b""")
private val bankLoad = Regex("""\b(?:load|top[ -]?up|funding)\b""")
private val party = Regex(
    """(?:funds? transferred (?:to|by|from)|paid (?:for|to)|received from|qr payment\s*[-:]?)\s+([\p{L}][\p{L}\p{M} .&'’-]{1,69})""",
    RegexOption.IGNORE_CASE
)

// Keep a named counterparty only for familiar descriptions. Ignore free-form remarks,
// phone/account numbers and routing strings, even when the description is the only label.
private fun counterparty(text: String): String {
    val name = party.matchEntire(text)?.groupValues?.get(1)?.trim().orEmpty()
    return name.takeUnless { it.contains("account", true) || it.contains("password", true) }.orEmpty()
}

internal fun providerKind(source: Source, text: String, incoming: Boolean): Kind = when {
    incoming && ("refund" in text || "reversal" in text) -> Kind.REFUND
    !incoming && fee.containsMatchIn(text) -> Kind.FEE
    source == Source.WALLET && incoming &&
        (text.startsWith("money transferred from nic asia") || text.startsWith("wallet load") ||
            text.startsWith("loaded from bank") || text.startsWith("cash in from bank")) -> Kind.LOAD
    source == Source.WALLET && !incoming &&
        (text.startsWith("money transferred to nic asia") || text.startsWith("wallet to bank") ||
            text.startsWith("bank withdrawal")) -> Kind.REMIT
    source == Source.BANK && incoming && ("from esewa" in text || "esewa to bank" in text) -> Kind.SETTLE
    incoming -> Kind.INCOME
    source == Source.BANK && "esewa" in text && bankLoad.containsMatchIn(text) -> Kind.FUND
    source == Source.BANK && (text.startsWith("atm") || text.startsWith("cash withdraw")) -> Kind.CASH
    qr.containsMatchIn(text) -> Kind.QR
    source == Source.WALLET && text.startsWith("fund transferred to") -> Kind.WALLET_TRANSFER
    source == Source.BANK && "transfer" in text -> Kind.BANK_TRANSFER
    else -> Kind.PAYMENT
}
