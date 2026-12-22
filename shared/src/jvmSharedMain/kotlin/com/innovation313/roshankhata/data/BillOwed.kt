package com.innovation313.roshankhata.data

/**
 * Which supplier bill is still owed, and how much of the debt sits on it: ONE rule for the Bills screen's row (the phone's
 * BillAdapter, the computer's BillState), the assistant's bills card (AnswerFacts.bills) and the bell (LedgerAlerts, through
 * CashFlow.items) (D15-03, 15 Dec 2026, formula book D14, F84).
 *
 * A bill keeps no balance of its own: a payment in the khata is tied to no bill. So what the shop owes a supplier is laid over
 * his credit bills NEWEST FIRST (payments clear the oldest bills, so the debt sits on the latest ones), each bill taking at most
 * its own total. A bill the debt does not reach is covered: not unpaid, not due. A bill paid at once (cash, bank, wallet...) is
 * paid and takes none of it.
 *
 * Invented: Rashid Traders owes 1,000 against bills of 10,000 (due yesterday) and 5,000 (due next week). The 1,000 sits on the
 * 5,000 bill (not yet due); the 10,000 bill is covered. The screen, the card and the bell all say: 1 bill unpaid, 0 due.
 *
 * Before (BC-1142, then BC-1144): the screen and the card read every credit bill as owed while the supplier's balance was below
 * nought (both bills owed, one due), and each owed row said the supplier's whole debt; only the bell laid it newest first.
 */
object BillOwed {

    /** A credit bill as the rule needs it: its id (it breaks a tie of one day: the later typed takes the debt first). */
    data class Credit(val id: Long, val partyId: Long, val billDate: Long, val totalAmount: Double)

    /** One bill the debt reached: its place in the list handed to [lay], and how much of the debt sits on it. */
    data class Laid(val index: Int, val amount: Double)

    /**
     * THE RULE. For each supplier (in the order first met in [bills]), [owed] of him is laid over his bills newest first (bill
     * day, then id, both descending; then the list's own order), each taking at most its total, until less than half the shop's
     * coin ([Money]) is left. Returns the bills reached, in the order laid; a bill not in it is covered. A bill reached may take
     * nought or less only when its own total is nought or less.
     */
    fun lay(bills: List<Credit>, owed: (partyId: Long) -> Double): List<Laid> {
        val out = ArrayList<Laid>()
        bills.indices.groupBy { bills[it].partyId }.forEach { (pid, own) ->
            var left = owed(pid)
            val newestFirst = own.sortedWith(compareByDescending<Int> { bills[it].billDate }.thenByDescending { bills[it].id })
            for (i in newestFirst) {
                if (!Money.isPositive(left)) break
                val take = minOf(bills[i].totalAmount, left)
                left -= take
                out += Laid(i, take)
            }
        }
        return out
    }

    /**
     * The Bills screen's list ([KhataDao.observeBills]) by [lay]: bill id to what is still owed on it, for every credit bill the
     * supplier's debt (his balance below nought) reaches. A bill paid at once, or covered, is not in the map.
     */
    fun onList(bills: List<BillSummary>): Map<Long, Double> {
        val credit = bills.filter { !it.isPaidInFull }
        val owedBy = credit.associate { it.partyId to -it.supplierBalance }
        val laid = lay(credit.map { Credit(it.id, it.partyId, it.billDate, it.totalAmount) }) { owedBy[it] ?: 0.0 }
        val out = LinkedHashMap<Long, Double>()
        for (l in laid) if (Money.isPositive(l.amount)) out[credit[l.index].id] = l.amount
        return out
    }

    /** Still owed: some of the debt sits on it ([onBill] is its entry in [onList], null when it has none). */
    fun stillOwed(onBill: Double?): Boolean = onBill != null && Money.isPositive(onBill)

    /** Still owed, and its due day before [endOfToday]. A bill with no due day is never due. */
    fun isDue(onBill: Double?, dueDate: Long?, endOfToday: Long): Boolean =
        stillOwed(onBill) && dueDate != null && dueDate < endOfToday

    /**
     * Past its due day (22 Dec 2026, RK-145): from the day AFTER it. A due day is stored as its first moment, so asking
     * whether it is before now called a bill overdue all through the day it was due. Plans ask the same.
     */
    fun isOverdue(dueDate: Long?, now: Long = System.currentTimeMillis()): Boolean =
        dueDate != null && dueDate < DayMath.startOfDay(now)
}
