package com.innovation313.roshankhata.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChipRowsTest {
    @Test fun `as many as two lines hold, More with them`() {
        assertEquals(listOf(0, 1, 2, 3), ChipRows.pick(listOf(150, 120, 100, 90, 80), more = 60, gap = 8, room = 360, max = 4))
        assertEquals("a long one goes under, a short one stands by the first", listOf(0, 2, 1), ChipRows.pick(listOf(135, 227, 165, 130, 105), 54, 8, 360, 4))
        assertEquals("nothing left out: no More is counted", listOf(0, 1), ChipRows.pick(listOf(300, 300), 60, 8, 330, 4))
        assertEquals("Stop stands first", listOf(0), ChipRows.pick(listOf(250, 250, 250), 60, 8, 330, 4, lead = 90))
        assertEquals("one wider than the sheet still stands", listOf(0), ChipRows.pick(listOf(330, 330, 330), 60, 8, 330, 4))
        assertEquals(emptyList<Int>(), ChipRows.pick(emptyList(), 60, 8, 330, 4))
    }

    @Test fun `never more than two lines, never more than asked for, none twice`() {
        val r = java.util.Random(313)
        repeat(20_000) {
            val room = 280 + r.nextInt(300)
            val w = List(1 + r.nextInt(12)) { 40 + r.nextInt(room - 40) }
            val more = 40 + r.nextInt(80)
            val max = 3 + r.nextInt(2)
            val lead = if (r.nextBoolean()) 60 else 0
            val got = ChipRows.pick(w, more, 8, room, max, lead)
            val row = listOf(lead).filter { it > 0 } + got.map { w[it] } + (if (got.size < w.size) listOf(more) else emptyList())
            assertTrue("$w $got", got.isNotEmpty() && got.size <= max && got.toSet().size == got.size)
            // Only one chip that leaves "More" no place beside it, with Stop before it, can take a third.
            assertTrue("$room $w $more $lead $got", ChipRows.lines(row, 8, room) <= 2 || got.size == 1)
        }
    }
}
