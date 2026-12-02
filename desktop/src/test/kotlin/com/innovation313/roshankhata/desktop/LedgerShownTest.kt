package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.EntryItem
import com.innovation313.roshankhata.data.EntryWithItems
import com.innovation313.roshankhata.data.LedgerEntry
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The customer page's search, days and order, worked out off the thread that draws since 2 Dec 2026 (the ANR audit's
 * M3, the same class as the phone's): [ledgerShown] must keep exactly what the page kept before — the same entries, in
 * the same order, under the same days. Invented entries.
 */
class LedgerShownTest {
    private val day = 24L * 60 * 60 * 1000
    private val t = 1_764_000_000_000L

    private val entries = listOf(
        EntryWithItems(LedgerEntry(id = 4, partyId = 1, amount = 4_550.0, isGiven = true, entryNumber = "RK-000214", timestamp = t),
            listOf(EntryItem(id = 1, entryId = 4, itemName = "Urea", quantity = 1.0, unit = "bag", rate = 4_550.0))),
        EntryWithItems(LedgerEntry(id = 3, partyId = 1, amount = 8_800.0, isGiven = false, entryNumber = "RK-000213", timestamp = t - 30 * 60 * 1000), emptyList()),
        EntryWithItems(LedgerEntry(id = 2, partyId = 1, amount = 12_100.0, isGiven = true, entryNumber = "RK-000188", timestamp = t - 3 * day),
            listOf(EntryItem(id = 2, entryId = 2, itemName = "DAP", quantity = 1.0, unit = "bag", rate = 12_100.0))),
        EntryWithItems(LedgerEntry(id = 1, partyId = 1, amount = 600.0, isGiven = true, note = "Pump repair", entryNumber = "RK-000151", timestamp = t - 9 * day), emptyList())
    )
    private val goodsOf = entries.associate { w -> w.entry.id to w.items.mapNotNull { it.itemName }.joinToString(" ") }

    /** The page's rule as it stood before the work moved off the drawing thread. */
    private fun before(window: LongRange?, query: String, oldestFirst: Boolean) =
        entries.filter { w -> (window == null || w.entry.timestamp in window) && entryMatches(w.entry, goodsOf[w.entry.id], query) }
            .let { l -> if (oldestFirst) l.sortedWith(compareBy({ it.entry.timestamp }, { it.entry.id })) else l }

    @Test
    fun `the same entries in the same order as before, for every search, window and order`() {
        for (query in listOf("", "urea", "rk-0002", "8800", "pump", "zinc")) for (oldest in listOf(false, true)) {
            for (window in listOf(null, (t - 4 * day)..t)) {
                val got = ledgerShown(entries, goodsOf, window, query, oldest)
                assertEquals("'$query' oldest=$oldest window=$window", before(window, query, oldest).map { it.entry.id }, got.rows.map { it.entry.id })
            }
        }
    }

    @Test
    fun `the days hold the shown rows, in their order`() {
        val got = ledgerShown(entries, goodsOf, null, "", false)
        assertEquals(got.rows.map { it.entry.id }, got.byDay.flatMap { (_, rows) -> rows.map { it.entry.id } })
        assertEquals(entries.map { it.entry.id }, got.rows.map { it.entry.id })
        assertEquals(3, got.byDay.size)
    }
}
