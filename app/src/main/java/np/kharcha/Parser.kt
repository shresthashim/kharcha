package np.kharcha

internal inline fun readApproved(packageName: String, time: Long, content: () -> String?): Detection? {
    val source = Source.approved(packageName) ?: return null
    return Parser.parse(source, time, content() ?: return null)
}

internal interface ProviderParser {
    fun classify(text: String, incoming: Boolean): Kind
}

private object WalletParser : ProviderParser {
    override fun classify(text: String, incoming: Boolean) = when {
        incoming && Regex("""\b(load(?:ed)?|top[ -]?up|nic asia)\b|लोड""").containsMatchIn(text) -> Kind.LOAD
        !incoming && "nic asia" in text && ("own" in text || "self" in text) -> Kind.REMIT
        !incoming && "qr" in text -> Kind.QR
        !incoming && ("transfer" in text || "sent" in text) -> Kind.WALLET_TRANSFER
        incoming -> Kind.INCOME
        else -> Kind.PAYMENT
    }
}

private object BankParser : ProviderParser {
    override fun classify(text: String, incoming: Boolean) = when {
        incoming && "esewa" in text && ("own" in text || "self" in text) -> Kind.SETTLE
        incoming -> Kind.INCOME
        "esewa" in text && Regex("""load|top[ -]?up|wallet|लोड""").containsMatchIn(text) -> Kind.FUND
        "atm" in text || "withdraw" in text -> Kind.CASH
        "qr" in text -> Kind.QR
        "transfer" in text || "sent" in text -> Kind.BANK_TRANSFER
        else -> Kind.PAYMENT
    }
}

object Parser {
    private val reject = Regex(
        """o[. -]*t[. -]*p|\bcode\b|one[\s-]*time|pass(?:word|code)|secret|\bpin\b|verification|security code|login|cvv|""" +
            """incomplete|fail|declin|unsuccess|pend|process(?:ing)?\b|request|revers|cancel|reject|""" +
            """not\s|couldn|wasn|will be|due\b|scheduled|offer|cashback|reward|win\b|""" +
            """discount|promo|save\b|earn\b|up to|please|click|https?://|[?]|""" +
            """ओटिपी|ओटीपी|पासवर्ड|असफल|अनुरोध|बाँकी छ|प्रक्रियामा|प्रमाणीकरण|छुट|गर्नुहोस्"""
    )
    private val currency = Regex("""(?:\bnpr|\brs\.?|रु\.?)\s*:?\s*([0-9][0-9,]*(?:\.[0-9]+)?)(?![0-9.,]*[0-9]|\p{L})""", RegexOption.IGNORE_CASE)
    private val balanceLabel = Regex("""(?:bal(?:ance)?\.?|available funds|मौज्दात|ब्यालेन्स)\s*(?:is|of)?\s*[:=-]?\s*$""")
    private val mentionsBalance = Regex("""\bbal(?:ance)?\b|available funds|मौज्दात|ब्यालेन्स""")
    private val chargeLabel = Regex("""(?:fee|charge|शुल्क)\s*(?:of)?\s*[:=-]?\s*$""")
    private val credit = Regex("""\b(credited|received|loaded|deposited|refunded)\b|जम्मा भयो|प्राप्त भयो|लोड भयो""")
    private val debit = Regex("""\b(debited|paid|sent|withdrawn|charged|deducted|spent|transferred)\b|भुक्तानी भयो|काटियो|पठाइयो""")
    private val reference = Regex("""\b(?:ref(?:erence)?|txn|transaction)(?:\s*(?:id|no\.?))?\s*[:#-]\s*([a-z0-9-]{4,48})\b""", RegexOption.IGNORE_CASE)
    private val party = Regex("""\b(?:to|from|at)\s+([\p{L}][\p{L} &'’-]{1,47}?)(?=\s+(?:ref|txn|on|via|for|bal|avl|available|fee|charge|npr|rs\b)|[.,;]|$)""", RegexOption.IGNORE_CASE)

    fun safePreview(text: String) = !reject.containsMatchIn(text.lowercase())

    fun parse(source: Source, time: Long, input: String): Detection? {
        if (source !in Source.providers || input.length !in 4..1000 || time <= 0) return null
        val original = input.map { if (it in '०'..'९') '0' + (it - '०') else it }
            .joinToString("").replace(Regex("""[\s\p{Z}]+"""), " ").trim()
        val text = original.lowercase()
        if (reject.containsMatchIn(text)) return null
        var value: Long? = null
        var balance: Long? = null
        var fee: Long? = null
        for (match in currency.findAll(text)) {
            val before = text.take(match.range.first)
            val number = match.groupValues[1].removeSuffix(",")
            val parsed = paisa(number)
            when {
                balanceLabel.containsMatchIn(before) && balance == null -> {
                    balance = parsed ?: if (number in listOf("0", "0.00")) 0L else return null
                }
                balanceLabel.containsMatchIn(before) -> return null
                chargeLabel.containsMatchIn(before) && fee != null -> return null
                chargeLabel.containsMatchIn(before) -> fee = parsed ?: return null
                value == null -> value = parsed ?: return null
                else -> return null
            }
        }
        if (mentionsBalance.containsMatchIn(text) && balance == null) return null
        val incoming = credit.containsMatchIn(text)
        val outgoing = debit.containsMatchIn(text)
        val complete = Regex("""\b(successful(?:ly)?|completed)\b|सफल""").containsMatchIn(text)
        val refund = "refund" in text
        val load = source == Source.WALLET && ("load" in text || "top up" in text)
        if (!incoming && !outgoing && !(complete && Regex("payment|transfer|refund|load|top up|भुक्तानी").containsMatchIn(text))) return null
        val provider = if (source == Source.BANK) BankParser else WalletParser
        val kind = when {
            value == null && fee != null && outgoing -> Kind.FEE
            refund && !outgoing -> Kind.REFUND
            "charged" in text && !incoming && fee == null -> Kind.FEE
            else -> provider.classify(text, incoming || (load && !outgoing))
        }
        val uncertain = incoming == outgoing || kind in setOf(Kind.LOAD, Kind.FUND, Kind.REMIT, Kind.SETTLE) ||
            (refund && outgoing)
        return Detection(
            source, time, value ?: fee?.takeIf { kind == Kind.FEE } ?: return null, kind,
            if (uncertain) State.REVIEW else State.CONFIRMED,
            party.find(original)?.groupValues?.get(1)?.trim().orEmpty(),
            reference.find(original)?.groupValues?.get(1).orEmpty(),
            balance, fee.takeIf { value != null }
        )
    }
}
