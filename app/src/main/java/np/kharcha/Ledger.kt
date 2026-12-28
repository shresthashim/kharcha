package np.kharcha

import androidx.room.withTransaction
import java.security.MessageDigest
import java.util.Base64
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext

internal fun digest(vararg fields: Any): String {
    val sha = MessageDigest.getInstance("SHA-256")
    for (field in fields) {
        val value = field.toString().toByteArray()
        sha.update(value.size.toString().toByteArray())
        sha.update(':'.code.toByte())
        sha.update(value)
    }
    return Base64.getUrlEncoder().withoutPadding().encodeToString(sha.digest())
}

internal fun Detection.receipts(event: String): List<String> = buildList {
    val leg = if (kind == Kind.FEE) "fee" else if (kind.incoming) "credit" else "debit"
    add(digest("event", source, event, leg))
    if (reference.isNotBlank()) add(digest("reference", source, reference.uppercase(), leg))
}

// The bank prints a whole-second transaction time. A route marker can match an alert
// across sources, but must never replace a PDF's balance or a provider's own reference.
internal enum class BankRoute { ALERT, MOBANK, PDF }

internal fun Detection.bankKey(route: BankRoute): String? {
    if (source != Source.BANK || (state != State.CONFIRMED && kind !in setOf(Kind.FUND, Kind.SETTLE))) return null
    val leg = when (kind) {
        Kind.INCOME, Kind.FUND, Kind.SETTLE, Kind.FEE -> kind.name
        Kind.BANK_TRANSFER, Kind.QR, Kind.PAYMENT, Kind.CASH -> "debit"
        else -> return null
    }
    return digest("nic-alert", route, leg, time / 1000, value)
}

internal fun Detection.mayRepeat(prior: Entry): Boolean {
    if (prior.source != source || prior.value != value || prior.kind.incoming != kind.incoming) return false
    if ((kind == Kind.FEE) != (prior.kind == Kind.FEE)) return false
    if (reference.isNotBlank() && prior.reference.isNotBlank()) return false
    return merchant.isBlank() || prior.merchant.isBlank() || merchant.equals(prior.merchant, true)
}

data class LedgerState(
    val rows: List<Entry> = emptyList(),
    val lastSeen: Map<Source, Long> = emptyMap(),
    val budgets: List<Budget> = emptyList(),
    val loading: Boolean = false,
    val failed: Boolean = false
)

@Singleton
class Ledger @Inject constructor(private val provider: Provider<LedgerDb>) {
    private val db get() = provider.get()

    fun observe(): Flow<LedgerState> = flow {
        val dao = db.dao()
        emitAll(combine(dao.observe(), dao.lastSeen(), dao.limits()) { rows, stamps, limits ->
            LedgerState(rows, stamps.associate { it.source to it.time }, limits)
        })
    }.flowOn(Dispatchers.IO).catch { emit(LedgerState(failed = true)) }

    internal suspend fun <R> write(block: suspend LedgerDao.() -> R): R = withContext(Dispatchers.IO) {
        val database = db
        database.withTransaction { database.dao().block() }
    }

    suspend fun record(row: Detection, notificationKey: String, postedAt: Long): Int = write {
        require(row.source in Source.providers)
        val event = digest("notification", notificationKey, postedAt)
        val principal = addOnce(row, event, route = BankRoute.MOBANK)
        var added = principal.count
        row.fee?.let { fee ->
            val charge = row.copy(
                kind = Kind.FEE, value = fee, fee = null, balance = null,
                state = when {
                    principal.ambiguous -> State.REVIEW
                    row.kind == Kind.FUND || row.kind == Kind.REMIT -> State.CONFIRMED
                    else -> row.state
                }
            )
            added += addOnce(charge, event).count
        }
        if (row.time > (detected(row.source) ?: 0L)) stamp(Stamp(row.source, row.time))
        added
    }

    internal suspend fun recordBankAlert(row: Detection): Int = write {
        val event = requireNotNull(row.bankKey(BankRoute.ALERT))
        // Keep the MoBank app health stamp separate from messaging notifications.
        addOnce(row, event, route = BankRoute.ALERT).count
    }

    internal data class Insertion(val count: Int, val ambiguous: Boolean = false)

