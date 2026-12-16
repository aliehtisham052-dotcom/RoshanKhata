package com.innovation313.roshankhata.data

/**
 * A cashier's sales, one rule (BC-1371, 16 Dec 2026, batch F3). What one person sold over a span is the counter's finished tickets he rang up
 * ([KhataDao.salesByCashierBetween]: done, not deleted, not of a customer in the Recycle Bin) AND the khata sales he wrote that no finished
 * ticket stands for ([KhataSales.rowsBetween], the rows the Sales report reads: an "I gave" to a customer that is not a loan, not a return's
 * refund and not an opening balance), each khata sale once. Before, the assistant's "Sales by cashier" card read the tickets alone while the
 * Sales report's cashier rows and Sales today also counted the khata sales: Sana's walk-in ticket of 570.75 and her khata sale of 1,200.00 for
 * Ali Raza were 1,770.75 on the report and in Sales today, and 570.75 on the card.
 *
 * Who a sale is: [key], the name written on it, trimmed; a sale with no name (or a blank one) is the owner's. The report's cashier rows
 * ([SalesReport.byCashier]) group by the same key, and the card ([SalesReport.cashierTotals], read by AnswerCounterFacts.byCashier) merges
 * by it, so the two name the same people with the same sales, on the phone and the computer alike.
 */
object CashierSales {

    /** Who a sale is by: the name written on it, trimmed; "" for the owner (no name, or a blank one). */
    fun key(createdBy: String?): String = createdBy?.trim().orEmpty()

    /**
     * The counter's [tickets] by cashier and the [khata] sales (who wrote each and its amount, one pair per sale) as one list: each person's
     * count of sales and their total to the coin ([Money.round], the shop's own decimals, once per person), the most first, then by name
     * (the owner, "", first among equals). The owner's row has a null [CashierTotal.cashier].
     */
    fun merge(tickets: List<CashierTotal>, khata: List<Pair<String?, Double>>): List<CashierTotal> {
        val count = LinkedHashMap<String, Int>()
        val sum = LinkedHashMap<String, Double>()
        for (t in tickets) {
            val k = key(t.cashier)
            count[k] = (count[k] ?: 0) + t.tickets
            sum[k] = (sum[k] ?: 0.0) + t.total
        }
        for ((who, amount) in khata) {
            val k = key(who)
            count[k] = (count[k] ?: 0) + 1
            sum[k] = (sum[k] ?: 0.0) + amount
        }
        return count.keys.map { k -> CashierTotal(k.ifEmpty { null }, count.getValue(k), Money.round(sum.getValue(k))) }
            .sortedWith(compareByDescending<CashierTotal> { it.total }.thenBy { it.cashier.orEmpty() })
    }
}
