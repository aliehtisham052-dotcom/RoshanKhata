package com.innovation313.roshankhata.data


/**
 * What the shop actually earned on what it sold.
 *
 * Profit on a sale line is quantity × (sale rate − purchase rate). The sale
 * rate is on the line itself. The purchase rate is the part that has to be
 * found, and this object is honest about where it finds it:
 *
 * 1. The cost is the owner's cost price on the product, else the weighted
 *    average of every purchase of that product dated ON OR BEFORE the sale —
 *    the price the shop had actually paid by the time it sold. A batch the
 *    owner tagged on the line does not change the figure (BC-279): it decides
 *    which stock is left, not what a unit cost. A purchase recorded after the sale cannot have
 *    been its cost, so it does not count. The sales report's khata lines cost
 *    a sale by the very same call ([Cost.forSale], BC-261).
 * 2. A line whose product has no priced purchase by then, whose unit does not
 *    match the purchases (bought in "bag", sold in "kg" — see [Stock]), or
 *    which carries no product or no sale rate at all, has NO cost. It is left
 *    out, counted in [ProfitReport.skippedLines], and the report says what
 *    share of the month's sales it was able to work out. A figure built on a
 *    guessed cost would look exact and be wrong; "worked out from 70% of
 *    sales" is a true sentence.
 *
 * Goods given free (marked free, a rate of nought, or no rate on a bill whose
 * priced goods already make up the whole amount: BC-2901) earn nothing and still
 * cost what they cost, so they lower the profit; [ProfitReport.freeCost] says by how much. Goods the customer brought back
 * (isGiven = 0 with a quantity) reverse both the sale and its cost.
 *
 * The counter's tickets, a customer's and a walk-in's alike, are read from
 * the tickets' own lines: the tax in them left out and each costed at the cost
 * it carried when it was rung up; goods back from them take their margin off
 * again (23 Oct 2026 for the walk-ins; 22 Dec 2026, A-01, for the customers'
 * — read from the khata, the government's tax counted as profit and a ticket
 * returned whole showed a loss).
 *
 * Expenses from the Cashbook are reported on their own line, never folded
 * into the per-product figures: rent is not a cost of Urea.
 *
 * Everything is arithmetic over the owner's own ledger, on the phone. Nothing
 * here writes.
 */
object Profit {

    /** One sale (or return) line as the DAO reads it. */
    data class SaleLine(
        val productId: Long?,
        val itemName: String?,
        val quantity: Double?,
        val unit: String?,
        val rate: Double?,
        val isBonus: Boolean,
        val billItemId: Long?,
        val timestamp: Long,
        /** 1 = goods went out (a sale); 0 = goods came back (a return). */
        val isGiven: Boolean,
        /**
         * The entry's own amount and its priced lines' total (21 Oct 2026): an
         * entry written for less than its goods (a discount, a round-off) gave
         * that discount, and profit counted the goods at full price.
         */
        val entryAmount: Double? = null,
        val entryLinesTotal: Double? = null,
        /** The cost the owner wrote on the product, and the unit it is per (8 Nov review M49: the sales report used it, Insights did not). */
        val costPrice: Double? = null,
        val productUnit: String? = null,
        /** The product's pack (carton = 12 pieces), so a sale in the pack is costed as the sales report costs it (BC-261). */
        val packUnit: String? = null,
        val packSize: Double? = null
    ) {
        /** What the entry actually charged for each rupee of its goods: never more than 1 (freight on top is not profit). */
        val charged: Double get() {
            val lines = entryLinesTotal ?: return 1.0
            val amount = entryAmount ?: return 1.0
            return if (lines > 0.0 && amount < lines) (amount / lines).coerceIn(0.0, 1.0) else 1.0
        }
    }

    /** One priced supplier-bill line as the DAO reads it. */
    data class PurchaseLine(
        val id: Long,
        val productId: Long?,
        val quantity: Double,
        val unit: String?,
        val rate: Double,
        val billDate: Long
    )

