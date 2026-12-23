package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words

/**
 * The day's figures from the counter and the books (POS Phase 4, the Z
 * report): what was rung up and how it was paid, what came back, what was
 * voided, the discounts and tax given, the cash that moved through the
 * khata and the cashbook, and what the drawer should hold against what was
 * counted. Everything here is summed from the rows themselves (sales,
 * returns, entries, cashbook), never from a stored total — the rule every
 * figure in the app keeps.
 *
 * The window is [from, to): a calendar day by default, or whatever the
 * owner asks for. [countedCash] and [opening] come from the day's close
 * where one was made, so the report says what the count found.
 */
data class ZReport(
    val from: Long,
    val to: Long,
    val saleCount: Int,
    val salesTotal: Double,
    val byMethod: Map<String, Double>,
    val onAccount: Double,
    val discounts: Double,
    val tax: Double,
    val voidCount: Int,
    val voidedTotal: Double,
    val returnCount: Int,
    val returnsTotal: Double,
    val refundsByMethod: Map<String, Double>,
    val khataCashIn: Double,
    val khataCashOut: Double,
    val cashbookIn: Double,
    val cashbookOut: Double,
    val opening: Double?,
    val counted: Double?,
    val profit: Double?,
    /**
     * What the books said the drawer held WHEN the day was closed (21 Oct 2026):
     * the close keeps its own figures, so a sale rung up after the count does
     * not show as a shortage in the count. Null when the day was not closed.
     */
    val closeExpected: Double? = null,
    /** Cash bills and staff pay that day (3 Nov 2026 audit, M03): cash out with no cashbook or khata row. */
    val otherCashOut: Double = 0.0,
    /** What the counter's own tickets came to (the profit is worked on these; [salesTotal] also holds the khata's sales). */
    val counterSales: Double = salesTotal,
    /** When the day's close (the last count) was made; null when the day was not closed (8 Nov 2026: the report says which count its drawer figure is at). */
    val closedAt: Long? = null
) {
    /** A titled block of the report: the share and the screens read the report by these. */
    data class Section(val title: String, val rows: List<Pair<String, String>>)

    /** Cash in the drawer by the books: the close's own figure, else opening + every cash in − every cash out. */
    val expectedCash: Double? get() = closeExpected ?: opening?.let { LineMath.round(it + khataCashIn + cashbookIn - khataCashOut - cashbookOut - otherCashOut) }
    val variance: Double? get() = if (counted != null && expectedCash != null) LineMath.round(counted - expectedCash!!) else null

    companion object {
        suspend fun compute(dao: KhataDao, from: Long, to: Long): ZReport {
            val sales = dao.countedSalesBetween(from, to)
            val done = sales.filter { it.status == SaleStatus.DONE }
            val voided = sales.filter { it.status == SaleStatus.VOID }
            val byMethod = LinkedHashMap<String, Double>()
            var discounts = 0.0; var tax = 0.0; var onAccount = 0.0
            var cost = 0.0; var costKnown = true; var roundOff = 0.0
            for (s in done) {
                val full = dao.saleWithLines(s.id) ?: continue
                discounts += full.sale.discountAmount + full.items.sumOf { it.discount }
                // Tax added on top, and tax inside prices that hold it (schema 36): both are the government's.
                tax += full.sale.taxAmount + full.items.filter { it.taxIncluded == true }.sumOf { it.taxAmount ?: 0.0 }
                onAccount += full.sale.creditAmount
                roundOff += full.sale.roundOff
                for (p in full.payments) byMethod[p.method] = (byMethod[p.method] ?: 0.0) + p.amount
                for (i in full.items) {
                    val c = i.costRate
                    if (c == null) costKnown = false else cost += LineMath.lineTotal(i.quantity, c)!!
                }
            }
            val returns = dao.countedReturnsBetween(from, to)
            val doneReturns = returns.filter { it.status == SaleStatus.DONE }
            val refunds = LinkedHashMap<String, Double>()
            for (r in doneReturns) if (r.refundAmount > 0.0) refunds[r.refundMethod] = (refunds[r.refundMethod] ?: 0.0) + r.refundAmount
            val counterSales = LineMath.round(done.sumOf { it.grandTotal })
            // "Sales" is one figure everywhere (8 Nov review M48): the khata's sales and the counter's, as the 21:00
            // notice and Sale Insights count them. The day report said only the counter's tickets.
            val salesTotal = LineMath.round(dao.salesTotalBetween(from, to))
            // The day's returns come off the profit as the sales report takes them (22 Oct 2026, the review).
            // Each returned line reversed at what its sold line was counted (BC-262): one figure with the sales report.
            val returned = ReturnedLines.spread(dao, dao.returnedLinesBetween(from, to))
            val returnedMargin = returned.sumOf { it.revenue - (it.cost ?: 0.0) }
            val returnsTotal = LineMath.round(doneReturns.sumOf { it.total })
            // The round-off is no profit here either (BC-2621): the sales report and Insights leave it out, and a rounded ticket all
            // brought back left its round-off standing as the day's profit or loss.
            // The day's close, if one was made for this window's day.
            val close = dao.dayCloseFor(DayCloseMath.dayOf(from))
            return ZReport(
                from = from, to = to, saleCount = done.size, salesTotal = salesTotal,
                byMethod = byMethod.mapValues { LineMath.round(it.value) }, onAccount = LineMath.round(onAccount),
                discounts = LineMath.round(discounts), tax = LineMath.round(tax),
                voidCount = voided.size, voidedTotal = LineMath.round(voided.sumOf { it.grandTotal }),
                returnCount = doneReturns.size, returnsTotal = returnsTotal,
                refundsByMethod = refunds.mapValues { LineMath.round(it.value) },
                khataCashIn = dao.khataCashBetween(false, from - 1, to - 1), khataCashOut = dao.khataCashBetween(true, from - 1, to - 1),
                cashbookIn = dao.cashbookCashBetween(true, from - 1, to - 1), cashbookOut = dao.cashbookCashBetween(false, from - 1, to - 1),
                opening = close?.opening, counted = close?.counted,
                profit = if (costKnown && returned.all { it.cost != null } && done.isNotEmpty()) LineMath.round(counterSales - roundOff - tax - cost - returnedMargin) else null,
                closeExpected = close?.expected?.let { LineMath.round(it) },
                otherCashOut = dao.billsAndStaffCashBetween(from - 1, to - 1),
                counterSales = counterSales,
                closedAt = close?.closedAt
            )
        }
    }

    /**
     * The report as lines of text — the receipt printer, a share, a dialog. Each label says what its figure is
     * (8 Nov 2026, the owner's chat photo): the counter's tickets are not "Sales", the cash in is the whole day's
     * while the drawer is as of the count. [sections] takes a clock that writes the time of the count; without it the
     * drawer's label does not name one.
     */
    fun lines(words: Words, money: (Double) -> String): List<Pair<String, String>> =
        sections(words, money, null).flatMap { it.rows }

    /** The same lines in three blocks: Sales, Money in & out, Drawer (the drawer's block is absent for a day never closed). */
    fun sections(words: Words, money: (Double) -> String, clock: ((Long) -> String)? = null): List<Section> {
        fun m(key: String) = if (key == SaleReturn.ACCOUNT) words.text(W.pos_refund_account) else PaymentMethod.label(words, key)
        val sales = ArrayList<Pair<String, String>>()
        sales += words.text(W.z_counter_tickets) to saleCount.toString()
        byMethod.forEach { (k, v) -> sales += ("  " + m(k)) to money(v) }
        if (onAccount > 0.0) sales += ("  " + words.text(W.pos_to_account)) to money(onAccount)
        if (discounts > 0.0) sales += words.text(W.pos_discount) to money(discounts)
        if (tax > 0.0) sales += words.text(W.pos_tax_total) to money(tax)
        if (voidCount > 0) sales += words.text(W.z_voids, voidCount.toString()) to money(voidedTotal)
        if (returnCount > 0) {
            sales += words.text(W.z_returns, returnCount.toString()) to money(returnsTotal)
            refundsByMethod.forEach { (k, v) -> sales += ("  " + m(k)) to money(v) }
        }
        // A loss carries its minus (25 Oct 2026, the audit: a day's loss printed as a positive profit). The profit is the counter
        // tickets' (D10, by design: [counterSales] less tax and cost), so it is said with the counter's lines, BEFORE the line of
        // every sale (counter + khata); under that line it read as the profit of the khata's sales too (BC-298).
        profit?.let { sales += words.text(W.z_profit) to (if (Money.isNegative(it)) "− " else "") + money(it) }
        sales += words.text(W.z_sales_all) to money(salesTotal)

        val cash = listOf(
            words.text(W.z_cash_in_day) to money(khataCashIn + cashbookIn),
            words.text(W.z_cash_out_day) to money(khataCashOut + cashbookOut + otherCashOut)
        )

        val drawer = ArrayList<Pair<String, String>>()
        opening?.let { drawer += words.text(W.dc_opening) to money(it) }
        // A drawer the books put below zero carries its minus (4 Nov 2026), as the variance does.
        expectedCash?.let {
            val label = if (closedAt != null && clock != null) words.text(W.z_expected_at, clock(closedAt)) else words.text(W.z_expected)
            drawer += label to (if (Money.isNegative(it)) "\u2212 " else "") + money(it)
        }
        counted?.let { drawer += words.text(W.dc_counted) to money(it) }
        // Short or over, said with its sign (the money format drops it).
        // Signs by the money contract (D4, BC-294): a dinar drawer 0.004 short is short, not "even".
        variance?.let { drawer += words.text(W.z_variance) to (if (Money.isNegative(it)) "\u2212 " else if (Money.isPositive(it)) "+ " else "") + money(it) }

        return listOfNotNull(
            Section(words.text(W.z_sales_count), sales),
            Section(words.text(W.z_sec_money), cash),
            if (drawer.isEmpty()) null else Section(words.text(W.z_sec_drawer), drawer)
        )
    }
}
