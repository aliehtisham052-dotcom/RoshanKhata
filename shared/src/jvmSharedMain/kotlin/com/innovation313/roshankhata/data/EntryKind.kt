package com.innovation313.roshankhata.data

/**
 * What a khata entry is, beyond which way it went ([LedgerEntry.entryKind], schema 45, 16 Nov 2026 — the owner's
 * decision D-02 of the audit): an ordinary entry, or an OPENING balance — money owed from before the book, brought
 * in from another app's file ([KhataDao.importOpeningBalances]) or marked so by the owner afterwards.
 *
 * An opening balance is money owed, not money moved today: it stays in every balance, statement, dues by age, the
 * Payment Radar's debt and Zakat, and is left out of every figure that counts SALES (Sale Insights, the sales report,
 * profit, the day report, the 21:00 notice, the best customers and products, customers who stopped coming, the
 * assistant's sale answers). Before this, a customer imported with Rs 50,000 owed read as Rs 50,000 sold on the day
 * of the import.
 *
 * Money LENT is not a kind of its own (D-03): the existing Qarz-e-Hasna mark ([LedgerEntry.isQarzeHasna]) already
 * means exactly "money lent, not a sale" in every place that counts — sales, profit, the sales register, the Radar's
 * pace, customers who stopped coming, Zakat (counted apart, as a loan expected back), the statement's line and the day
 * book. The entry forms now name it as a loan (`entry_cash_lent`) so the owner finds it.
 *
 * Stored as text, as [PaymentMethod]'s keys are: a value a newer release writes reads here as [NORMAL] ([of]),
 * which counts as before rather than as something this release cannot name. The SQL in [KhataDao] spells the
 * values as literals ('NORMAL'); OpeningBalanceTest holds the two equal.
 */
object EntryKind {
    const val NORMAL = "NORMAL"
    const val OPENING = "OPENING"

    /**
     * A supplier's "I got" that was MONEY, not goods on credit (17 Nov 2026, T43, [KhataMoney]): change or a refund the
     * supplier handed back. Written by the entry forms' "What did you get? Money", never by [KhataDao.setEntryKind];
     * a cash one counts in the drawer ([KhataDao.khataCashBetween]). Never a sale (no sale figure reads a supplier's
     * "I got"), never an opening balance ([Refusal.MONEY]).
     */
    const val MONEY = KhataMoney.MONEY

    /**
     * What was sold to a man while he was a customer, or brought back by him, once he is made a supplier (BC-2624, the owner,
     * 23 Dec 2026). Written only by [KhataDao.changePartyType] (and by a sync or a merge that finds such a row late): the sale
     * figures count it whatever its party is now. An ordinary entry in every other way ([shown]). No schema change; a release
     * that does not know the word reads it as [NORMAL], as [MONEY].
     */
    const val SOLD = "SOLD"

    /**
     * What a customer PAID, once he is made a supplier (BC-2900, the owner, 23 Dec 2026): money received on its day whatever he is
     * now, and in the drawer when it was cash (BC-1578). It had been [MONEY], which a supplier's own money back wears too, so
     * the two could not be told apart. To the owner it reads as Money ([shown]).
     */
    const val PAID = KhataMoney.PAID

    /**
     * Written while he was a supplier, once he is made a customer; or given to a "customer" the owner then says was no sale
     * (BC-2904, the owner, 23 Dec 2026). Never a sale, a sale taken back or money received, whatever he is now; goods given are
     * goods sent back to a supplier, as they were. An ordinary entry in every other way.
     */
    const val SUPPLIER = "SUPPLIER"

    val ALL: List<String> = listOf(NORMAL, OPENING, MONEY, SOLD, PAID, SUPPLIER)

    /** The kind as the owner is shown it, and chooses it: [SOLD] and [SUPPLIER] are ordinary entries to him, [PAID] is money. */
    fun shown(raw: String?): String = when (val kind = of(raw)) {
        SOLD, SUPPLIER -> NORMAL
        PAID -> MONEY
        else -> kind
    }

