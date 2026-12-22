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

    /**
     * The phone that belongs to the customer picked by [name]: his own, or blank when he has none, and blank too when
     * two people share the name and their numbers differ, since the list cannot say which of them was meant.
     */
    fun phoneOf(name: String, parties: List<PartyNameAndPhone>): String {
        val phones = parties.filter { it.name == name }.map { it.phone.orEmpty().trim() }
        return if (phones.distinctBy { p -> p.filter(Char::isDigit) }.size == 1) phones.first() else ""
    }

    /**
     * Whether the phone in the box stays when [picked] is chosen. Only a number the owner typed by hand stays, and
     * only when it was typed for nobody yet or for this same customer. [typedFor] is the name that stood in the
     * customer box as he typed it; null means the number was filled in by the app.
     */
    fun keepsTypedPhone(phone: String, typedFor: String?, picked: String): Boolean =
        phone.isNotBlank() && typedFor != null && (typedFor.isBlank() || typedFor.trim().equals(picked.trim(), ignoreCase = true))

    /** A charge's name: the one typed, or [standIn] for an amount typed without a name (it used to be dropped). */
    fun chargeLabel(typed: String, amount: Double?, standIn: String): String? =
        typed.trim().ifEmpty { if (amount != null && amount != 0.0) standIn else null }

    /** Due on an earlier day than the bill's own; the same day is allowed, whatever the hour. */
    fun dueBeforeBill(due: Long?, bill: Long): Boolean = due != null && DayMath.dayNumber(due) < DayMath.dayNumber(bill)

    /** A tap this soon after the step changed was the second half of a double tap, not a tap on the new step. */
    const val STEP_TAP_MS = 500L

    fun tapTooSoon(now: Long, stepShownAt: Long): Boolean = now - stepShownAt in 0 until STEP_TAP_MS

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
