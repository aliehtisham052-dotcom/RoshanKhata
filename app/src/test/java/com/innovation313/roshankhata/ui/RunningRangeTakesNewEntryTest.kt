package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.R
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * H3-05 (22 Dec 2026, contract C19): "This month" ended at the moment it was chosen, so an entry written after it
 * was hidden from the list the owner was looking at. Range.current(now) works the named ranges out again.
 * Invented times only.
 */
class RunningRangeTakesNewEntryTest {
    private fun at(day: Int, hour: Int, minute: Int = 0): Long = Calendar.getInstance().apply {
        clear(); set(2026, Calendar.JUNE, day, hour, minute, 0)
    }.timeInMillis

    @Test
    fun anEntryWrittenAfterThisMonthWasChosenIsInsideTheRangeWorkedOutAgain() {
        val chosen = DateRangeFilter.Range.ALL.let { DateRangeFilter.Range(at(1, 0), at(10, 9), R.string.range_this_month) }
        val written = at(10, 15)
        assertFalse("the stale range hides it", chosen.contains(written))
        val now = chosen.current(at(10, 16))
        assertTrue("the range worked out again shows it", now.contains(written))
        assertEquals(R.string.range_this_month, now.labelRes)
        assertEquals("it still starts on the 1st", at(1, 0), now.from)
    }

    @Test
    fun thisWeekAndTodayAndYesterdayAreWorkedOutAgainToo() {
        val today = DateRangeFilter.Range(at(10, 0), at(10, 23, 59), R.string.range_today)
        val next = today.current(at(11, 8))
        assertTrue("a day that has turned over moves on", next.contains(at(11, 8)) && !next.contains(at(10, 12)))
        val week = DateRangeFilter.Range(at(8, 0), at(10, 9), R.string.range_this_week)
        assertTrue(week.current(at(10, 16)).contains(at(10, 15)))
        val yesterday = DateRangeFilter.Range(at(9, 0), at(9, 23, 59), R.string.range_yesterday)
        assertTrue(yesterday.current(at(11, 8)).contains(at(10, 12)))
    }

    @Test
    fun allAndACustomPairComeBackAsTheyAre() {
        assertSame(DateRangeFilter.Range.ALL, DateRangeFilter.Range.ALL.current(at(10, 16)))
        val custom = DateRangeFilter.Range(at(2, 0), at(5, 23, 59), R.string.range_custom)
        assertSame(custom, custom.current(at(10, 16)))
    }
}
