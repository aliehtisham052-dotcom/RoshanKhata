package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.RegisterWindow
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** "This month" goes to the end of today each time the register comes back (22 Dec 2026, P3-17). */
class RegisterRangeRefreshTest {
    private val tz = TimeZone.getTimeZone("Asia/Karachi")
    /** A moment of December 2026. */
    private fun at(day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(tz).apply { clear(); set(2026, Calendar.DECEMBER, day, hour, minute) }.timeInMillis

    @Test fun `a sale after opening is inside the period`() {
        val opened = at(22, 10, 0); val sale = at(22, 10, 20)
        for (kind in listOf(RegisterWindow.Kind.TODAY, RegisterWindow.Kind.WEEK, RegisterWindow.Kind.MONTH))
            assertTrue("$kind", sale in RegisterWindow.of(kind, 0, 0, opened, tz))
        assertEquals(at(1, 0, 0), RegisterWindow.of(RegisterWindow.Kind.MONTH, 0, 0, opened, tz).first)
        assertEquals(at(23, 0, 0) - 1, RegisterWindow.of(RegisterWindow.Kind.MONTH, 0, 0, opened, tz).last)
    }

    @Test fun `yesterday ends yesterday and the days picked stay`() {
        assertEquals(at(22, 0, 0) - 1, RegisterWindow.of(RegisterWindow.Kind.YESTERDAY, 0, 0, at(22, 10, 0), tz).last)
        assertEquals(5L..9L, RegisterWindow.of(RegisterWindow.Kind.CUSTOM, 5, 9, at(22, 10, 0), tz))
    }
}
