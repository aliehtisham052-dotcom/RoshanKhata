package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** H3-03 (22 Dec 2026): a clock years ahead does not empty the recycle bin. */
class BinSweepClockAheadTest {
    private val day = RecycleBinRule.DAY_MS
    private val today = 20_000 * day

    @Test fun `an entry deleted yesterday stays when the clock jumps two years on`() {
        val cutoff = RecycleBinRule.cutoff(DeviceClock.binNow(today + 730 * day, newestEntry = today))
        assertFalse(RecycleBinRule.sweepMay(RecycleBinRule.Held.ALONE, today - day, cutoff))
    }

    @Test fun `with the right clock thirty days are thirty days`() {
        val cutoff = RecycleBinRule.cutoff(DeviceClock.binNow(today, newestEntry = today - 1))
        assertTrue(RecycleBinRule.sweepMay(RecycleBinRule.Held.ALONE, today - 31 * day, cutoff))
        assertFalse(RecycleBinRule.sweepMay(RecycleBinRule.Held.ALONE, today - 29 * day, cutoff))
    }

    @Test fun `a book with no entry goes by the clock`() {
        assertEquals(today, DeviceClock.binNow(today, newestEntry = 0))
    }
}
