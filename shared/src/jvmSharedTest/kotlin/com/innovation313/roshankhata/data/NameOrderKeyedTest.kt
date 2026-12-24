package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Sorting with each name's key made once gives byName's own order, blanks last (23 Dec 2026, BC-3157). */
class NameOrderKeyedTest {
    private val names = listOf("Zahid", null, "علی", "", "(Ali)", "bilal", "Bilal", "پرویز", "یوسف", "  ", "7up")

    @Test fun `the same order as the comparator, both ways`() {
        assertEquals(names.sortedWith(NameOrder.byName), NameOrder.sortedBy(names) { it })
        assertEquals(names.sortedWith(NameOrder.byName.reversed()), NameOrder.sortedByDescending(names) { it })
    }
}
