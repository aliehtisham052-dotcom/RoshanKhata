package com.innovation313.roshankhata.data

/**
 * What saving an entry does to a customer's balance: one rule for the credit-limit question and the balance shown before
 * Save, on the phone and the computer (22 Dec 2026, RK-081). A cash sale with "Paid in cash now" ticked is written with
 * its own "I got" for the same money, so it adds nothing; the phone warned and previewed as if the sale were on credit.
 */
object EntryEffect {
    /** The change in what the party owes: plus for "I gave", minus for "I got", nothing for a cash sale paid now. */
    fun onBalance(amount: Double, isGiven: Boolean, paidNow: Boolean, rateType: String?): Double = when {
        isGiven && paidNow && rateType == RateType.CASH -> 0.0
        isGiven -> amount
        else -> -amount
    }
}
