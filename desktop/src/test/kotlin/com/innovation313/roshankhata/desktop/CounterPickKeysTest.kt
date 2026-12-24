package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-260, RK-222: Enter takes the match that is lit; the counter's keys go when its page does. */
class CounterPickKeysTest {

    @Test
    fun `Down and Up go round the matches`() {
        assertEquals(0, litRow(0, 4))
        assertEquals(1, litRow(1, 4))
        assertEquals("past the last", 0, litRow(4, 4))
        assertEquals("above the first", 3, litRow(-1, 4))
        assertEquals("nothing found", 0, litRow(2, 0))
    }

    private val s = paneSource("CounterSalePane.kt")

    @Test
    fun `Enter rings up the lit one, and a new search starts at the first`() {
        assertTrue(s.contains("ring(matches[litRow(lit, matches.size)])"))
        assertFalse(s.contains("else -> ring(matches[0])"))
        assertTrue(s.contains("var lit by remember(query)"))
        assertTrue("the price it will charge", s.contains("CounterDraft.priceOf(p, draft.hasParty, draft.tier)?.let {"))
    }

    @Test
    fun `the page takes its keys back when it goes`() {
        assertTrue(s.contains("onDispose { if (keys.page === own) keys.page = null }"))
        assertFalse("set again at every drawing", s.contains("    keys.page = { e: KeyEvent ->"))
    }

    @Test
    fun `a ticket of two lines is asked about before it is cleared`() {
        assertTrue(s.contains("if (draft.lines.size >= 2) askClear = true else clearTicket()"))
    }

    @Test
    fun `a balance and a round-off keep which way they run (RK-009, RK-210)`() {
        assertTrue(s.contains("Format.customerBalanceBare(p.balance) dot word("))
        assertFalse(s.contains("Format.customerBalance("))
        assertTrue(s.contains("Format.signedIfNegative(draft.totals.roundOff)"))
    }
}
