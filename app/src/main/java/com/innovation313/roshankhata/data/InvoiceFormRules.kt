package com.innovation313.roshankhata.data

/**
 * The invoice editor's own rules, with no Android in them so a plain test can hold each one (22 Dec 2026, the phone
 * audit): what a half-typed line lacks, whose phone stands beside a picked customer, the name of a charge typed
 * without one, a due date before the bill's, and which design is drawn next.
 */
object InvoiceFormRules {

    /** The box a half-typed line still wants. */
    enum class Missing { NAME, QUANTITY, RATE }

    /**
     * What a line lacks, or null when it is complete or wholly blank (a blank line is ignored, as it always was).
     * [rateTyped] is looked at only where prices are printed: a challan hides the box.
     */
    fun missing(
        name: String, qtyTyped: String, qty: Double?, unit: String, rateTyped: String, rate: Double?, prices: Boolean
    ): Missing? {
        val typed = listOf(name, qtyTyped, unit, if (prices) rateTyped else "").any { it.isNotBlank() }
        return when {
            !typed -> null
            name.isBlank() -> Missing.NAME
            qty == null || qty <= 0 -> Missing.QUANTITY
            prices && (rate == null || rate < 0) -> Missing.RATE
            else -> null
        }
    }

    /** The phone of the account picked ([PartyPick], by its id, so of two men with one name it is his), or blank. */
    fun phoneOf(picked: PartyPick.Found): String = (picked as? PartyPick.Found.One)?.party?.phone.orEmpty().trim()

    /** The phone box once [picked] is chosen: a number the owner typed by hand stays; the app's own goes with its customer. */
    fun phoneAfterPick(inBox: String, byHand: Boolean, picked: PartyPick.Found): String =
        if (byHand && inBox.isNotBlank()) inBox else phoneOf(picked)

    /** A charge's name: the one typed, or [standIn] for an amount typed without a name (it used to be dropped). */
    fun chargeLabel(typed: String, amount: Double?, standIn: String): String? =
        typed.trim().ifEmpty { if (amount != null && amount != 0.0) standIn else null }

    /** Due on an earlier day than the bill's own; the same day is allowed, whatever the hour. */
    fun dueBeforeBill(due: Long?, bill: Long): Boolean = due != null && DayMath.dayNumber(due) < DayMath.dayNumber(bill)

    /**
     * A tap this soon after the step changed was the second half of a double tap, not a tap on the new step. [tapTooSoon]'s
     * stepShownAt is 0 while no step has changed yet: then no tap is too soon, however young the clock.
     */
    const val STEP_TAP_MS = 500L

    fun tapTooSoon(now: Long, stepShownAt: Long): Boolean =
        stepShownAt > 0 && now - stepShownAt in 0 until STEP_TAP_MS

    /**
     * The design to draw next: the page showing, then the pages either side of it (kept full-size), then the small
     * pictures of the rest one by one; null when nothing is left. [full] and [small] hold what is drawn already.
     */
    fun nextDesign(current: Int, count: Int, full: Set<Int>, small: Set<Int>): Int? =
        listOf(current, current + 1, current - 1).firstOrNull { it in 0 until count && it !in full }
            ?: (0 until count).firstOrNull { it !in small }

    /** Whether [index] is a page kept full-size while [current] shows. */
    fun keptFull(index: Int, current: Int): Boolean = index in current - 1..current + 1
}
