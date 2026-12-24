package com.innovation313.roshankhata.data

/**
 * How much of a product is actually on the shelf.
 *
 * The arithmetic is trivial and the honesty is not, which is why this lives in
 * Kotlin where it can be tested rather than inside a SUM in SQL.
 *
 * WHAT COUNTS AS WHAT. A supplier bill line is stock arriving. A ledger entry
 * where goods went OUT to the customer (isGiven = 1) is stock leaving. An entry
 * where goods came back IN (isGiven = 0) carrying a quantity is a return, and
 * it puts the goods back on the shelf — a shopkeeper who takes back two
 * unopened bottles has two more bottles, and a stock figure that ignored that
 * would drift further from the truth every season.
 *
 * THE UNIT PROBLEM, AND WHY THIS REFUSES TO GUESS. The bill says the supplier's
 * unit and the counter says the shopkeeper's, and nothing has ever forced them
 * to agree: stock can arrive in "bag" and leave in "kg", or arrive in "carton"
 * and leave in "bottle". Subtracting those numbers produces a figure that looks
 * exact and means nothing. There is no table of conversions here and there
 * should not be one — how many kilos are in a bag is a fact about the product,
 * which nobody has told this app, and inventing 50 would be inventing stock.
 *
 * (The whole units-and-valuation contract is written on [Units]; this is its item 3.)
 *
 * So when the units do not agree, [ProductStock.onHand] is null and the two
 * sides are reported separately. A screen showing "in: 40 bag / out: 300 kg"
 * tells the owner something true. A screen showing "-260" tells them something
 * false, and they would find out which by trusting it.
 */
object Stock {

    /**
     * Everything known about one product's movement.
     *
     * [boughtQty] and [soldQty] are always meaningful on their own.
     * [onHand] is only offered when it can be trusted.
     */
    data class ProductStock(
        val productId: Long,
        val name: String,
        val boughtQty: Double,
        val soldQty: Double,
        val returnedQty: Double,
        /** The unit stock arrived in, where the bills agree on one. */
        val boughtUnit: String?,
        /** The unit stock left in, where the entries agree on one. */
        val soldUnit: String?,
        /**
         * One side was counted in two units the app cannot convert (bills in
         * bag and in kg, with no pack saying how many kg a bag is): its sum
         * means nothing, so there is no figure on hand.
         */
        val mixedUnits: Boolean = false,
        /** The shelf was corrected by hand: ten bought and all ten written off is "none left", not "never traded" (BC-3159). */
        val corrected: Boolean = false,
        /** Work, listed beside the goods with no figure of its own ([listed], schema 47). */
        val isService: Boolean = false
    ) {

        /**
         * Bought, plus what came back, minus what went out — or null when the
         * two sides are not counting the same thing.
         *
         * Null is a real answer and the screen must show it as one. It is not
         * "zero" and it is not "unknown because the app is missing something";
         * it is "these numbers cannot be subtracted from each other".
         */
        val onHand: Double?
            get() = if (unitsAgree) Units.roundQty(boughtQty + returnedQty - soldQty) else null

        /**
         * Whether the two sides are counting in the same unit.
         *
         * A side that has no unit recorded at all does not disagree with
         * anything — plenty of entries are written without one, and treating a
         * blank as a conflict would hide a figure the owner could have had.
         * Only two units that are both present and different are a conflict.
         */
        val unitsAgree: Boolean
            get() {
                if (mixedUnits) return false
                return Units.agree(boughtUnit, soldUnit)
            }

        /** What to label the figure with, when there is a figure. */
        val unit: String? get() = boughtUnit ?: soldUnit

        /** Nothing has moved either way — a product created but never traded. */
        val isUntouched: Boolean
            get() = !corrected && boughtQty == 0.0 && soldQty == 0.0 && returnedQty == 0.0
    }

