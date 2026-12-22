package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.NameSearch

/**
 * One search rule for the counter's ticket lists, on the phone and on Windows (8 Nov 2026 review, M69): a ticket
 * whose number or customer holds the typed words, any case, any digits; every ticket for a blank box.
 * The customer by the Khata list's own rule ([NameSearch], 22 Dec 2026, H5-15): a spelling that finds him there
 * finds his tickets here.
 */
object SaleSearch {
    private fun isWho(name: String?, q: String) = name != null && NameSearch.matches(name, null, q)

    fun matching(rows: List<SaleSummary>, query: String): List<SaleSummary> {
        val q = Digits.toLatin(query.trim()).lowercase()
        if (q.isEmpty()) return rows
        return rows.filter { s -> s.saleNumber.lowercase().contains(q) || isWho(s.customerName, q) }
    }

    /** The same for the returns list: the return's number, the ticket it came from, or the customer. */
    fun matchingReturns(rows: List<ReturnSummary>, query: String): List<ReturnSummary> {
        val q = Digits.toLatin(query.trim()).lowercase()
        if (q.isEmpty()) return rows
        return rows.filter { r ->
            r.returnNumber.lowercase().contains(q) || (r.saleNumber?.lowercase()?.contains(q) == true) ||
                isWho(r.customerName, q)
        }
    }
}
