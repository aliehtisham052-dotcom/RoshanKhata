package com.innovation313.roshankhata.desktop

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-2642: the picture tests' clock is the same for every minute of a day, and never ahead of the real one. Invented days. */
class ProofClockTest {
    private val zone = TimeZone.getTimeZone("Asia/Karachi")

    private fun at(day: Int, hour: Int, minute: Int, second: Int = 0): Long =
        Calendar.getInstance(zone).apply { clear(); set(2026, Calendar.DECEMBER, day, hour, minute, second) }.timeInMillis

    @Test fun afterNoonEveryMinuteOfTheDayGivesNoon() {
        val noon = at(15, 12, 0)
        for ((h, m) in listOf(12 to 0, 12 to 1, 14 to 59, 18 to 30, 23 to 59)) assertEquals("$h:$m", noon, ProofClock.anchor(at(15, h, m, 37), zone))
    }

    @Test fun anotherDayGivesNoonOfThatDay() {
        assertEquals(at(16, 12, 0), ProofClock.anchor(at(16, 20, 5), zone))
    }

    @Test fun beforeNoonTheHourStartsTheRunAndIsNeverAhead() {
        assertEquals(at(15, 3, 0), ProofClock.anchor(at(15, 3, 45, 12), zone))
        assertEquals(at(15, 0, 0), ProofClock.anchor(at(15, 0, 5), zone))
        assertEquals(at(15, 11, 0), ProofClock.anchor(at(15, 11, 59, 59), zone))
        for (h in 0..23) assertTrue("hour $h", ProofClock.anchor(at(15, h, 30), zone) <= at(15, h, 30))
    }

    @Test fun oneMomentIsTakenOncePerRun() {
        assertEquals(ProofClock.now, ProofClock.now)
        assertTrue(ProofClock.now <= System.currentTimeMillis())
    }
}
