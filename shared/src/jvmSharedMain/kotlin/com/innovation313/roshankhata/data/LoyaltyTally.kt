package com.innovation313.roshankhata.data

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * One loyalty row as the points cards read it ([KhataDao.pointMovesBetween]): who, the signed points, and whether a RETURN wrote it (a return of the
 * same ticket bears the row's note: the return's own number, [KhataDao.postReturn]).
 */
data class PointMove(val partyId: Long, val points: Double, val byReturn: Boolean)

/**
 * What a customer's points rows say, kind by kind (BC-1271, 15 Dec 2026, batch F1). A row is one signed number with no kind of its own; two
 * different events share each sign:
 *
 *  - a ticket's rows: + earned on it, − spent on it (paid with points);
 *  - a return's rows: − the earned points it TAKES BACK, + the spent points it GIVES BACK.
 *
 * Before, every negative row read as "spent" and every positive row as "earned": Hamid earned 20.00 on 1,000.00, returned the whole ticket, and
 * the card said "Spent 20.00" though he never spent a point. Now a return's rows are told as taken back and given back. The balance is the same
 * either way: earned − spent − taken back + given back. Sums are exact to two places (each row's points as written, added as decimals).
 * No schema change: the kind is read from the row's note ([PointMove.byReturn]).
 */
object LoyaltyTally {

    data class Tally(
        val partyId: Long, val earned: Double, val spent: Double, val takenBack: Double, val givenBack: Double, val rows: Int
    ) {
        /** What these rows add to: earned − spent − taken back + given back. */
        val net: Double get() = sum(listOf(earned, -spent, -takenBack, givenBack))
    }

    /** The exact decimal sum of [values], to two places, half up. */
    fun sum(values: List<Double>): Double =
        values.fold(BigDecimal.ZERO) { a, v -> a.add(BigDecimal.valueOf(v)) }.setScale(2, RoundingMode.HALF_UP).toDouble()

    /** One customer's rows, told by kind; all noughts when he has none. */
    fun ofOne(partyId: Long, rows: List<PointMove>): Tally = tally(partyId, rows.filter { it.partyId == partyId })

    private fun tally(partyId: Long, mine: List<PointMove>): Tally {
        fun part(byReturn: Boolean, positive: Boolean) =
            sum(mine.filter { it.byReturn == byReturn && (if (positive) it.points > 0.0 else it.points < 0.0) }.map { kotlin.math.abs(it.points) })
        return Tally(partyId, earned = part(false, true), spent = part(false, false), takenBack = part(true, false), givenBack = part(true, true), rows = mine.size)
    }

    /**
     * Rows grouped by customer, most earned first (then the most rows, then the lowest id, so the order never shifts between two reads). A customer
     * whose rows add to nothing of any kind is left out.
     */
    fun of(rows: List<PointMove>): List<Tally> =
        rows.groupBy { it.partyId }.map { (id, mine) -> tally(id, mine) }
            .filter { it.earned > 0.0 || it.spent > 0.0 || it.takenBack > 0.0 || it.givenBack > 0.0 }
            .sortedWith(compareByDescending<Tally> { it.earned }.thenByDescending { it.rows }.thenBy { it.partyId })
}
