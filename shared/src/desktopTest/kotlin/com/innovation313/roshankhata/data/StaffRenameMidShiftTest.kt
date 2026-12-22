package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/** A name is not changed under an open shift (H4-16, 22 Dec 2026): the shift is kept by the name, and nobody could close it. */
class StaffRenameMidShiftTest {

    @Test
    fun `refused while the shift is open, allowed after`() = moneyBook { dao, _ ->
        val id = dao.saveStaffIfNameFree(Staff(name = "Test Worker", monthlySalary = 1.0))!!
        val row = dao.staffById(id)!!
        val shift = dao.openShift(Shift(user = "Test Worker", openingFloat = 100.0))
        try { dao.editStaff(row, row.copy(name = "New Name")); fail("renamed") } catch (_: StaffRenameRefused) {}
        assertEquals(row, dao.staffById(id))
        assertEquals("his pay is not held up", true, dao.editStaff(row, row.copy(monthlySalary = 2.0)))
        dao.closeShift(shift, 100.0, null)
        assertEquals(true, dao.editStaff(row, row.copy(name = "New Name")))
        assertEquals("New Name", dao.staffById(id)!!.name)
    }
}