    internal suspend fun LedgerDao.addOnce(
        row: Detection, event: String, batch: Long? = null, explicitCategory: Category? = null, note: String = "",
        route: BankRoute? = null
    ): Insertion {
        val keys = row.receipts(event)
        val slot = route?.let(row::bankKey)
        val counterparts = when {
            slot == null || route == BankRoute.PDF -> emptyList()
            route == BankRoute.ALERT -> listOfNotNull(row.bankKey(BankRoute.MOBANK), row.bankKey(BankRoute.PDF))
            else -> listOfNotNull(row.bankKey(BankRoute.ALERT))
        }
        val matches = receipts(keys + listOfNotNull(slot) + counterparts).associateBy { it.digest }
        val newSlot = slot?.takeUnless(matches::containsKey)
        // Prefer the provider reference over the notification identity, independent of query order.
        val match = keys.asReversed().firstNotNullOfOrNull(matches::get)
            ?: if (newSlot != null) counterparts.firstNotNullOfOrNull(matches::get) else null
        if (match != null) {
            val current = match.entryId?.let { entry(it) }
            val unseen = keys.filterNot(matches::containsKey)
            val conflicting = current != null && !current.corrected && (
                current.value != row.value || current.reference.isNotBlank() && row.reference.isNotBlank() &&
                    !current.reference.equals(row.reference, ignoreCase = true)
                )
            if (conflicting) {
                // A changed amount is neither evidence of a second completed payment nor a safe overwrite.
                val identity = digest("conflict", keys.last(), row.value)
                if (receipts(listOf(identity)).isNotEmpty()) return Insertion(0, true)
                val reusedReference = keys.size == 2 && keys.last() in matches
                val disputed = row.copy(state = State.REVIEW, reference = if (reusedReference) "" else row.reference)
                return insertPayment(disputed, unseen + identity, true, batch, explicitCategory, note)
            }
            val bindings = unseen + listOfNotNull(newSlot)
            if (bindings.isNotEmpty()) remember(bindings.map { Receipt(it, match.entryId) })
            if (current != null && !current.corrected) enrich(current, row)
            return Insertion(0, current == null || current.possibleDuplicate)
        }
        val near = near(row.source, row.value, row.time - 90_000, row.time + 90_000).filter(row::mayRepeat)
        val bindings = keys + listOfNotNull(newSlot)
        if (route == BankRoute.ALERT && near.isNotEmpty()) {
            // Existing 0.1.1 ledgers have no route markers. Only link one exact, untouched entry.
            val same = near.filter {
                !it.manual && !it.corrected && it.state == State.CONFIRMED && it.kind == row.kind &&
                    it.time / 1000 == row.time / 1000
            }.singleOrNull()
            if (same != null) {
                remember(bindings.map { Receipt(it, same.id) })
                return Insertion(0)
            }
            // Equal amounts with distinct bank timestamps are separate events.
            val known = near.mapNotNull { row.copy(time = it.time).bankKey(BankRoute.ALERT) }
                .distinct().chunked(500).flatMap { receipts(it) }.mapNotNull { it.entryId }.toSet()
            return insertPayment(row, bindings, near.any { it.id !in known }, batch, explicitCategory, note)
        }
        return insertPayment(row, bindings, near.isNotEmpty(), batch, explicitCategory, note)
    }

    private suspend fun LedgerDao.enrich(current: Entry, row: Detection) {
        val merchant = current.merchant.ifBlank { row.merchant }
        val category = if (merchant != current.merchant && current.category == Category.UNKNOWN) {
            classify(merchant, current.kind, rule(merchantKey(merchant)))
        } else current.category
        val enriched = current.copy(
            merchant = merchant, category = category, reference = current.reference.ifBlank { row.reference },
            balance = current.balance ?: row.balance,
            balanceTime = current.balanceTime ?: row.balance?.let { row.time }
        )
        if (current != enriched) {
            update(enriched)
            reconcile(enriched)
        }
    }

    private suspend fun LedgerDao.insertPayment(
        row: Detection, keys: List<String>, possibleDuplicate: Boolean, batch: Long?,
        explicitCategory: Category?, note: String
    ): Insertion {
        val entry = Entry(
            source = row.source, time = row.time, value = row.value, kind = row.kind,
            state = if (possibleDuplicate && row.state == State.CONFIRMED) State.REVIEW else row.state,
            merchant = row.merchant, reference = row.reference, balance = row.balance,
            balanceTime = row.balance?.let { row.time },
            category = explicitCategory ?: classify(row.merchant, row.kind, rule(merchantKey(row.merchant))),
            batchId = batch, note = note, possibleDuplicate = possibleDuplicate
        )
        val id = insert(entry)
        remember(keys.map { Receipt(it, id) })
        reconcile(entry.copy(id = id))
        return Insertion(1, possibleDuplicate)
    }