    /** One product's month, ranked by what it earned. */
    data class ProductProfit(
        val productId: Long,
        val name: String,
        val soldQty: Double,
        val unit: String?,
        val revenue: Double,
        val cost: Double
    ) {
        val profit: Double get() = revenue - cost
    }

    data class ProfitReport(
        /** Revenue minus cost over the lines whose cost is known. */
        val grossProfit: Double,
        /** Sale value of those same lines — what the gross figure covers. */
        val coveredRevenue: Double,
        /** Every sale in the period, lines or no lines (the Insights total). */
        val salesTotal: Double,
        /** Cashbook outgoings in the period. */
        val expenses: Double,
        /** Products with a known cost, highest profit first. */
        val products: List<ProductProfit>,
        /** Sale lines that had to be left out (no product, rate, or cost). */
        val skippedLines: Int,
        /** Sale lines that went in. */
        val countedLines: Int,
        /** What the goods given free had cost, less those brought back: it is off [grossProfit], and the page says so (BC-2901). */
        val freeCost: Double = 0.0,
        /** Every sale in the span has its cost, a sale written as money alone included (the sales report's [SalesReport.costComplete]). */
        val costComplete: Boolean = skippedLines == 0
    ) {
        /** The page names [freeCost] only when it took something off. */
        val saysFree: Boolean get() = Money.isPositive(freeCost)

        val netAfterExpenses: Double get() = grossProfit - expenses

        /**
         * The net, or null until every sale has its cost: the sales report's rule (BC-3056). The expenses are the whole shop's, so with
         * a cost known for 30% of the sales, a rent of 40,000 stood here as a big loss while the sales report showed a dash.
         */
        val netOrNull: Double? get() = if (costComplete) netAfterExpenses else null

        /** Nothing could be worked out at all. */
        val isEmpty: Boolean get() = countedLines == 0

        /**
         * How much of the month's sales the gross figure is built on, 0..100,
         * or null when there were no sales to measure against. Capped at 100:
         * lines can add up to more than the entry they belong to when a
         * discount was given on the total.
         */
        val coveragePercent: Int?
            get() = if (salesTotal <= 0.0) null
            else ((coveredRevenue / salesTotal) * 100).toInt().coerceIn(0, 100)
    }

    /**
     * The purchase rate for one sale line, or null when there is none to be
     * had honestly. Exposed for the tests; [compute] is the caller.
     *
     * ONE cost rule for a sold line, on every screen (BC-261, BC-279): [Cost.forSale] — the owner's cost price, else the
     * weighted average of the purchases dated on or before the sale, else the newest rate that can be said, with packs and
     * units by [Units] ([Cost.forUnit]). The sales report's khata lines, the counter ([Counter.costOf]) and the shelf's
     * value ([Cost.perUnit]) read the same rule. A batch the owner tagged on the line ([SaleLine.billItemId]) is NOT costed
     * on its own rate: Insights alone did that, so the same sale showed one profit here and another on the sales report
     * (a batch bought at 200 against an average of 150: 50 a unit apart). The batch still decides which stock is left
     * ([Fefo]); what a unit cost is the contract's one figure.
     */
    internal fun costFor(
        line: SaleLine,
        purchasesByProduct: Map<Long, List<PurchaseLine>>
    ): Double? {
        val productId = line.productId ?: return null
        val product = Product(
            id = productId, name = line.itemName.orEmpty(), nameKey = "", normalisedName = "",
            defaultUnit = line.productUnit, packUnit = line.packUnit, packSize = line.packSize, costPrice = line.costPrice
        )
        val bought = purchasesByProduct[productId].orEmpty()
            .sortedWith(compareByDescending<PurchaseLine> { it.billDate }.thenByDescending { it.id })
            .map { Cost.Dated(it.quantity, it.unit, it.rate, it.billDate) }
        return Cost.forSale(product, line.timestamp, line.unit, bought)
    }

