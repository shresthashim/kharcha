package np.kharcha

import java.text.Normalizer

internal fun providerPreview(source: Source, postedAt: Long, title: String, short: String, big: String): Detection? {
    if (!Parser.safePreview(title) || !Parser.safePreview(short) || !Parser.safePreview(big)) return null
    val body = big.ifBlank { short }.trim()
    val heading = title.trim()
    // eSewa can repeat the same transaction in the title, collapsed and expanded previews.
    val text = when {
        body.startsWith(heading, ignoreCase = true) -> body
        body.isEmpty() -> heading
        else -> "$heading $body"
    }
    val parsed = Parser.parse(source, postedAt, text) ?: return null
    if (big.isNotBlank() && short.isNotBlank() && big != short) {
        val collapsed = Parser.parse(source, postedAt, short)
        if (collapsed == null && source == Source.WALLET && !Parser.consistentWalletFragment(short, big)) return null
        if (collapsed != null && (collapsed.value != parsed.value || collapsed.kind.incoming != parsed.kind.incoming ||
                (collapsed.reference.isNotEmpty() && parsed.reference.isNotEmpty() &&
                    !collapsed.reference.equals(parsed.reference, true)))
        ) return null
    }
    if (source == Source.BANK) {
        // Identically formatted direct and messaging alerts share the bank time even if delivered late.
        BankAlert.parse(body, postedAt)?.let {
            if (it.value == parsed.value && it.kind.incoming == parsed.kind.incoming) return it
        }
    }
    return parsed
}

internal interface ProviderParser {
    fun classify(text: String, incoming: Boolean): Kind
}

private object WalletParser : ProviderParser {
    // A dot can be part of the currency label. Leave ambiguous fractions such as "NPR.5" alone.
    private val dottedNpr = Regex("""\bNPR\.(?=\s|[0-9,]+\.[0-9])""", RegexOption.IGNORE_CASE)
    fun normalizeCurrency(text: String) = dottedNpr.replace(text, "NPR")

    val transaction = Regex("""\byour transaction of $""")
    private val completion = Regex(
        """^ for ([^.!?;]{1,96}?) has been (?:successfully )?completed(?=[.!]| thank you\b|$)""", RegexOption.IGNORE_CASE
    )
    private val name = Regex("""[\p{L}][\p{L}\p{M} &'’-]{1,47}""")

    // A completed payment can have an unrecognizable label. Never keep account numbers or remarks.
    fun purchaseLabel(afterAmount: String): String? {
        val label = completion.find(afterAmount)?.groupValues?.get(1) ?: return null
        return label.takeIf(name::matches).orEmpty()
    }

