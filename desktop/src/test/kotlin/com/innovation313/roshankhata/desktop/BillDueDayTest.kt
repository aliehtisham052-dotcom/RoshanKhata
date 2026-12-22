package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.BillOwed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** RK-145, RK-158: a bill is overdue from the day after its own, and is never due before it was made. */
class BillDueDayTest {

    private fun at(day: Int, hour: Int = 0) = Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, day, hour, 0) }.timeInMillis

    @Test
    fun `at nine on its due day a bill is not overdue`() {
        assertFalse(BillOwed.isOverdue(at(22), at(22, 9)))
        assertFalse("the day before", BillOwed.isOverdue(at(22), at(21, 9)))
        assertTrue("the day after", BillOwed.isOverdue(at(22), at(23, 0)))
        assertFalse("no due day", BillOwed.isOverdue(null, at(22, 9)))
    }

    @Test
    fun `a bill made in the afternoon may be due the same day, not the day before`() {
        assertFalse(dueBeforeBill(at(22, 15), at(22)))
        assertTrue(dueBeforeBill(at(22, 15), at(21)))
        assertFalse(dueBeforeBill(at(22, 15), null))
    }

    @Test
    fun `goods past their expiry are counted in calendar days`() {
        assertEquals(0, daysPast(at(22), at(22, 23)))
        assertEquals(1, daysPast(at(21), at(22, 1)))
        assertEquals(-3, daysPast(at(25), at(22, 12)))
    }

    @Test
    fun `the bill's row and the plan's row ask by the day`() {
        val s = paneSource("RecordsPanes.kt")
        assertTrue(s.between("private fun BillState(", "fun ProductsPane(").contains("BillOwed.isOverdue(b.dueDate)"))
        assertTrue(s.contains("p.isDueBefore(startOfToday)"))
        assertFalse(s.contains("isDueBefore(System.currentTimeMillis())"))
    }
}
