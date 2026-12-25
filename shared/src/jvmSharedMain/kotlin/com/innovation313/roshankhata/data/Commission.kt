package com.innovation313.roshankhata.data

/**
 * What a worker earns on what he sells (schema 47): a percent of each counter ticket he sold ([Sale.soldBy]), at the percent
 * of that day ([Sale.commissionPercent]). Worked out from the tickets every time, never written down, so a voided ticket earns
 * nothing without anyone correcting it.
 *
 * THE BASE is the goods' money after every discount, before the tax added on top: tax is the government's, not a sale.
 * Example: 1,200 of goods, 100 off, 18% tax on top, 2% commission: 22.00, not 25.96.
 *
 * A RETURN takes its share back in the month the goods came back, not in the month of the sale: a month already paid keeps
 * the figure on its slip.
 */
object Commission {
    /** A done ticket somebody earns on. */
    data class Ticket(val staffId: Long, val percent: Double, val subtotal: Double, val discount: Double, val grandTotal: Double)

    /** Goods back off such a ticket: [back] of its [Ticket.grandTotal], [earlier] of it having come back earlier. */
    data class Back(val staffId: Long, val percent: Double, val subtotal: Double, val discount: Double, val grandTotal: Double, val back: Double, val earlier: Double = 0.0)

    fun base(subtotal: Double, discount: Double): Double = LineMath.round((subtotal - discount).coerceAtLeast(0.0))

    fun of(t: Ticket): Double = Money.percentOf(base(t.subtotal, t.discount), t.percent)

    /**
     * The part of a ticket's commission these returned goods take back. Taken as what all the returns so far take less what the
     * earlier ones took, so a ticket that came back in three parts leaves nothing earned on it, not a stray coin.
     */
    fun of(b: Back): Double {
        if (b.grandTotal <= 0.0) return 0.0
        val whole = of(Ticket(b.staffId, b.percent, b.subtotal, b.discount, b.grandTotal))
        fun upTo(back: Double) = if (back >= b.grandTotal || Money.same(back, b.grandTotal)) whole else LineMath.round(whole * (back / b.grandTotal).coerceAtLeast(0.0))
        return LineMath.round(upTo(b.earlier + b.back) - upTo(b.earlier))
    }

    /** Each worker's commission: his tickets less what came back off them. */
    fun sum(tickets: List<Ticket>, backs: List<Back>): Map<Long, Double> {
        val out = HashMap<Long, Double>()
        for (t in tickets) out[t.staffId] = LineMath.round((out[t.staffId] ?: 0.0) + of(t))
        for (b in backs) out[b.staffId] = LineMath.round((out[b.staffId] ?: 0.0) - of(b))
        return out
    }

    /** Every worker's commission over [from, to): the pay slip's month. */
    suspend fun between(dao: KhataDao, from: Long, to: Long): Map<Long, Double> =
        sum(dao.commissionTickets(from, to), dao.commissionBacks(from, to))

    /** The most a percent may be; past it the box holds an amount, not a percent. */
    const val MAX_PERCENT = 100.0

    /** [percent] as it is kept: none for nothing. */
    fun kept(percent: Double?): Double? = percent?.takeIf { it > 0.0 && it <= MAX_PERCENT }
}
