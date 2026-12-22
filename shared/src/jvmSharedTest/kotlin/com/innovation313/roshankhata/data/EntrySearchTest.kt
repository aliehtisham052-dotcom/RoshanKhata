package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** The khata's search, one rule for the phone and the computer (H5-06, 22 Dec 2026). */
class EntrySearchTest {

    private val e = LedgerEntry(partyId = 1, amount = 12_500.5, isGiven = true, note = "Paid half", entryNumber = "RK-000042")

    @Test
    fun `by note, goods, number and amount`() {
        for (q in listOf("", " HALF ", "urea", "000042", "12,500", "12500", "12500.5", "\u06F1\u06F2\u06F5\u06F0\u06F0")) assertEquals(q, true, EntrySearch.matches(e, "Urea 2 bag", q))
        for (q in listOf("dap", "999", ",,")) assertEquals(q, false, EntrySearch.matches(e, "Urea 2 bag", q))
    }
}
