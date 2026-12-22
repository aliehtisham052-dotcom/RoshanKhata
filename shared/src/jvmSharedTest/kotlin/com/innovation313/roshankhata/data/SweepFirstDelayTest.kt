package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

/** H3-10 (22 Dec 2026): the daily sweep runs in the morning, and makes no sound at night. */
class SweepFirstDelayTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val hour = 3_600_000L
    private val day = 20_000L * 24 * hour

    @Test fun `the first sweep waits for the next half past nine`() {
        assertEquals(hour / 2, SweepRule.firstDelay(day + 9 * hour, utc))
        assertEquals(24 * hour, SweepRule.firstDelay(day + 9 * hour + hour / 2, utc))
        assertEquals(10 * hour + hour / 2, SweepRule.firstDelay(day + 23 * hour, utc))
    }

    @Test fun `ten at night to eight in the morning is quiet`() {
        for (h in listOf(22, 23, 0, 7)) assertTrue("$h", SweepRule.quiet(day + h * hour, utc))
        for (h in listOf(8, 9, 21)) assertFalse("$h", SweepRule.quiet(day + h * hour, utc))
    }
}
