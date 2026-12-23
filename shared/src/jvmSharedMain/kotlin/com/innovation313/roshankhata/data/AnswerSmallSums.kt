package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.AnswerCard.Mood
import com.innovation313.roshankhata.data.AnswerCard.Row
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.words.W

/**
 * The cards of [HudhudSmallSums] (22 Dec 2026): read-only, each from a figure the app already keeps, each behind REPORTS as the ask it
 * narrows is. A figure that cannot be worked out is said so, never guessed.
 */
internal object AnswerSmallSums {

    private const val TOP = 5

    private fun heading(c: AnswerEnv, title: String, w: VoiceQuestion.Window) = c.getString(title) dot c.getString(AnswerBook.windowWord(w))

    /**
     * What the cashbook's expenses went on over [window] (this month when none was said), the biggest first: F17's cashbook half by its own
     * category sums, so the rows and "the rest" add up to the figure. The staff's pay is not in it, and the card says so.
     */
    suspend fun expenses(c: AnswerEnv, dao: KhataDao, window: VoiceQuestion.Window?, kind: String? = null): AnswerCard {
        val w = window ?: VoiceQuestion.Window.THIS_MONTH
        val label = heading(c, W.hudhud_t_spent, w)
        if (!AnswerFacts.reports()) return AnswerFacts.ownerOnly(c, label)
        val (from, to) = MonthWindow.done(w, c.now())
        // The query is (from, to]: shifted by one it reads [from, to), as Profit and the "why" of the expenses do.
        val parts = dao.cashbookExpensesByCategoryBetween(from - 1, to - 1).filter { Money.isPositive(it.total) }.sortedByDescending { it.total }
        val open = ScreenId.CASHBOOK
        if (parts.isEmpty()) return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_spent_none)), open = open)
        // One kind asked ("bijli ka kharch", H-04): the rows whose category says it, by any of its names; none so named is said, never a nought.
        val names = kind?.let { HudhudSmallSums.kindWords(it) }
        val own = if (names == null) emptyList() else parts.filter { p -> VoiceQuestion.saysAny(VoiceQuestion.normalise(p.name), names) }
        if (own.isNotEmpty()) return AnswerCard(Mood.CALM, label = label dot own.first().name, figure = AnswerBook.money(own.sumOf { it.total }),
            lines = listOf(c.getString(W.hudhud_spent_kind), c.getString(W.hudhud_spent_note)),
            rows = if (own.size > 1) own.map { Row(0, it.name, AnswerBook.money(it.total), null, open = open) } else emptyList(), open = open, money = true)
        fun name(k: String) = if (k == CashCategory.RETURN) c.getString(W.cash_category_return) else k.ifBlank { c.getString(W.hudhud_l_money_out) }
        val shown = parts.take(TOP)
        val rest = parts.drop(TOP).sumOf { it.total }
        return AnswerCard(Mood.CALM, label = label, figure = AnswerBook.money(parts.sumOf { it.total }),
            lines = listOfNotNull(kind?.let { c.getString(W.hudhud_spent_kind_none) }, c.getString(W.hudhud_spent_most, name(shown.first().name), AnswerBook.money(shown.first().total)), c.getString(W.hudhud_spent_note)),
            rows = shown.map { Row(0, name(it.name), AnswerBook.money(it.total), null, open = open) } +
                (if (Money.isPositive(rest)) listOf(Row(0, c.getString(W.hudhud_spent_rest), AnswerBook.money(rest), null, open = open)) else emptyList()),
            open = open, money = true)
    }

    /** The average sale of [window] (today when none was said): F07's sales over F08's count of the same rows. */
    suspend fun average(c: AnswerEnv, dao: KhataDao, window: VoiceQuestion.Window?): AnswerCard {
        val w = window ?: VoiceQuestion.Window.TODAY
        val label = heading(c, W.hudhud_t_average, w)
        if (!AnswerFacts.reports()) return AnswerFacts.ownerOnly(c, label)
        val (from, to) = MonthWindow.done(w, c.now())
        val open = ScreenId.INSIGHTS
        val count = dao.salesCountBetween(from, to)
        if (count <= 0) return AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(W.hudhud_top_goods_none)), open = open)
        val total = dao.salesTotalBetween(from, to)
        return AnswerCard(Mood.CALM, label = label, figure = AnswerBook.money(LineMath.round(total / count)),
            lines = listOf(c.getString(W.hudhud_average_from, AnswerBook.money(total), count.toString())), open = open, money = true)
    }

    /**
     * What one unit of a product leaves: its cash price less its cost (the cost card's own cost: the product's, else the shelf's), as a
     * margin (F66) with the profit in money. No cost or no price: said so, no figure. Several products of one name: chosen first.
     */
    suspend fun margin(c: AnswerEnv, dao: KhataDao, ids: List<Long>): AnswerCard {
        val found = dao.productsOnce().filter { it.id in ids.toSet() }
        if (found.isEmpty()) return AnswerBook.unknown(c)
        val open = ScreenId.PRODUCTS
        if (found.size > 1) return AnswerCard(Mood.CALM, label = c.getString(W.hudhud_pick_party),
            rows = found.map { Row(0, it.name, "", it.company, open = open, ask = Hudhud.Ask.Goods(listOf(it.id), Hudhud.GoodsFacet.COST, margin = true)) },
            quiet = true, choice = true)
        val p = found.single()
        val label = p.name dot c.getString(W.hudhud_kn_k201_title)
        if (!AnswerFacts.reports()) return AnswerFacts.ownerOnly(c, label)
        val cost = p.costPrice ?: Valuation.compute(dao).rows.firstOrNull { it.productId == p.id }?.cost
        val sale = p.salePrice
        fun without(why: String) = AnswerCard(Mood.CALM, label = label, lines = listOf(c.getString(why)), open = open)
        if (cost == null || !Money.isPositive(cost)) return without(W.hudhud_cost_none)
        if (sale == null || !Money.isPositive(sale)) return without(W.hudhud_price_none)
        val margin = PriceMath.marginPercent(cost, sale) ?: return without(W.hudhud_kn_no_figure)
        val profit = PriceMath.profit(cost, sale) ?: return without(W.hudhud_kn_no_figure)
        return AnswerCard(if (profit < 0) Mood.CARE else Mood.CALM, label = label, figure = AnswerKnowledge.percent(margin),
            lines = listOf(c.getString(W.hudhud_margin_each, AnswerBook.money(profit)),
                c.getString(W.hudhud_kn_cost_sale, AnswerBook.money(cost), AnswerBook.money(sale))),
            open = open, money = true)
    }
}
