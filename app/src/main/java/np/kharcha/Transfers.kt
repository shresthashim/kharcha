package np.kharcha

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlin.math.abs

@Entity(
    tableName = "transfers",
    indices = [Index("incoming", unique = true)],
    foreignKeys = [
        ForeignKey(Entry::class, ["id"], ["outgoing"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Entry::class, ["id"], ["incoming"], onDelete = ForeignKey.CASCADE)
    ]
)
data class Transfer(
    @PrimaryKey val outgoing: Long,
    val incoming: Long,
    val debitKind: Kind,
    val creditKind: Kind
)

private fun Entry.eligible() = source in Source.providers && !manual && !possibleDuplicate && !corrected && state != State.EXCLUDED &&
    kind !in setOf(Kind.MOVE_IN, Kind.MOVE_OUT)

private fun evidence(a: Entry, b: Entry): Int {
    if (a.source == b.source || a.value != b.value || a.kind.incoming == b.kind.incoming) return 0
    if (!a.eligible() || !b.eligible()) return 0
    val debit = if (a.kind.incoming) b else a
    val credit = if (a.kind.incoming) a else b
    val distance = abs(a.time - b.time)
    if (distance > 600_000) return 0
    val shared = a.reference.isNotBlank() && a.reference.equals(b.reference, ignoreCase = true)
    if (!shared && a.reference.isNotBlank() && b.reference.isNotBlank()) return 0
    val debitHint = if (debit.source == Source.BANK) Kind.FUND else Kind.REMIT
    val creditHint = if (credit.source == Source.WALLET) Kind.LOAD else Kind.SETTLE
    if (debit.kind != debitHint && credit.kind != creditHint) return 0
    if (debit.kind !in setOf(debitHint, Kind.BANK_TRANSFER, Kind.WALLET_TRANSFER, Kind.PAYMENT)) return 0
    if (credit.kind !in setOf(creditHint, Kind.INCOME)) return 0
    return when {
        shared -> 2
        distance <= 120_000 && debit.kind == debitHint && credit.kind == creditHint -> 1
        else -> 0
    }
}

internal fun transferPartner(row: Entry, choices: List<Entry>): Entry? {
    val ranked = choices.groupBy { evidence(row, it) }
    return (ranked[2] ?: ranked[1])?.singleOrNull()
}