    override fun classify(text: String, incoming: Boolean) = when {
        incoming && Regex("""\b(load(?:ed)?|top[ -]?up|nic asia|from (?:your )?bank)\b|लोड""").containsMatchIn(text) -> Kind.LOAD
        !incoming && "nic asia" in text && ("own" in text || "self" in text) -> Kind.REMIT
        !incoming && "qr" in text -> Kind.QR
        !incoming && ("transfer" in text || "sent" in text || "send money" in text) -> Kind.WALLET_TRANSFER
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
    private val format = Regex("""\p{Cf}""")
    private val spacing = Regex("""[\s\p{Z}]+""")
    private val reject = Regex(
        """(?:^|[^\p{L}])(?:[mt]?o[.\s_-]*t[.\s_-]*p|[mt]?[\s.-]*pin(?!\p{L}))|o[.\s_-]*t[.\s_-]*p(?!\p{L})|\bcode\b|one[\s-]*(?:time|use)|""" +
            """pass[\s-]*(?:word|code)|secret|verif(?:y|ication)|authenticate|login|log in|sign in|cvv|""" +
            """incomplete|fail|declin|unsuccess|\bpend(?:ing)?\b|process(?:ing)?\b|request|revers|cancel|reject|""" +
            """\b(?:not|never|will|soon|might|could|would|should|if|due|expired|initiated|awaiting)\b|""" +
            """may (?:get|be|receive)|couldn|wasn|hasn|haven['’]t|isn['’]t|didn['’]t|scheduled|on hold|unauthori[sz]ed|""" +
            """\b(?:reminder|upcoming|tomorrow|yesterday|last (?:week|month))\b|""" +
            """offer|cashback|reward|\b(?:win|won|bonus|voucher|prize|advertisement|discount|promo(?:tion(?:al)?)?|save|earn)\b|""" +
            """up to|please|click|https?://|www\.|[?]|""" +
            """ओटिपी|ओटीपी|ओ[. ]?ट[िी][. ]?पी|पासवर्ड|पिन कोड|असफल|अनुरोध|बाँकी छ|प्रक्रियामा|प्रमाणीकरण|छुट|गर्नुहोस्"""
    )
    private val foreignCurrency = Regex("""\b(?:usd|inr|eur|aud|gbp|cny|jpy|cad|aed|sar|qar|hkd|sgd)(?![a-z])|[$£€₹¥]""")
    private val genericParty = Regex(
        """(?:(?:your|my|the) )?(?:bank )?(?:account|wallet|card|balance|self|merchant|recipient|you)""",
        RegexOption.IGNORE_CASE
    )
    private val currency = Regex("""(?:\bnpr|\brs\.?|रु\.?)\s*:?\s*([0-9][0-9,]*(?:\.[0-9]+)?)(?![0-9.,]*[0-9]|\p{L})""", RegexOption.IGNORE_CASE)
    private val splitAmount = Regex("""^(?:\s*[,.:]?\s*[0-9]|\s*%|\s*/\s*\d)""")
    private val balanceLabel = Regex("""(?:\bbal(?:ance)?\.?|available (?:funds|credit|limit)|मौज्दात|ब्यालेन्स)\s*(?:is|of)?\s*[:=-]?\s*$""")
    private val mentionsBalance = Regex("""\bbal(?:ance)?\b|available (?:funds|credit|limit)|मौज्दात|ब्यालेन्स""")
    private val feeMention = Regex("""\bfees?\b|शुल्क""")
    private val chargeLabel = Regex("""(?:\bfees?\b|\bcharge\b|शुल्क)\s*(?:of)?\s*[:=-]?\s*$""")
    private val credit = Regex("""\b(credited|received|loaded|deposited|refunded)\b|जम्मा भयो|प्राप्त भयो|लोड भयो""")
    private val debit = Regex("""\b(debited|paid|sent|withdrawn|charged|deducted|spent|transferred)\b|भुक्तानी भयो|काटियो|पठाइयो""")
    private val transferFrom = Regex("""\btransferred (?:successfully )?from (?!your (?:esewa |wallet)|(?:my |the )?wallet\b)""")
    private val walletLoad = Regex("""\b(?:load(?:ed)?|top[ -]?up)\b|लोड""")
    private val walletPayment = Regex("""\b(?:made (?:a )?(?:successful )?payment|payment of .{1,40} to|send money to)\b""")
    private val completed = Regex("""\b(successful(?:ly)?|completed)\b|सफल""")
    private val reference = Regex("""\b(?:ref(?:erence)?|txn|transaction)(?:\s*(?:id|no\.?))?\s*[:#-]\s*([a-z0-9-]{4,48})\b""", RegexOption.IGNORE_CASE)
    private val party = Regex(
        """\b(?:to|from|at)\s+(?!your esewa account\b)([\p{L}][\p{L}\p{M} &'’-]{1,47}?)""" +
            """(?=\s+(?:ref|txn|on|via|for|bal|avl|available|fee|charge|npr|rs\b|(?:in|from) your esewa account|thank you)|[.,;]|$)""",
        RegexOption.IGNORE_CASE
    )

    private fun normalize(text: String) = Normalizer.normalize(text, Normalizer.Form.NFKC)
        .replace(format, "").replace(spacing, " ").trim()
        .map { if (it in '०'..'९') '0' + (it - '०') else it }.joinToString("")

    private fun unsafe(text: String) = reject.containsMatchIn(text) || foreignCurrency.containsMatchIn(text)

    fun safePreview(text: String) = text.length <= 1000 && !unsafe(normalize(text).lowercase())

    // A clipped payment can show its amount before the completion clause. Only trust that
    // fragment if it also appears in the expanded preview. Generic summaries carry no amount.
    internal fun consistentWalletFragment(short: String, big: String): Boolean {
        val fragment = WalletParser.normalizeCurrency(normalize(short)).removeSuffix("...").trimEnd().lowercase()
        if (!currency.containsMatchIn(fragment) && !credit.containsMatchIn(fragment) && !debit.containsMatchIn(fragment)) {
            return true
        }
        return WalletParser.normalizeCurrency(normalize(big)).contains(fragment, ignoreCase = true)
    }

    fun parse(source: Source, time: Long, input: String): Detection? {
        if (source !in Source.providers || input.length !in 4..1000 || time <= 0) return null
        val wallet = source == Source.WALLET
        val normalized = normalize(input)
        val original = if (wallet) WalletParser.normalizeCurrency(normalized) else normalized
        val text = original.lowercase()
        if (text.length > 1000 || unsafe(text)) return null
        var value: Long? = null
        var balance: Long? = null
        var fee: Long? = null
        var purchase: String? = null
        for (match in currency.findAll(original)) {
            val before = original.take(match.range.first).lowercase()
            val after = original.substring(match.range.last + 1)
            // Never accept only the first group of an unsupported price such as “1 000”.
            if (splitAmount.containsMatchIn(after)) return null
            val number = match.groupValues[1].removeSuffix(",")
            val parsed = paisa(number)
            when {
                balanceLabel.containsMatchIn(before) && balance == null -> {
                    balance = parsed ?: if (number in listOf("0", "0.00")) 0L else return null
                }
                balanceLabel.containsMatchIn(before) -> return null
                chargeLabel.containsMatchIn(before) && fee != null -> return null
                chargeLabel.containsMatchIn(before) -> fee = parsed ?: return null
                value == null -> {
                    value = parsed ?: return null
                    // Bind the success clause to this amount, never a separate sentence or balance.
                    if (wallet && WalletParser.transaction.containsMatchIn(before)) {
                        purchase = WalletParser.purchaseLabel(after) ?: return null
                    }
                }
                else -> return null
            }
        }
        if (mentionsBalance.containsMatchIn(text) && balance == null) return null
        // "Transferred from" describes the incoming leg in a wallet. Keep any separate debit verb.
        val fromWalletSender = wallet && transferFrom.containsMatchIn(text)
        val complete = completed.containsMatchIn(text)
        val incoming = credit.containsMatchIn(text) || fromWalletSender
        if (purchase != null && incoming) return null
        val outgoing = purchase != null || debit.containsMatchIn(if (fromWalletSender) text.replace(transferFrom, "") else text) ||
            (wallet && complete && walletPayment.containsMatchIn(text) && !incoming)
        val refund = "refund" in text
        val load = wallet && walletLoad.containsMatchIn(text)
        if (!incoming && !outgoing && !(complete && (load || Regex("payment|transfer|refund|load|top up|भुक्तानी").containsMatchIn(text)))) return null
        val provider = if (source == Source.BANK) BankParser else WalletParser
        val kind = when {
            value == null && fee != null && outgoing -> Kind.FEE
            refund && !outgoing -> Kind.REFUND
            "charged" in text && !incoming && fee == null && feeMention.containsMatchIn(text) -> Kind.FEE
            else -> provider.classify(text, incoming || (load && !outgoing))
        }
        val uncertain = incoming == outgoing || kind in setOf(Kind.LOAD, Kind.FUND, Kind.REMIT, Kind.SETTLE) ||
            (refund && outgoing)
        return Detection(
            source, time, value ?: fee?.takeIf { kind == Kind.FEE } ?: return null, kind,
            if (uncertain) State.REVIEW else State.CONFIRMED,
            (purchase ?: party.find(original)?.groupValues?.get(1)?.trim())?.takeUnless(genericParty::matches).orEmpty(),
            reference.find(original)?.groupValues?.get(1).orEmpty(),
            balance, fee.takeIf { value != null }
        )
    }
}
