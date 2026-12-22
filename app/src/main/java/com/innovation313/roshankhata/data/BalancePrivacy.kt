package com.innovation313.roshankhata.data

import android.content.Context

/**
 * Hiding the net balance.
 *
 * The number at the top of the home screen is the single most revealing thing
 * in this app: what the whole business is worth, in one figure, legible from
 * across a counter. A shopkeeper's phone sits face-up while customers lean over
 * it. Nobody needs to be able to read that.
 *
 * Per-customer balances stay visible, because the owner needs them open on the
 * screen while they work — and a customer glancing at their OWN balance is not
 * a problem. The total is different: it is nobody's business but the owner's.
 *
 * The choice persists. A privacy setting that resets every time the app opens
 * is not a privacy setting; it is a chore, and it will be abandoned.
 */
object BalancePrivacy {

    private const val PREFS = "balance_privacy"
    private const val KEY_HIDDEN = "net_balance_hidden"

    /** The mask. Wide enough to give nothing away about the magnitude. */
    const val MASK = "\u2022 \u2022 \u2022 \u2022 \u2022 \u2022"

    /** The mask where three figures share a row (the cashbook's head). */
    const val MASK_SHORT = "\u2022 \u2022 \u2022"

    /** A manager's or the owner's PIN showed the shop's totals to the cashier once; ends as the screen is left. */
    @Volatile private var lent = false

    /**
     * The shop's totals (Home's net, the khata's two halves, the cashbook's sums and what the drawer should hold) may be
     * read: not by a cashier or on a locked counter (H4-13, the owner's yes 22 Dec 2026), unless a PIN showed them just now.
     */
    fun figuresOpen(): Boolean = Access.can(Access.Permission.REPORTS) || lent

    fun lend() { lent = true }

    fun takeBack() { lent = false }

    /** The shop's totals hidden: by the owner's eye, or because whoever is signed in may not read them. */
    fun totalsHidden(context: Context): Boolean = if (Access.can(Access.Permission.REPORTS)) isHidden(context) else !lent

    /** The owner's eye alone. */
    fun isHidden(context: Context): Boolean =
        (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            // Hidden until the owner opens it (7 Oct, the owner's call): a
            // customer at the counter sees dots, not the shop's position.
            .getBoolean(KEY_HIDDEN, true)

    fun setHidden(context: Context, hidden: Boolean) {
        (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HIDDEN, hidden)
            .apply()
    }

    fun toggle(context: Context): Boolean {
        val next = !isHidden(context)
        setHidden(context, next)
        return next
    }
}
