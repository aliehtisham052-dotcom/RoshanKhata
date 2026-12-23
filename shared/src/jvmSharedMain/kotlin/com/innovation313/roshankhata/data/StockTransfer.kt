package com.innovation313.roshankhata.data

/**
 * Goods from one of the owner's shops to another (21 Oct 2026, the critical
 * review): the shops are separate books, so the transfer is written twice —
 * into the receiving book first (its products found by barcode or name, or
 * added), then out of this one — each side one transaction, both with the
 * same TR- number. Two files cannot share one transaction: should the second
 * half fail, the first is reversed by a row of its own (nothing erased) and
 * the failure is reported. Should the power go between the two, a mark on the
 * disk ([TransferMarks]) says so at the next start and [settle] puts it right.
 */
object StockTransfer {

    data class Line(val product: Product, val quantity: Double)

    /** A code the shop printed itself ([Barcodes.internalEan13]: 13 digits, the first a 2), which says nothing in another shop's book. */
    fun isOwnLabel(code: String): Boolean = code.length == 13 && code[0] == '2' && code.all { it in '0'..'9' }

    /** The number both books keep: TR- and the moment, to the second. */
    fun number(now: Long): String = "TR-" + DateWords.format("yyMMdd-HHmmss", now, java.util.Locale.US)

    suspend fun send(from: KhataDao, to: KhataDao, lines: List<Line>, fromShop: String, toShop: String,
                     user: String? = Access.userName, now: Long = System.currentTimeMillis(), allowedBy: String? = null): String {
        // Refused before the other book is touched (23 Oct 2026, the review: the DAO now gates it too).
        Access.requireAllowed(Access.Permission.STOCK_ADJUST, allowedBy)
        val live = lines.filter { it.quantity > 0.0 }
        require(live.isNotEmpty()) { "nothing to transfer" }
        val number = number(now)
        val there = to.productsForTransfer(live.map { it.product })
        // In the receiving product's own unit (22 Oct 2026, the review: 2 cartons sent to a shop that counts
        // bottles arrived as 2 bottles). Units that do not convert stop the transfer before anything is written.
        val inbound = there.zip(live).map { (id, line) ->
            val here = to.productById(id) ?: throw IllegalArgumentException("no such product")
            id to (inUnitOf(line.product, line.quantity, here) ?: throw IllegalArgumentException("units differ: " + line.product.name))
        }
        to.transferStock(number, inbound, fromShop, out = false, user = user, now = now, allowedBy = allowedBy)
        try {
            from.transferStock(number, live.map { it.product.id to it.quantity }, toShop, out = true, user = user, now = now, allowedBy = allowedBy)
        } catch (e: Exception) {
            // The other book took the goods in; this one could not send them: take them back out there.
            // Not to be cut short (22 Dec 2026, RK-249): a closed window cancels this job, and a cancelled job writes nothing.
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                runCatching { to.transferStock("$number ✕", inbound, fromShop, out = true, user = user, now = now, allowedBy = allowedBy) }
            }
            throw e
        }
        return number
    }

    /**
     * A transfer whose end was not seen (23 Dec 2026, RK-031): both books hold it, or neither, or the one half that was
     * written is taken back there. The owner never read "sent", so nothing sent is what stands; he sends again.
     * [saidDone]: both halves were written once at [at]; then a book that lacks it and has newer work did not lose it to a
     * power cut (an older copy was restored over it), and the other book is left alone. True when a half was taken back.
     */
    suspend fun settle(number: String, at: Long, saidDone: Boolean, one: KhataDao, other: KhataDao, now: Long = System.currentTimeMillis()): Boolean {
        val inOne = one.transferRows(number).isNotEmpty()
        val inOther = other.transferRows(number).isNotEmpty()
        if (inOne == inOther) return false
        val lacks = if (inOne) other else one
        if (saidDone && (lacks.lastAuditAt() ?: 0L) > at) return false
        return (if (inOne) one else other).takeBackTransfer(number, now)
    }

    /**
     * [qty] of [from]'s own unit in [to]'s own unit: the same unit (or one
     * not set), or across one of the two products' packs; null when it
     * cannot be said.
     */
    fun inUnitOf(from: Product, qty: Double, to: Product): Double? {
        // The units contract ([Units]): one name per unit, the one stated pack conversion, a quantity kept to six places (BC-271).
        if (Units.agree(from.defaultUnit, to.defaultUnit)) return qty
        // from's own unit is to's pack: to's own units are that many in each
        if (Units.isPack(to, from.defaultUnit)) return Units.toBase(to, qty, from.defaultUnit).first
        // to's own unit is from's pack: from's own units, as packs
        if (Units.isPack(from, to.defaultUnit)) return Units.fromBase(from, qty, to.defaultUnit)
        return null
    }
}
