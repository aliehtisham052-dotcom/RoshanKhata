package com.innovation313.roshankhata.data

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * A customer's credit limit, one rule (formula book D28, decided 16 Dec 2026, batch F3, on the owner's delegation). Before, the party list's
 * badge said "over the limit" at a balance exactly equal to the limit (balance >= limit), while the assistant's limit card said room 0.00 and no
 * excess, and the counter asked for a manager's PIN only past the limit by more than half a coin. Invented: Noor Bibi, limit 600.00, owes 600.00:
 * the list said over, the card said room 0.00.
 *
 * Now: a limit is set when it is more than half a coin ([of]); a balance more than half a coin beyond it is [State.OVER]; within half a coin of
 * it is [State.AT] ("at the limit", not over); from [NEAR_SHARE] of it up is [State.NEAR]. The phone's party list badge, the assistant's account
 * and limit cards (phone and computer), the entry form's warning (phone and computer) and the counter's PIN ([CounterDraft.creditOver]) all
 * read [state] / [isOver].
 */
object CreditLimit {

    /** From this share of the limit the party list says "near the limit". */
    const val NEAR_SHARE = 0.9

    enum class State { NONE, UNDER, NEAR, AT, OVER }

    /** The limit when one is set (more than half a coin), else null. */
    fun of(limit: Double?): Double? = limit?.takeIf { it.isFinite() && it > Money.halfCoin }

    /** Where [balance] (what the customer owes, positive) stands against [limit]. */
    fun state(balance: Double, limit: Double?): State {
        val l = of(limit) ?: return State.NONE
        val past = balance - l
        return when {
            past > Money.halfCoin -> State.OVER
            past >= -Money.halfCoin -> State.AT
            balance >= l * NEAR_SHARE -> State.NEAR
            else -> State.UNDER
        }
    }

    /** Over the limit: more than half a coin beyond it. At the limit is not over. */
    fun isOver(balance: Double, limit: Double?): Boolean = state(balance, limit) == State.OVER

    /**
     * Whether an entry is asked about (a manager's PIN for a cashier) before it is written: it [adds] to what he owes and leaves him over
     * ([after]). Also when he was over already (R2a-13, BC-3111, decided 23 Dec 2026): 50,000 more for a man at 10,500 of 10,000 went
     * through unasked on the khata, while the counter asks ([CounterDraft.creditOver]).
     */
    fun asks(adds: Double, after: Double, limit: Double?): Boolean = Money.isPositive(adds) && isOver(after, limit)

    /**
     * How much of the limit [balance] uses, in percent, two decimals half up, worked in decimals (BC-1370: the account card printed the raw
     * quotient, "36.66833333333333%"). Nought when he owes nothing (or is owed). The figure never contradicts [state]: 100.00 only at the limit,
     * so a balance just under it reads 99.99 and one just over it 100.01 (two decimals alone would say 100.00 for 2,999.85 of 3,000.00, with
     * 0.15 of room left). Null when no limit is set.
     */
    fun usedPercent(balance: Double, limit: Double?): Double? {
        val l = of(limit) ?: return null
        if (!Money.isPositive(balance)) return 0.0
        val p = BigDecimal.valueOf(balance).multiply(BigDecimal(100)).divide(BigDecimal.valueOf(l), 2, RoundingMode.HALF_UP).toDouble()
        return when (state(balance, l)) {
            State.AT -> 100.0
            State.OVER -> if (p <= 100.0) 100.01 else p
            else -> if (p >= 100.0) 99.99 else p
        }
    }
}
