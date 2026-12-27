package np.kharcha

val Kind.transfer: Boolean get() = when (this) {
    Kind.LOAD, Kind.FUND, Kind.REMIT, Kind.SETTLE, Kind.MOVE_IN, Kind.MOVE_OUT -> true
    else -> false
}

data class Totals(
    val spent: Long = 0,
    val income: Long = 0,
    val cash: Long = 0,
    val refunds: Long = 0
) {
    val net get() = Math.subtractExact(Math.subtractExact(income, spent), cash)
}

val Entry.expense: Long get() = when {
    state != State.CONFIRMED || kind.transfer || kind == Kind.INCOME || kind == Kind.CASH -> 0L
    kind == Kind.REFUND -> -value
    else -> value
}

fun Iterable<Entry>.totals(): Totals {
    var spent = 0L
    var income = 0L
    var cash = 0L
    var refunds = 0L
    for (row in this) {
        if (row.state != State.CONFIRMED) continue
        spent = Math.addExact(spent, row.expense)
        when (row.kind) {
            Kind.INCOME -> income = Math.addExact(income, row.value)
            Kind.CASH -> cash = Math.addExact(cash, row.value)
            Kind.REFUND -> refunds = Math.addExact(refunds, row.value)
            else -> Unit
        }
    }
    return Totals(spent, income, cash, refunds)
}
