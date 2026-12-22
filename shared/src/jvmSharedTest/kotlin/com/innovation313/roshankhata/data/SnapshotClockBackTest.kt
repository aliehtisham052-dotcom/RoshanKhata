package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** H3-02 (22 Dec 2026): today's daily copy is never the one dropped, whatever the clock says. */
class SnapshotClockBackTest {
    private val week = (16..22).map { "202612$it" }

    @Test fun `the clock set back to 2015 drops nothing`() {
        assertEquals(emptyList<String>(), DeviceClock.copiesToDrop(week + "20150101", "20150101", 7, behind = true))
    }

    @Test fun `an ordinary day keeps seven, today among them`() {
        assertEquals(listOf("20261216"), DeviceClock.copiesToDrop(week + "20261223", "20261223", 7, behind = false))
        assertEquals(emptyList<String>(), DeviceClock.copiesToDrop(week, "20261222", 7, behind = false))
    }

    @Test fun `one copy dated 2030 does not stop the trimming for years, and is not counted`() {
        val days = (10..22).map { "202612$it" } + "20300101"
        val gone = DeviceClock.copiesToDrop(days, "20261222", 7, behind = false)
        assertEquals((10..15).map { "202612$it" }.sortedDescending(), gone)
    }

    @Test fun `today's copy stays even when no other may`() {
        assertEquals(listOf("20261221"), DeviceClock.copiesToDrop(listOf("20261221", "20261222"), "20261222", 1, behind = false))
    }

    @Test fun `the clock is behind only when the book's newest entry is more than a day ahead`() {
        val day = 24L * 60 * 60 * 1000
        assertTrue(DeviceClock.isBehind(now = 10 * day, newestEntry = 12 * day))
        assertFalse(DeviceClock.isBehind(now = 10 * day, newestEntry = 10 * day + day / 2))
        assertFalse("an empty book says nothing", DeviceClock.isBehind(now = 10 * day, newestEntry = 0))
    }
}
