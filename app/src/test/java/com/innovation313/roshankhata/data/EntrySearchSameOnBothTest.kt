package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** H5-06: an entry is found by its amount however it is typed, and the customer page asks the rule the computer asks. */
class EntrySearchSameOnBothTest {
    private val entry = LedgerEntry(partyId = 1, amount = 5000.0, isGiven = true, note = "half now", entryNumber = "RK-000123")
    private val goods = "Zinc 5 kg DAP bag Urea bag"

    @Test
    fun `an amount, a number and the third item are found`() {
        for (typed in listOf("5000", "5,000", "\u06F5\u06F0\u06F0\u06F0", "rk-000123", "urea", "half")) {
            assertTrue(typed, EntrySearch.matches(entry, goods, typed))
        }
        assertFalse(EntrySearch.matches(entry, goods, "7300"))
    }

    @Test
    fun `the customer page uses the one rule`() {
        val root = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
        val page = File(root, "com/innovation313/roshankhata/PartyDetailActivity.kt").readText()
        assertTrue(page.contains("EntrySearch.matches(e, goods, query)"))
    }
}