    /**
     * Marry the two halves the DAO reads separately — the same reason as
     * [Stock.combine]: a product on three bills and four sales must not be
     * counted twelve times by one joined query.
     */
    fun compute(
        sales: List<SaleLine>,
        purchases: List<PurchaseLine>,
        productNames: Map<Long, String>,
        salesTotal: Double,
        expenses: Double,
        /**
         * The counter's tickets' lines, every customer's and walk-in's (23 Oct
         * and 22 Dec 2026): [sales] never holds them, yet [salesTotal]
         * does. Each is costed at the cost written on its line when it was rung
         * up ([SoldLine.cost]); a line without one is skipped and said so.
         */
        tickets: List<SoldLine> = emptyList(),
        /** Goods back from those tickets: the margin their sale made comes off again, where its cost was known. */
        ticketReturns: List<ReturnedLine> = emptyList(),
        /** Goods brought back on the khata, line by line as [KhataSales] reads them: each takes off what such a sale put on. */
        khataReturns: List<SoldLine> = emptyList(),
        /** Whether every sale has its cost, where the caller knows of sales that reach no line here; null reads it from the lines left out. */
        costComplete: Boolean? = null
    ): ProfitReport {
        val byProduct = purchases.filter { it.productId != null }.groupBy { it.productId!! }

        var gross = 0.0
        var covered = 0.0
        var counted = 0
        var skipped = 0
        var free = 0.0
        val perProduct = LinkedHashMap<Long, ProductProfit>()

        for (line in sales) {
            val qty = line.quantity
            if (qty == null || qty <= 0.0) { skipped++; continue }
            // A bonus line has no price by definition; any other line needs one.
            val rate = if (line.isBonus) 0.0 else line.rate
            if (rate == null) { skipped++; continue }
            val cost = costFor(line, byProduct)
            if (cost == null) { skipped++; continue }

            val sign = if (line.isGiven) 1.0 else -1.0
            val revenue = sign * qty * rate * line.charged
            val lineCost = sign * qty * cost
            if (rate == 0.0) free += lineCost
            gross += revenue - lineCost
            covered += revenue
            counted++

            val pid = line.productId ?: continue
            val prev = perProduct[pid]
            val name = productNames[pid] ?: line.itemName ?: prev?.name ?: ""
            perProduct[pid] = ProductProfit(
                productId = pid,
                name = name,
                soldQty = (prev?.soldQty ?: 0.0) + sign * qty,
                unit = prev?.unit ?: line.unit,
                revenue = (prev?.revenue ?: 0.0) + revenue,
                cost = (prev?.cost ?: 0.0) + lineCost
            )
        }

        for ((line, sign) in tickets.map { it to 1.0 } + khataReturns.map { it to -1.0 }) {
            val known = line.cost
            if (line.quantity <= 0.0 || known == null) { skipped++; continue }
            val lineCost = sign * known
            val revenue = sign * line.earned   // the ticket's rounding is in it (BC-2902)
            if (line.givenFree) free += lineCost
            gross += revenue - lineCost
            covered += revenue
            counted++
            val pid = line.productId ?: continue
            val prev = perProduct[pid]
            perProduct[pid] = ProductProfit(
                productId = pid,
                name = productNames[pid] ?: line.itemName.ifBlank { prev?.name ?: "" },
                soldQty = (prev?.soldQty ?: 0.0) + sign * line.quantity,
                unit = prev?.unit ?: line.unit,
                revenue = (prev?.revenue ?: 0.0) + revenue,
                cost = (prev?.cost ?: 0.0) + lineCost
            )
        }
        for (back in ticketReturns) {
            val backCost = back.cost ?: continue
            val revenue = back.earned
            if (back.rate == 0.0) free -= backCost
            gross -= revenue - backCost
            covered -= revenue
            // Off the product too, as goods brought back on the khata are, so the products add up to the gross.
            val pid = back.productId ?: continue
            val prev = perProduct[pid]
            perProduct[pid] = ProductProfit(
                productId = pid,
                name = productNames[pid] ?: prev?.name ?: "",
                soldQty = (prev?.soldQty ?: 0.0) - back.quantity,
                unit = prev?.unit,
                revenue = (prev?.revenue ?: 0.0) - revenue,
                cost = (prev?.cost ?: 0.0) - backCost
            )
        }

        return ProfitReport(
            grossProfit = gross,
            coveredRevenue = covered,
            salesTotal = salesTotal,
            expenses = expenses,
            products = perProduct.values.sortedByDescending { it.profit },
            skippedLines = skipped,
            countedLines = counted,
            freeCost = LineMath.round(free),
            costComplete = costComplete ?: (skipped == 0)
        )
    }

