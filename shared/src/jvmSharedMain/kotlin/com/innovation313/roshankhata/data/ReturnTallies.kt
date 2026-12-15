package com.innovation313.roshankhata.data

import java.math.BigDecimal
import java.util.Locale

/**
 * One spelling of a return's reason over a span, counted in SQL with no row limit (BC-1313, 15 Dec 2026, batch F2): how many finished returns
 * gave it, what they were worth, and the newest of them (so the spellings can be met newest first, as the card always met them).
 */
data class ReasonCount(val reason: String, val n: Int, val worth: Double, val newestAt: Long, val newestId: Long)

/** One way the money went back over a span, counted in SQL with no row limit (BC-1313): how many returns, their worth, what was handed back. */
data class WayCount(val refundMethod: String, val n: Int, val worth: Double, val refunded: Double)

/** How many documents of one kind and what they came to, counted in SQL with no row limit (BC-1313: the voided card's two figures). */
data class DocCount(val n: Int, val worth: Double)


/**
 * The returns cards' tallies (BC-1312 and BC-1313, 15 Dec 2026, batch F2).
 *
 * The goods' worth (BC-1312): a return's total is rounded once to the shop's coin and the return that brings the last of a ticket back takes the
 * remainder ([ReturnMath.totalFor]); the goods card priced each line as quantity x the stored paid rate, unrounded, so two single-bag returns of
 * a 3 x 100.00 less 20.00 ticket were 93.33 + 93.33 = 186.66 on the returns card and 186.67 on the goods card. Now each line is worth its own
 * quantity x rate rounded to the coin, and the last line of a return (by its place on the return) takes what is left of the return's total, so
 * the lines of every return add to its total exactly and the goods card adds to the returns card.
 *
 * The reasons (BC-1313): counted in SQL by spelling ([KhataDao.returnReasonsBetween]); the spellings are joined here by the card's own rule
 * (trimmed, case folded, inner spaces closed; the spelling shown is the newest met; the commonest first, then the biggest worth), the same
 * result as [HudhudCounter.tallyReasons] over the returns one by one (ReturnTalliesTest holds the two equal).
 */
object ReturnTallies {

    /**
     * One returned line as the goods card prices it: its place on its return, its own total ([SaleReturnItem.lineTotal]'s rule, quantity x the paid rate
     * rounded to the coin, made by [ReturnGoodsLine.priced]) and the return's own total. A plain type, so the rule is tested without the database.
     */
    data class Priced(
        val returnId: Long, val lineId: Long, val lineNo: Int, val name: String, val unit: String?, val quantity: Double, val lineTotal: Double,
        val returnTotal: Double
    )

    /**
     * The goods card's lines: each line worth its own total, and the last line of a return (by its place, then its id) what is left of the return's
     * total, so a return's lines add to its total exactly. Rounded by [Money.round], the rule [LineMath.round] is.
     */
    fun goods(lines: List<Priced>): List<HudhudCounter.GoodsLine> {
        val out = ArrayList<HudhudCounter.GoodsLine>(lines.size)
        for ((_, ofOne) in lines.groupBy { it.returnId }) {
            val ordered = ofOne.sortedWith(compareBy<Priced>({ it.lineNo }, { it.lineId }))
            var before = BigDecimal.ZERO
            ordered.forEachIndexed { i, l ->
                val worth = if (i < ordered.lastIndex) Money.round(l.lineTotal)
                else Money.round(BigDecimal.valueOf(l.returnTotal).subtract(before).toDouble())
                before = before.add(BigDecimal.valueOf(worth))
                out += HudhudCounter.GoodsLine(l.name, l.unit, l.quantity, worth)
            }
        }
        return out
    }

    /** The key two spellings of one reason share: trimmed, inner spaces closed, case folded (the card's own rule). */
    private fun key(reason: String): String = shown(reason).lowercase(Locale.ROOT)

    private fun shown(reason: String): String = reason.trim().replace(Regex("\\s+"), " ")

    /** The reasons card's tally from the SQL counts: spellings joined, the newest spelling shown, the commonest first, then the biggest worth. */
    fun reasons(counts: List<ReasonCount>): List<HudhudCounter.ReasonTally> {
        val newestFirst = counts.sortedWith(compareByDescending<ReasonCount> { it.newestAt }.thenByDescending { it.newestId })
        val groups = LinkedHashMap<String, MutableList<ReasonCount>>()
        for (c in newestFirst) groups.getOrPut(key(c.reason)) { ArrayList() }.add(c)
        return groups.values.map { g ->
            HudhudCounter.ReasonTally(shown(g.first().reason), g.sumOf { it.n }, g.fold(BigDecimal.ZERO) { s, c -> s.add(BigDecimal.valueOf(c.worth)) }.toDouble())
        }.sortedWith(compareByDescending<HudhudCounter.ReasonTally> { it.count }.thenByDescending { it.worth })
    }

    /** The ways card's rows: the most handed back first, then the most returns, then the way's own key (a fixed order whatever SQL gives). */
    fun ways(counts: List<WayCount>): List<WayCount> =
        counts.sortedWith(compareByDescending<WayCount> { it.refunded }.thenByDescending { it.n }.thenBy { it.refundMethod })
}
