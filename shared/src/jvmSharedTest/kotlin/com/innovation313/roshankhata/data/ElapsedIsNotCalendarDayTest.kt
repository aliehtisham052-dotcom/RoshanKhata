package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** H3-01 to H3-04 (22 Dec 2026): what each question about the clock answers when the clock is, or was, wrong. */
class ElapsedIsNotCalendarDayTest {
    private val day = 86_400_000L
    private val now = 20_000L * day

    @Test fun `a time in the future is long ago, never not due`() {
        assertEquals(Long.MAX_VALUE, DeviceClock.elapsed(now + 1, now))
        assertEquals(0L, DeviceClock.elapsed(now, now))
        assertEquals(day, DeviceClock.elapsed(now - day, now))
    }

    @Test fun `elapsed counts time, not midnights`() {
        assertEquals("ten minutes over midnight are ten minutes", 600_000L, DeviceClock.elapsed(now - 300_000L, now + 300_000L))
    }

    @Test fun `the clock is behind only when the book is more than a day ahead of it`() {
        assertFalse(DeviceClock.isBehind(now, now + day))
        assertTrue(DeviceClock.isBehind(now, now + day + 1))
        assertFalse("an empty book says nothing", DeviceClock.isBehind(now, 0))
    }

    @Test fun `the bin never counts from beyond the book's own newest day`() {
        assertEquals(now + day, DeviceClock.binNow(now + 3_650 * day, now))
        assertEquals(now, DeviceClock.binNow(now, now))
        assertEquals(now, DeviceClock.binNow(now, 0))
    }
}
