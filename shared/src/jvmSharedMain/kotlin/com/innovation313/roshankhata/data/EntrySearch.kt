package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format

/**
 * One entry against a customer's page search, the same on the phone and the computer (22 Dec 2026, H5-06: the phone found
 * nothing by an amount): its note, its goods, its number, or its amount as printed, without its commas or as typed. Urdu,
 * Persian or Hindi digits are read as 0-9.
 */
object EntrySearch {
    /** Whether [e], whose goods read [goods], answers [query]; an empty search is answered by every entry. */
    fun matches(e: LedgerEntry, goods: String?, query: String): Boolean {
        // A figure pasted from a sentence on screen carries a no-break space ([Format.unbroken]).
        val q = Digits.toLatin(query.replace('\u00A0', ' ').trim()).lowercase()
        if (q.isEmpty()) return true
        val money = Format.money(e.amount).replace('\u00A0', ' ')
        val plain = q.replace(",", "")
        // Their digits as the query's (BC-3161): a note written "۲ بوری" is found by "۲" and by "2".
        fun String?.has() = this != null && Digits.toLatin(this).lowercase().contains(q)
        return e.note.has() || goods.has() ||
            e.entryNumber.lowercase().contains(q) || money.contains(q, ignoreCase = true) || Calc.trim(e.amount).contains(q) ||
            (plain.isNotEmpty() && money.replace(",", "").contains(plain, ignoreCase = true))
    }
}
