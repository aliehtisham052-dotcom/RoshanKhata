package com.innovation313.roshankhata.data

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

/** Days left are calendar days (P3-03, 22 Dec 2026): the words for today were said the day before, and every count was one short. */
class ExpiryDaysLeftTest {

    private fun at(day: Int, hour: Int = 0, minute: Int = 0, month: Int = Calendar.NOVEMBER): Long =
        Calendar.getInstance().apply { clear(); set(2026, month, day, hour, minute) }.timeInMillis

    private val batch = ExpiringBatch(1, "Demo Spray", "B-7", at(20), 1.0, null, "Nayab Seeds", null)

    @Test
    fun `ten days, one day, today, past`() {
        assertEquals(10, batch.daysLeftOn(at(10, 13)))
        for (t in listOf(at(19, 0, 1), at(19, 13), at(19, 23, 59))) assertEquals(1, batch.daysLeftOn(t))
        for (t in listOf(at(20), at(20, 13), at(20, 23, 59))) assertEquals(0, batch.daysLeftOn(t))
        assertEquals(-1, batch.daysLeftOn(at(21)))
    }

    @Test
    fun `a day of 23 hours is one day`() {
        val was = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/London"))
        try {
            // The clocks go forward in the small hours of 29 March 2026.
            assertEquals(1, DayMath.daysBetween(at(29, 0, 0, Calendar.MARCH), at(30, 0, 0, Calendar.MARCH)))
            assertEquals(2, DayMath.daysBetween(at(28, 23, 0, Calendar.MARCH), at(30, 0, 0, Calendar.MARCH)))
        } finally { TimeZone.setDefault(was) }
    }
}