    /** The report for [from, to). A few small reads, all indexed on time. */
    suspend fun between(dao: KhataDao, from: Long, to: Long): ProfitReport {
        val products = dao.productsOnce().associateBy { it.id }
        val bought = dao.profitPurchaseLinesBefore(to).filter { it.productId != null }.groupBy { it.productId!! }
        // The khata's goods by the sales report's own lines (BC-2620): each cut to the coin and an entry's discount shared over them
        // once. Worked out here a second time and never rounded, a month of part bags said a few coins less here than there.
        suspend fun every(rows: List<KhataSaleRow>): List<SoldLine> = KhataSales.lines(rows) { id ->
            KhataSales.Shelf(products[id] ?: dao.productById(id), bought[id].orEmpty()
                .sortedWith(compareByDescending<PurchaseLine> { it.billDate }.thenByDescending { it.id })
                .map { Cost.Dated(it.quantity, it.unit, it.rate, it.billDate) })
        }
        fun goods(lines: List<SoldLine>) = lines.filter { it.itemName.isNotEmpty() || it.productId != null }   // money with no goods is in no line of profit
        val counter = SoldLines.spread(dao.soldLinesBetween(from, to))
        val onKhata = every(KhataSales.rowsBetween(dao, from, to))
        return compute(
            sales = emptyList(),
            purchases = emptyList(),
            productNames = products.mapValues { it.value.name },
            salesTotal = dao.salesTotalBetween(from, to),
            // (from, to]; shift by one to read [from, to). A walk-in's refund (category Return) is a
            // return, not an expense (23 Oct 2026, the review: it came off in full, as if it were rent).
            // Staff pay is a cost too (3 Nov 2026 audit, M03): it lives in its own table, so profit never saw it.
            expenses = dao.cashbookExpensesBetween(from - 1, to - 1) + dao.staffPaidBetween(from - 1, to - 1),
            // Each ticket's lines cut to the coin, as the sales report reads them (BC-252): one gross on both screens.
            tickets = counter + goods(onKhata),
            ticketReturns = ReturnedLines.spread(dao, dao.returnedLinesBetween(from, to)),
            khataReturns = goods(every(dao.khataReturnRowsBetween(from, to))),
            costComplete = (counter + onKhata).all { it.cost != null }
        )
    }

    /**
     * The month in progress so far: [its first moment, now + 1), THE one month rule (MonthWindow, D15-19; BC-1360, 16 Dec 2026),
     * the same span as the Insights page's sales beside it. It took the whole calendar month: on 10 March a sale of 2,000.00 at a
     * cost of 1,500.00 dated 20 March was in this profit (500.00) and in none of the page's sales. A month that is over is whole.
     */
    suspend fun thisMonth(dao: KhataDao, now: Long = System.currentTimeMillis(), tz: java.util.TimeZone = java.util.TimeZone.getDefault()): ProfitReport =
        MonthWindow.thisMonth(now, tz).let { (from, to) -> between(dao, from, to) }

    /** The month just gone. */
    suspend fun lastMonth(dao: KhataDao, now: Long = System.currentTimeMillis(), tz: java.util.TimeZone = java.util.TimeZone.getDefault()): ProfitReport =
        MonthWindow.lastMonth(now, tz).let { (from, to) -> between(dao, from, to) }
}
