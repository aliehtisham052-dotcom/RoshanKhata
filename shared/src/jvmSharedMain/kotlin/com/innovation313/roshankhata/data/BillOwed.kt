package com.innovation313.roshankhata.data

/**
 * Which supplier bill is still owed (BC-1142, 15 Dec 2026). A bill keeps no balance of its own: a payment in the khata is
 * tied to no bill, so the Bills screen's row (the phone's BillAdapter, the computer's BillState) reads the supplier's live
 * balance. A bill paid at once (cash, bank, wallet...) is paid; a credit bill is owed while the supplier's balance is below
 * nought, and Settled once it is not. Hudhud's bills card read `isPaidInFull` alone, which only says "paid at once", so every
 * credit bill ever written stayed unpaid on the card (and due once its day had passed) after the supplier was paid in full.
 * One rule now, the screen's. The bell lays the balance on the bills newest first (CashFlow.items; formula book D14).
 */
object BillOwed {

    /** A bill still owed: not paid at once, and its supplier's balance below nought by half the shop's coin ([Money]). */
    fun stillOwed(paidAtOnce: Boolean, supplierBalance: Double): Boolean = !paidAtOnce && Money.isNegative(supplierBalance)

    /** Still owed, and its due day before [endOfToday]. A bill with no due day is never due. */
    fun isDue(paidAtOnce: Boolean, supplierBalance: Double, dueDate: Long?, endOfToday: Long): Boolean =
        stillOwed(paidAtOnce, supplierBalance) && dueDate != null && dueDate < endOfToday
}
