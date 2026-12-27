package np.kharcha

class LedgerActions(
    val add: suspend (Entry) -> Long,
    val editMany: suspend (List<Entry>, List<Entry>, Boolean) -> Unit,
    val deleteMany: suspend (List<Entry>) -> Unit,
    val saveBudget: suspend (Budget) -> Unit,
    val removeBudget: suspend (Budget) -> Unit
) {
    suspend fun edit(entry: Entry, updated: Entry, learn: Boolean) =
        editMany(listOf(entry), listOf(updated), learn)

    suspend fun delete(entry: Entry) = deleteMany(listOf(entry))

    companion object {
        fun from(ledger: Ledger) = LedgerActions(
            ledger::addManual, ledger::editMany, ledger::deleteMany, ledger::saveBudget, ledger::removeBudget
        )
    }
}
