package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** BC-3202, BC-3203, BC-3204, BC-3206 (23 Dec 2026): the staff and their pay are the owner's, and the log says what was changed. Invented people. */
class StaffWritesAskWhoTest {

    private var ms = 1_000_000L

    @After fun close() { Access.clock = null; Access.resetForTest() }

    private fun counter(who: Staff?) {
        Access.clock = { ms }
        Access.switchCounterMode(true)
        if (who == null) Access.signInOwner() else Access.signIn(who)
    }

    private suspend fun refused(what: String, write: suspend () -> Any?) {
        try { write(); fail("$what went through") } catch (e: CounterRefused) { assertEquals(what, CounterRefused.Why.NOT_ALLOWED, e.why) }
    }

    @Test
    fun `a cashier or a manager writes nothing of the staff or their pay`() = moneyBook { dao, _ ->
        val id = dao.saveStaffIfNameFree(Staff(name = "Test Worker", monthlySalary = 25_000.0))!!
        val pay = dao.insertStaffPaymentAudited(StaffPayment(staffId = id, amount = 500.0, kind = Payroll.ADVANCE, timestamp = MONEY_DAY))
        dao.markAttendance(StaffAttendance(staffId = id, day = Payroll.dayOf(MONEY_DAY), status = Payroll.ABSENT))
        val rows = dao.auditInOrder().size
        for (role in listOf(Role.CASHIER, Role.MANAGER)) {
            counter(Staff(id = 90, name = "Test Till", monthlySalary = 0.0, role = role))
            val row = dao.staffById(id)!!
            refused("$role: an advance") { dao.insertStaffPaymentAudited(StaffPayment(staffId = id, amount = 9_000.0, kind = Payroll.ADVANCE, timestamp = MONEY_DAY)) }
            refused("$role: a payment taken off") { dao.deleteStaffPaymentAudited(pay) }
            refused("$role: a salary") { dao.editStaff(row, row.copy(monthlySalary = 90_000.0)) }
            refused("$role: a salary, by the inner write") { dao.writeStaffEdit(row, row.copy(monthlySalary = 90_000.0), "x") }
            refused("$role: a new worker") { dao.saveStaffIfNameFree(Staff(name = "Another", monthlySalary = 1.0, role = Role.MANAGER)) }
            refused("$role: a day") { dao.markAttendance(StaffAttendance(staffId = id, day = Payroll.dayOf(MONEY_DAY), status = Payroll.LEAVE)) }
            refused("$role: a mark taken off") { dao.clearAttendance(id, Payroll.dayOf(MONEY_DAY)) }
        }
        assertEquals(25_000.0, dao.staffById(id)!!.monthlySalary, 0.0)
        assertEquals(listOf(500.0), dao.staffPaymentsBetween(id, 0, Long.MAX_VALUE).first().map { it.amount })
        assertEquals(Payroll.ABSENT, dao.attendanceOn(id, Payroll.dayOf(MONEY_DAY))!!.status)
        assertEquals("nothing was logged as done", rows, dao.auditInOrder().size)
    }

    @Test
    fun `with the owner's PIN given on the page it goes through, and says who allowed it`() = moneyBook { dao, _ ->
        val id = dao.saveStaffIfNameFree(Staff(name = "Test Worker", monthlySalary = 25_000.0))!!
        counter(Staff(id = 90, name = "Test Till", monthlySalary = 0.0, role = Role.CASHIER))
        dao.insertStaffPaymentAudited(StaffPayment(staffId = id, amount = 500.0, kind = Payroll.ADVANCE, timestamp = MONEY_DAY), Access.OWNER)
        val paid = dao.auditInOrder().last()
        assertEquals("Test Till", paid.user)
        assertEquals("500.00 \u00b7 owner", paid.detail)
        val names = com.innovation313.roshankhata.screens.AuditNames.load(dao, dao.auditInOrder())
        assertEquals("Test Worker", names.paidStaff[paid.refId])
        assertEquals("a guessed PIN's account by its uid", "Test Worker", names.staffByUid[dao.staffById(id)!!.uid])
    }

    @Test
    fun `an owner's form left open past the idle minutes is not the next person's to save`() = moneyBook { dao, _ ->
        val id = dao.saveStaffIfNameFree(Staff(name = "Test Worker", monthlySalary = 25_000.0))!!
        counter(null)
        ms += Access.ELEVATED_IDLE_MS - 1
        dao.insertStaffPaymentAudited(StaffPayment(staffId = id, amount = 100.0, kind = Payroll.ADVANCE, timestamp = MONEY_DAY))
        ms += 1
        refused("the owner's session, over") { dao.insertStaffPaymentAudited(StaffPayment(staffId = id, amount = 100.0, kind = Payroll.ADVANCE, timestamp = MONEY_DAY)) }
        assertTrue(Access.locked)
    }

    @Test
    fun `the log says what was changed, never the PIN or the number`() = moneyBook { dao, _ ->
        val id = dao.saveStaffIfNameFree(Staff(name = "Test Worker", phone = "0300 1234567", monthlySalary = 25_000.0, role = Role.CASHIER, pinHash = "h1", pinSalt = "s1"))!!
        val added = StaffTrail.read(dao.auditInOrder().last().detail!!)!!
        assertEquals(null to 25_000.0, added.salary); assertEquals(null to Role.CASHIER, added.role)
        val row = dao.staffById(id)!!
        dao.editStaff(row, row.copy(name = "New | Name", phone = "0300 7654321", monthlySalary = 45_000.0, role = Role.MANAGER, pinHash = "h2", pinSalt = "s2"))
        val detail = dao.auditInOrder().last().detail!!
        assertFalse(detail, listOf("h2", "s2", "7654321", "1234567").any { it in detail })
        val c = StaffTrail.read(detail)!!
        assertEquals(25_000.0 to 45_000.0, c.salary); assertEquals(Role.CASHIER to Role.MANAGER, c.role)
        assertTrue(c.pin && c.phone); assertEquals("Test Worker>New | Name", c.name); assertNull(c.by)
        val now = dao.staffById(id)!!
        dao.editStaff(now, now.copy(role = null, pinHash = null, pinSalt = null), allowedBy = Access.OWNER)
        val gone = StaffTrail.read(dao.auditInOrder().last().detail!!)!!
        assertEquals(Role.MANAGER to null, gone.role); assertEquals(Access.OWNER, gone.by); assertNull(gone.salary)
        assertNull("any other text is shown as it is", StaffTrail.read("something else"))
    }

    @Test
    fun `an owner's PIN that came meanwhile is not written over by setting the first one`() = moneyBook { dao, _ ->
        assertTrue(Access.setFirstOwnerPin(dao, "246813") != null)
        assertNull(Access.setFirstOwnerPin(dao, "135792"))
        assertTrue(Access.ownerPin(dao)!!.matches("246813"))
        Access.setOwnerPin(dao, "135792")
        assertTrue("a change after the old PIN was given goes on", Access.ownerPin(dao)!!.matches("135792"))
    }
}