    private suspend fun LedgerDao.reconcile(row: Entry) {
        if (row.source == Source.CASH || row.kind in setOf(Kind.MOVE_OUT, Kind.MOVE_IN, Kind.FEE, Kind.CASH, Kind.REFUND)) return
        val opposite = if (row.source == Source.BANK) Source.WALLET else Source.BANK
        val choices = near(opposite, row.value, row.time - 600_000, row.time + 600_000)
        val other = transferPartner(row, choices) ?: return
        // Require an unambiguous match from both directions.
        val reverse = near(row.source, other.value, other.time - 600_000, other.time + 600_000)
        if (transferPartner(other, reverse)?.id != row.id) return
        val debit = if (row.kind.incoming) other else row
        val credit = if (row.kind.incoming) row else other
        pair(Transfer(debit.id, credit.id, debit.kind, credit.kind))
        update(debit.copy(kind = Kind.MOVE_OUT, state = State.CONFIRMED))
        update(credit.copy(kind = Kind.MOVE_IN, state = State.CONFIRMED))
    }

    private suspend fun LedgerDao.detach(row: Entry) {
        val match = link(row.id) ?: return
        val wasDebit = match.outgoing == row.id
        val partner = checkNotNull(entry(if (wasDebit) match.incoming else match.outgoing))
        unpair(match)
        update(partner.copy(
            kind = if (wasDebit) match.creditKind else match.debitKind,
            state = State.REVIEW,
            corrected = true
        ))
    }

    suspend fun saveBudget(budget: Budget) = write { limit(budget) }

    suspend fun removeBudget(budget: Budget) = write { forget(budget) }

    suspend fun addManual(row: Entry): Long = write {
        require(row.id == 0L && row.manual && row.state == State.CONFIRMED)
        require(row.time <= System.currentTimeMillis())
        val category = if (row.category != Category.UNKNOWN) row.category else
            classify(row.merchant, row.kind, rule(merchantKey(row.merchant)))
        // A deliberate entry is independent of notification identities and detection health.
        insert(row.copy(category = category))
    }

    private suspend fun LedgerDao.verifySelection(rows: List<Entry>) {
        require(rows.isNotEmpty())
        val expected = rows.associateBy { it.id }
        require(expected.size == rows.size)
        // Stay below older SQLite bind limits. Validate the complete snapshot before any mutation.
        for (ids in expected.keys.chunked(500)) {
            val loaded = selected(ids)
            check(loaded.size == ids.size && loaded.all { expected[it.id] == it })
        }
    }

    suspend fun edit(original: Entry, updated: Entry, learnCategory: Boolean = true) =
        editMany(listOf(original), listOf(updated), learnCategory)

    suspend fun editMany(originals: List<Entry>, replacements: List<Entry>, learnCategory: Boolean) = write {
        require(originals.size == replacements.size)
        verifySelection(originals)
        val changes = originals.zip(replacements)
        for ((original, updated) in changes) {
            require(original.id == updated.id && original.manual == updated.manual)
            require(original.manual || original.source == updated.source)
            require(updated.batchId == original.batchId && original.reference == updated.reference)
            require(updated.balance == original.balance && updated.balanceTime == original.balanceTime)
            require(updated.time == original.time || updated.time <= System.currentTimeMillis())
            if (updated.kind != original.kind || updated.value != original.value ||
                updated.state != original.state || updated.time != original.time
            ) detach(original)
        }
        for ((original, updated) in changes) {
            if (learnCategory && updated.merchant.isNotBlank() && updated.category != original.category &&
                updated.state == State.CONFIRMED && updated.expense != 0L
            ) learn(MerchantRule(merchantKey(updated.merchant), updated.category))
            update(updated.copy(
                corrected = true,
                possibleDuplicate = original.possibleDuplicate && updated.state == State.REVIEW
            ))
        }
    }

    suspend fun delete(original: Entry) = deleteMany(listOf(original))

    suspend fun deleteMany(rows: List<Entry>) = write {
        verifySelection(rows)
        rows.forEach { detach(it) }
        rows.forEach { remove(it) }
    }
}
