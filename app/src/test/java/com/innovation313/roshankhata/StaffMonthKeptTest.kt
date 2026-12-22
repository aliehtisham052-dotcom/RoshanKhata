package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.StaffDays
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-185: the month looked at outlives a rotation; the next mark went to this month instead. */
class StaffMonthKeptTest {

    private fun at(y: Int, m: Int, d: Int, h: Int = 10): Long = Calendar.getInstance().apply {
        clear(); set(y, m - 1, d, h, 0, 0)
    }.timeInMillis

    @Test fun `the kept month is shown again, never one ahead`() {
        val now = at(2026, 12, 10)
        assertEquals(at(2026, 10, 1), StaffDays.shown(at(2026, 10, 1), now))
        assertEquals(now, StaffDays.shown(null, now))
        assertEquals(now, StaffDays.shown(at(2027, 3, 1), now))
    }

    @Test fun `it is saved, and read before the month is loaded`() {
        val src = BatchSource.code("StaffActivity.kt")
        assertTrue(BatchSource.body(src, "onSaveInstanceState").contains("putLong(STATE_MONTH, monthAt)"))
        val open = BatchSource.body(src, "onCreate")
        assertTrue(open.indexOf("monthAt = StaffDays.shown(") in 0 until open.lastIndexOf("load()"))
    }

}
