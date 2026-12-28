package np.kharcha

data class PreviewLine(val item: StatementRow, val duplicate: Boolean)
data class StatementPreview(val rows: List<PreviewLine>) {
    val duplicates = rows.count { it.duplicate }
    val newCount = rows.size - duplicates
    // These are statement movements, before review and transfer reconciliation.
    val debits = newAmount(incoming = false)
    val credits = newAmount(incoming = true)

    private fun newAmount(incoming: Boolean) = rows.sumOf {
        if (!it.duplicate && it.item.detection.kind.incoming == incoming) it.item.detection.value else 0L
    }
}

private suspend fun LedgerDao.compare(rows: List<StatementRow>): StatementPreview {
    require(rows.size in 1..StatementCsv.MAX_ROWS)
    val keys = rows.map { it.keys }
    val candidates = rows.filter { it.alertKey != null }.groupBy { it.alertKey }
        .filterValues { group -> group.map { it.identifier }.distinct().size == 1 }
    val slots = rows.flatMap { listOfNotNull(it.alertKey, it.pdfKey) }
    val stored = (keys.flatten() + slots).distinct().chunked(500).flatMap { receipts(it) }.associateBy { it.digest }
    val existing = stored.values.mapNotNull { it.entryId }.distinct().chunked(500)
        .flatMap { selected(it) }.associateBy { it.id }
    val seen = mutableMapOf<String, Detection>()
    val result = rows.mapIndexed { index, item ->
        val ids = keys[index]
        val payment = item.detection
        // If two different balances have the same second and amount, keep both PDF identities.
        val matchedAlert = item.alertKey?.let { key ->
            key in stored && item.pdfKey !in stored && key in candidates
        } == true
        val repeated = matchedAlert || ids.any { it in seen || it in stored }
        if (repeated) {
            fun conflict(): Nothing = throw StatementProblem(
                "Conflicting details in record " + item.number + ". Check its amount, reference or ID."
            )
            fun verify(value: Long, reference: String) {
                if (value != payment.value || !reference.equals(payment.reference, ignoreCase = true)) conflict()
            }
            // One portable identity and its provider reference cannot represent different payments.
            if (ids.mapNotNull(stored::get).map { it.entryId }.distinct().size > 1) conflict()
            for (key in ids) {
                seen[key]?.let { verify(it.value, it.reference) }
                val prior = existing[stored[key]?.entryId] ?: continue
                if (!prior.corrected && prior.value != payment.value) conflict()
                if (prior.reference.isNotBlank() && payment.reference.isNotBlank() &&
                    !prior.reference.equals(payment.reference, ignoreCase = true)
                ) conflict()
            }
        }
        ids.forEach { seen[it] = payment }
        PreviewLine(item, repeated)
    }
    return StatementPreview(result)
}

suspend fun Ledger.preview(rows: List<StatementRow>) = write { compare(rows) }

suspend fun Ledger.importStatement(preview: StatementPreview): Int = write {
    val checked = compare(preview.rows.map { it.item })
    if (checked.newCount == 0) return@write 0
    if (checked != preview) throw StatementProblem("Your ledger changed. Preview the file again.")
    val batch = insert(Batch(importedAt = System.currentTimeMillis()))
    var added = 0
    for ((item, duplicate) in checked.rows) {
        if (duplicate) continue
        // compare() handles alert matching for PDFs as a group. Distinct same-second
        // statement rows keep their own identities and go through the normal repeat check.
        added += addOnce(item.detection, item.identifier, batch, item.category, item.note,
            route = if (item.moBank) BankRoute.PDF else null).count
    }
    check(added == checked.newCount)
    added
}

// Bind each exported identity to this ledger. Reimport cannot resurrect a deleted payment
// or replace a user's edits. A statement file contains no database key or Android identifier.
suspend fun Ledger.prepareExport(rows: List<Entry>) = write {
    require(rows.isNotEmpty())
    for (chunk in rows.chunked(500)) {
        val saved = selected(chunk.map { it.id }).associateBy { it.id }
        if (chunk.any { saved[it.id] != it }) throw StatementProblem("Your ledger changed. Export again.")
        val keys = chunk.associateBy { row ->
            Detection(row.source, row.time, row.value, row.kind, row.state).receipts(row.exportId()).first()
        }
        val known = receipts(keys.keys.toList()).associateBy { it.digest }
        val new = keys.filterKeys { it !in known }.map { (key, row) -> Receipt(key, row.id) }
        if (new.isNotEmpty()) remember(new)
    }
}