    /**
     * Join the two halves the database counts separately.
     *
     * The DAO asks SQLite for purchases per product and sales per product in
     * two queries rather than one, because a single query with two joins would
     * multiply the rows — a product on three bills and four sales would return
     * twelve rows and count everything three or four times over. That bug is
     * silent and produces a plausible-looking number, so the two sides are
     * summed apart and married here, where it can be tested.
     */
    fun combine(
        products: List<Product>,
        bought: List<ProductQty>,
        sold: List<ProductQty>,
        returned: List<ProductQty>,
        /**
         * Walk-in counter sales (POS Phase 1): goods that left with no khata
         * entry to count them. Added to [sold] product by product; the unit
         * is the khata side's where both have one, so a disagreement still
         * shows as one.
         */
        walkIn: List<ProductQty> = emptyList(),
        /** Walk-ins' goods back over the counter (POS Phase 3), added to [returned] the same way. */
        walkInReturned: List<ProductQty> = emptyList(),
        /** Corrections to the shelf (POS Phase 6), signed; added to the bought side so a count sets the figure. */
        adjusted: List<ProductQty> = emptyList()
    ): List<ProductStock> {
        val byId = products.associateBy { it.id }
        // Each side may hold a product more than once, one row per unit it was
        // written in (schema 36). Its pack rows become its own unit (carton x 12
        // = bottles); what is left must be one unit, or the side is mixed.
        val boughtBy = side(byId, bought, adjusted)
        val soldBy = side(byId, sold, walkIn)
        val returnedBy = side(byId, returned, walkInReturned)
        val corrected = adjusted.mapTo(HashSet()) { it.productId }

        return products.map { p ->
            val b = boughtBy[p.id]
            val s = soldBy[p.id]
            val r = returnedBy[p.id]
            ProductStock(
                productId = p.id,
                name = p.name,
                boughtQty = b?.qty ?: 0.0,
                soldQty = s?.qty ?: 0.0,
                returnedQty = r?.qty ?: 0.0,
                boughtUnit = b?.unit ?: p.defaultUnit,
                soldUnit = s?.unit,
                mixedUnits = (b?.mixed ?: false) || (s?.mixed ?: false) || (r?.mixed ?: false) ||
                    returnsDisagree(r?.unit, s?.unit ?: b?.unit),
                corrected = p.id in corrected
            )
        }
    }

    private class Side(val qty: Double, val unit: String?, val mixed: Boolean)

    /** Goods back counted in a unit the rest of the product was not (both written, and different). */
    private fun returnsDisagree(returned: String?, other: String?): Boolean = !Units.agree(returned, other)

    /** One side's rows, per product: packs turned into the product's own unit, summed, mixed when two units remain. */
    private fun side(byId: Map<Long, Product>, vararg lists: List<ProductQty>): Map<Long, Side> {
        val rows = lists.flatMap { it }.groupBy { it.productId }
        return rows.mapValues { (id, list) ->
            val p = byId[id]
            var qty = 0.0
            var unit: String? = null
            var mixed = false
            for (row in list) {
                val (q, u) = Units.toBase(p, row.qty, row.unit)
                qty += q
                val n = Units.norm(u)
                if (n != null) {
                    if (unit == null) unit = u else if (Units.norm(unit) != n) mixed = true
                }
            }
            Side(Units.roundQty(qty), unit, mixed)
        }
    }

    /**
     * A quantity summed for one product, with the unit it was counted in.
     *
     * [unit] is whatever unit the rows carried; where the rows disagree among
     * themselves the query returns one of them, and the disagreement surfaces
     * as a unit mismatch above rather than being silently averaged away.
     */
    data class ProductQty(
        val productId: Long,
        val qty: Double,
        val unit: String?
    )

    /**
     * Every product's stock as the book stands now: the four sums the
     * database keeps apart (bought, sold on khata, returned, sold to
     * walk-ins), married here. The one call every stock screen makes.
     */
    suspend fun of(dao: KhataDao): List<ProductStock> = combine(
        // Work is sold and never on a shelf (schema 47): left out here, no list, count, value, order or warning meets it.
        products = dao.productsOnce().filter { !it.isService },
        // One row per product AND unit (schema 36), so a pack converts and a stray unit shows.
        bought = dao.boughtPerProductUnit(),
        sold = dao.soldPerProductUnit(),
        returned = dao.returnedPerProductUnit(),
        walkIn = dao.walkInSoldPerProductUnit(),
        walkInReturned = dao.walkInReturnedPerProductUnit(),
        adjusted = dao.adjustedPerProductUnit()
    )

    /**
     * Every product a list shows: the goods with their stock ([of]), and the shop's services, which have none (schema 47). Only for a
     * page that lists products to open them; a sum, a count or a warning reads [of].
     */
    suspend fun listed(dao: KhataDao): List<ProductStock> = of(dao) + dao.productsOnce().filter { it.isService }
        .map { ProductStock(it.id, it.name, 0.0, 0.0, 0.0, it.defaultUnit, null, isService = true) }
}
