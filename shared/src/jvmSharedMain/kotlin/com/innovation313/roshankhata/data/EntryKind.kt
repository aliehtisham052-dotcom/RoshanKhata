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
     * supplier handed back. Written by the entry forms' "What did you get? Money", and on what a customer had paid when he
     * is made a supplier ([KhataDao.changePartyType], BC-1578), never by [KhataDao.setEntryKind];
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

    val ALL: List<String> = listOf(NORMAL, OPENING, MONEY, SOLD)

    /** The kind as the owner is shown it, and chooses it: a [SOLD] row is an ordinary entry to him. */
    fun shown(raw: String?): String = of(raw).let { if (it == SOLD) NORMAL else it }

    /** The stored value as one this release knows: anything else (null, blank, a newer release's word) is [NORMAL]. */
    fun of(raw: String?): String = raw?.trim()?.uppercase()?.takeIf { it in ALL } ?: NORMAL

    /** Whether an entry of this kind counts in the sales figures (the DAO's rule: a customer's `NORMAL` row, or a `SOLD` one). */
    fun countsAsSale(kind: String?): Boolean = shown(kind) == NORMAL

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
        of(e.entryKind) == MONEY -> Refusal.MONEY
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
