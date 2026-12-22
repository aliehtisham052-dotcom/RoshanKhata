package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.Payroll
import com.innovation313.roshankhata.ui.StaffDays
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-184: a day that has not come cannot be marked, and Next stops at this month. */
class StaffFutureDayTest {

    private fun at(y: Int, m: Int, d: Int, h: Int = 10): Long = Calendar.getInstance().apply {
        clear(); set(y, m - 1, d, h, 0, 0)
    }.timeInMillis

    @Test fun `this month is marked up to today, a past month to its end`() {
        val now = at(2026, 12, 10)
        val (from, to, _) = Payroll.monthRange(now)
        assertEquals(now, StaffDays.lastMarkable(from, to, now))
        val (f, t, _) = Payroll.monthRange(at(2026, 10, 5))
        assertEquals(t - 1, StaffDays.lastMarkable(f, t, now))
    }

    @Test fun `next is there from October and November and not from December`() {
        val now = at(2026, 12, 10)
        assertTrue(StaffDays.hasNext(at(2026, 10, 31, 23), now))
        assertTrue(StaffDays.hasNext(at(2026, 11, 30, 23), now))
        assertFalse(StaffDays.hasNext(at(2026, 12, 1, 0), now))
    }

    @Test fun `the screen asks the rule`() {
        val src = BatchSource.code("StaffActivity.kt")
        assertTrue(BatchSource.body(src, "markDay").contains("maxDate = StaffDays.lastMarkable("))
        assertTrue(BatchSource.body(src, "shiftMonth").contains("StaffDays.hasNext("))
    }

}