    /** Whether the row reads as a customer's: by its own mark when a type change left one, else by what its party is now. */
    fun asCustomer(raw: String?, isCustomer: Boolean): Boolean = when (of(raw)) {
        SOLD, PAID -> true
        SUPPLIER, MONEY -> false
        else -> isCustomer
    }

    /** The stored value as one this release knows: anything else (null, blank, a newer release's word) is [NORMAL]. */
    fun of(raw: String?): String = raw?.trim()?.uppercase()?.takeIf { it in ALL } ?: NORMAL

    /** Whether an entry of this kind counts in the sales figures (the DAO's rule: a customer's `NORMAL` row, or a `SOLD` one). */
    fun countsAsSale(kind: String?): Boolean = of(kind).let { it == NORMAL || it == SOLD }

    /**
     * Why [e] may not be an opening balance, or null when it may (the rule [KhataDao.setEntryKind] keeps, and the
     * screens ask before offering the choice). An opening balance is one figure owed from before the book:
     *  - no goods: goods handed over are a sale, counted in stock (a line on the entry or [hasGoods]);
     *  - not a loan: a Qarz-e-Hasna entry is lent money and already kept out of sales;
     *  - not written by another record (a counter ticket, a bill, a plan, a cheque, a return — [owner]): those are what
     *    they are, and are changed where they were made;
     *  - not one half of a paid-now sale ([LedgerEntry.pairedEntryId]): the two halves must stay alike;
     *  - not in the bin;
     *  - not money a supplier handed back ([MONEY]: its own mark, changed only on the entry form).
     */
    fun refusal(e: LedgerEntry, hasGoods: Boolean, owner: String?): Refusal? = when {
        e.isDeleted -> Refusal.BINNED
        // Money a supplier handed back is changed on the entry form (Goods / Money), never by the kind chooser: the
        // chooser is hidden for it (it is shown only where this is null), and NORMAL or OPENING would drop the mark
        // the drawer counts it by.
        shown(e.entryKind) == MONEY -> Refusal.MONEY
        hasGoods || !e.itemName.isNullOrBlank() || e.productId != null -> Refusal.GOODS
        e.isQarzeHasna -> Refusal.LOAN
        e.saleId != null || !owner.isNullOrEmpty() -> Refusal.LINKED
        e.pairedEntryId != null -> Refusal.PAIRED
        else -> null
    }

    enum class Refusal { BINNED, GOODS, LOAN, LINKED, PAIRED, MONEY }

    /** The audit row's detail for a change of kind: "NORMAL>OPENING". */
    fun auditDetail(from: String, to: String): String = "${of(from)}>${of(to)}"

    /**
     * The kind an audit detail changed to, or null when the detail is not one [auditDetail] wrote. A PIN's giver may
     * follow it (" · Ali", [Access.allowedNote]).
     */
    fun changedTo(detail: String?): String? =
        detail?.substringBefore(" \u00b7 ")?.split('>')?.takeIf { it.size == 2 }?.get(1)?.trim()?.uppercase()?.takeIf { it in ALL }
}

/**
 * The owner's one answer as a man's type is changed (BC-2904, 23 Dec 2026): what was given to him before, was it a sale?
 * [KEEP] is no answer (the question was closed, or there was nothing to ask): no figure of the past moves.
 */
enum class TypeAnswer(
    /** What stands after the type in the change's own row of Who did what: a late row of a sync or a merge reads it there. */
    val said: String
) {
    KEEP(""), SALE(":sale"), PAYMENT(":payment");

    companion object {
        fun of(detail: String?): TypeAnswer = entries.firstOrNull { it != KEEP && detail.orEmpty().endsWith(it.said) } ?: KEEP
    }
}

/** What was given to a man before his type is changed, for the one question: [count] entries of [total] ([KhataDao.givenBeforeTypeChange]). */
data class GivenBefore(val count: Int, val total: Double)
