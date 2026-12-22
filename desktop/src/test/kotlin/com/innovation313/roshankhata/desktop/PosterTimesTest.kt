package com.innovation313.roshankhata.desktop

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The Closed, Hours and Ramazan posters on Windows printed the defaults —
 * 9:00, a 1:00 to 2:30 break, the country's day off — with no way to change
 * them (25 Oct 2026, the audit). The weekly holidays and times are kept.
 */
class PosterTimesTest {

    @Test
    fun `weekly holidays are kept and read back`() {
        assertEquals(setOf(Calendar.FRIDAY, Calendar.SUNDAY), posterDays("6,1"))
        assertEquals(emptySet<Int>(), posterDays(""))
        assertNull("never kept: the default stands", posterDays(null))
        assertEquals(setOf(Calendar.MONDAY), posterDays("2, 9, x"))
    }

    @Test
    fun `a typed time is read as the poster's minutes`() {
        assertEquals(13 * 60 + 30, posterMinutes("13:30"))
        assertEquals("21:30", posterClock(21 * 60 + 30))
    }

    @Test
    fun `a time is read as people write it, and nothing else is one`() {
        assertEquals(8 * 60 + 30, posterMinutes("8.30"))
        assertEquals(20 * 60 + 30, posterMinutes("8:30 PM"))
        assertEquals(20 * 60 + 30, posterMinutes("8.30 p.m."))
        assertEquals(0, posterMinutes("12 am"))
        assertEquals(12 * 60, posterMinutes("12 PM"))
        for (bad in listOf("", "25:00", "8:75", "13 pm", "late", "8:3")) assertNull(bad, posterMinutes(bad))
    }

    @Test
    fun `a figure past its limit is refused, never turned into another`() {
        // "95" percent was printed as 90 (22 Dec 2026, the audit).
        assertNull(posterNumber("95", 1..90))
        assertNull(posterNumber("0", 1..90))
        assertEquals(90, posterNumber("90", 1..90))
        assertNull("an empty discount is no discount", posterNumber("", 1..90))
        assertEquals(0, posterNumber("", 0..10, blank = 0))
    }

    @Test
    fun `the items a poster names are counted as typed`() {
        assertEquals(listOf("Urea", "DAP", "Seed"), posterItems("Urea, DAP ,, Seed"))
        assertEquals(5, posterItems("a,b,c,d,e").size)
    }
}
