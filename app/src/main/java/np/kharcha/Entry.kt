package np.kharcha

import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

val kathmandu: ZoneId = ZoneId.of("Asia/Kathmandu")
fun dateOf(time: Long) = Instant.ofEpochMilli(time).atZone(kathmandu).toLocalDate()
fun money(paisa: Long) = String.format(Locale.US, "NPR %,.2f", BigDecimal.valueOf(paisa, 2))

private val amount = Regex("""(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,2}(?:,[0-9]{2})+,[0-9]{3})(?:\.[0-9]{1,2})?""")

fun paisa(number: String): Long? {
    if (number.length > 20 || !amount.matches(number)) return null
    return number.replace(",", "").toBigDecimal().movePointRight(2)
        .takeIf { it.signum() > 0 && it <= BigDecimal("9999999999999") }?.longValueExact()
}

enum class Source(val label: String, val app: String) {
    WALLET("eSewa", "com.f1soft.esewa"),
    BANK("NIC ASIA", "com.f1soft.nicasiamobilebanking"),
    CASH("Cash", "");

    companion object {
        val providers = listOf(WALLET, BANK)
        fun approved(packageName: String) = providers.find { it.app == packageName }
    }
}

enum class Kind(val label: String, val incoming: Boolean = false) {
    PAYMENT("Payment"), QR("QR payment"), BANK_TRANSFER("Bank transfer"),
    WALLET_TRANSFER("Wallet transfer"), INCOME("Incoming payment", true),
    LOAD("Wallet top-up", true), FUND("Wallet funding"), REFUND("Refund", true),
    CASH("Cash withdrawal"), FEE("Financial charge"),
    REMIT("Wallet to bank"), SETTLE("Bank deposit from wallet", true),
    MOVE_IN("Internal transfer in", true), MOVE_OUT("Internal transfer out")
}

enum class State { CONFIRMED, REVIEW, EXCLUDED }

data class Detection(
    val source: Source,
    val time: Long,
    val value: Long,
    val kind: Kind,
    val state: State,
    val merchant: String = "",
    val reference: String = "",
    val balance: Long? = null,
    val fee: Long? = null
)
