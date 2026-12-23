package com.innovation313.roshankhata.data

import java.util.TimeZone

/** One ledger line, as much of it as the payment habit needs. Read by Room. */
data class LedgerPoint(
    val partyId: Long,
    val timestamp: Long,
    val amount: Double,
    val isGiven: Boolean,
    /** The entry's id and the other half of its cash sale, ticket payment or refund (3 Nov 2026 audit, M26). */
    val id: Long = 0,
    val pairedEntryId: Long? = null,
    /** A loan of goodwill, never judged as trade credit (3 Nov 2026 audit, M34). */
    val isQarzeHasna: Boolean = false,
    /**
     * An opening balance ([EntryKind.OPENING], schema 45, 16 Nov 2026): money owed from before the book. It is debt — in the balance
     * and in what has waited longest — but no sale and no payment: its day is the day it was brought in, so it says nothing of how
     * fast this customer pays. The Payment Radar's pace and the shop's normal leave it out, and so do the payment days of the rhythm.
     */
    val isOpening: Boolean = false,
    /**
     * Goods bought from him on a supplier's bill (B-08, 23 Dec 2026): they lower what he owes, but no money came from him that day, so it is
     * no payment day of his rhythm, keeps no promise, and says nothing of how fast he pays.
     */
    val isBill: Boolean = false
)

/**
 * "Aslam usually pays every month — it has been seven weeks."
 *
 * The Follow-up screen ranked debtors by how long their account had been
 * quiet, against one fixed 30-day line. But customers differ: a farmer who
 * settles after every harvest is not late at 60 days, and a shop that pays
 * weekly IS late at 20. This reads each customer's own rhythm from the
 * ledger and says when they have fallen behind it — on the phone, from the
 * owner's own entries, nothing sent anywhere (1 Oct).
 *
 * Plain arithmetic, not a model, so it runs on every phone and its answer
 * can be checked by hand:
 *
 *  - Payment days: the distinct days the customer paid (an I-Got entry).
 *    Two entries on one day are one payment, or a split payment would teach
 *    the habit "every 0 days".
 *  - Habit: the MEDIAN gap between those days. Median, not average, so one
 *    long gap (an illness, a bad season) does not redefine the customer.
 *    Only with at least [MIN_PAYMENT_DAYS] payment days; fewer is not a
 *    habit and nothing is shown.
 *  - Waiting: days since the LATER of the last payment and the start of the
 *    current debt. Someone who cleared their account in March and took new
 *    credit two days ago has waited two days, not since March.
 *  - Late: waiting beyond half again the habit, AND by at least
 *    [MIN_DAYS_OVER] days, so a weekly payer is not flagged for a day or two.
 */
object PaymentHabit {

    data class Habit(
        /** The customer's usual days between payments. */
        val typicalDays: Int,
        /** Days waited so far on the current debt. */
        val waitingDays: Int,
        val isLate: Boolean
    )

    const val MIN_PAYMENT_DAYS = 3
    const val LATE_FACTOR = 1.5
    const val MIN_DAYS_OVER = 7


    /**
     * Every party's habit, for parties that owe and have enough history.
     * [points] in any order; they are grouped and sorted here.
     */
    fun forAll(
        points: List<LedgerPoint>,
        now: Long = System.currentTimeMillis(),
        tz: TimeZone = TimeZone.getDefault()
    ): Map<Long, Habit> {
        val out = HashMap<Long, Habit>()
        for ((partyId, lines) in points.groupBy { it.partyId }) {
            // A paid-now sale's or a ticket's own payment is not a payment of the debt (3 Nov 2026 audit, M26):
            // netted first, loans (Qarz-e-Hasna) left out, exactly as the Payment Radar reads them, so the two never disagree
            // on who is late (8 Nov review M51).
            of(PaymentRadar.settled(lines), now, tz)?.let { out[partyId] = it }
        }
        return out
    }

    /** One party's habit, or null when they owe nothing or have too little history. */
    fun of(
        lines: List<LedgerPoint>,
        now: Long = System.currentTimeMillis(),
        tz: TimeZone = TimeZone.getDefault()
    ): Habit? {
        var balance = 0.0
        var debtStart: Long? = null
        val paymentDays = sortedSetOf<Long>()

        for (p in lines.sortedBy { it.timestamp }) {
            val before = balance
            balance += if (p.isGiven) p.amount else -p.amount
            // An opening balance the customer had paid ahead (an advance brought in) is no payment day of his rhythm.
            if (!p.isGiven && !p.isOpening && !p.isBill) paymentDays += DayMath.dayNumber(p.timestamp, tz)
            when {
                !Money.isPositive(balance) -> debtStart = null
                !Money.isPositive(before) -> debtStart = p.timestamp
            }
        }

        val start = debtStart ?: return null           // owes nothing
        if (paymentDays.size < MIN_PAYMENT_DAYS) return null

        val days = paymentDays.toList()
        val typical = median(days.zipWithNext { a, b -> (b - a).toInt() }).coerceAtLeast(1)

        val from = maxOf(days.last(), DayMath.dayNumber(start, tz))
        val waiting = (DayMath.dayNumber(now, tz) - from).toInt().coerceAtLeast(0)
        val late = waiting > typical * LATE_FACTOR && waiting - typical >= MIN_DAYS_OVER

        return Habit(typical, waiting, late)
    }

    private fun median(values: List<Int>): Int = Median.of(values)
}
