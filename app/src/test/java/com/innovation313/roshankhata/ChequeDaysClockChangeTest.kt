package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.DayMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** A cheque's days are calendar days (22 Dec 2026, H3-14): where a day has 23 hours, tomorrow's read "Due today". */
class ChequeDaysClockChangeTest {
    @Test fun `tomorrow is one day away on a day of 23 hours`() {
        val was = TimeZone.getDefault()
        try {
            // London's clocks went forward at 01:00 on 29 March 2026.
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/London"))
            fun at(day: Int, hour: Int) = Calendar.getInstance().apply { clear(); set(2026, Calendar.MARCH, day, hour, 0) }.timeInMillis
            assertEquals("the trap: 23 hours", 23L, (at(30, 0) - at(29, 0)) / 3_600_000)
            assertEquals(1, DayMath.daysBetween(at(29, 0), at(30, 0)))
            assertEquals(1, DayMath.daysBetween(at(29, 21), at(30, 0)))
            assertEquals(0, DayMath.daysBetween(at(29, 9), at(29, 0)))
            assertEquals(-1, DayMath.daysBetween(at(30, 9), at(29, 0)))
        } finally {
            TimeZone.setDefault(was)
        }
    }

    @Test fun `the cheque and the follow-up rows count by it`() {
        val cheque = PhoneSource.kotlin("ui/ChequeAdapter.kt")
        assertTrue(cheque.contains("DayMath.daysBetween(System.currentTimeMillis(), dueDate)"))
        assertFalse(cheque.contains("MILLISECONDS.toDays"))
        assertTrue(PhoneSource.kotlin("ui/FollowUpAdapter.kt").contains("DayMath.daysBetween(p.lastActivity, System.currentTimeMillis())"))
    }
}
