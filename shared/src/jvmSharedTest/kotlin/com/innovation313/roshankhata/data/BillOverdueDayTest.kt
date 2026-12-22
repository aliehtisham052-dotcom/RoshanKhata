package com.innovation313.roshankhata.data

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

/** A bill is overdue from the day after its due day (P3-02, 22 Dec 2026). */
class BillOverdueDayTest {

    private fun at(day: Int, hour: Int = 0, minute: Int = 0): Long =
        Calendar.getInstance().apply { clear(); set(2026, Calendar.NOVEMBER, day, hour, minute) }.timeInMillis

    @Test
    fun `the day before, the day itself, the day after`() {
        val due = at(10)
        assertEquals(false, BillOwed.isOverdue(due, at(9, 23, 59)))
        assertEquals(false, BillOwed.isOverdue(due, at(10)))
        assertEquals(false, BillOwed.isOverdue(due, at(10, 9)))
        assertEquals(false, BillOwed.isOverdue(due, at(10, 23, 59)))
        assertEquals(true, BillOwed.isOverdue(due, at(11)))
        assertEquals("no day, never late", false, BillOwed.isOverdue(null, at(11)))
    }
}
