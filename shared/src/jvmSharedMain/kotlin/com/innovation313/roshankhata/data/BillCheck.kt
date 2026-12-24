package com.innovation313.roshankhata.data

/** A supplier bill's own lines against the total typed from its paper (24 Dec 2026, R6b-20): 10 bags at 4,500 with a total of 4,500 was saved unsaid. */
object BillCheck {
    /** What [items] come to; null where there is none, or one has no rate. */
    fun itemsTotal(items: List<BillItem>): Double? =
        if (items.isEmpty() || items.any { it.rate == null }) null
        else Money.round(items.sumOf { LineMath.lineTotal(it.quantity, it.rate) ?: 0.0 })

    /** [itemsTotal] when it is not [total]; null when they agree or there is nothing to compare. */
    fun itemsTotalIfOther(items: List<BillItem>, total: Double?): Double? =
        if (total == null) null else itemsTotal(items)?.takeIf { !Money.isZero(it - total) }
}
