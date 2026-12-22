package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Test

/** A staff payment typed wrong can be seen and taken off (P5-10, 22 Dec 2026): 50,000 for 5,000 kept the month overpaid for good. */
class StaffPaymentRemoveTest {

    @Test
    fun `seen, removed once, and out of the drawer`() = moneyBook { dao, _ ->
        val a = dao.saveStaffIfNameFree(Staff(name = "Test Worker", monthlySalary = 20_000.0))!!
        val b = dao.saveStaffIfNameFree(Staff(name = "Other Worker", monthlySalary = 20_000.0))!!
        val wrong = dao.insertStaffPaymentAudited(StaffPayment(staffId = a, amount = 50_000.0, kind = StaffMath.ADVANCE, timestamp = MONEY_DAY))
        val right = dao.insertStaffPaymentAudited(StaffPayment(staffId = a, amount = 5_000.0, kind = StaffMath.ADVANCE, timestamp = MONEY_DAY + 1))
        dao.insertStaffPaymentAudited(StaffPayment(staffId = b, amount = 70.0, kind = StaffMath.SALARY, timestamp = MONEY_DAY))
        suspend fun seen() = dao.staffPaymentsBetween(a, MONEY_DAY, MONEY_DAY + 10).first().map { it.id }
        assertEquals(listOf(right, wrong), seen())
        assertEquals(true, dao.deleteStaffPaymentAudited(wrong))
        assertEquals("once", false, dao.deleteStaffPaymentAudited(wrong))
        assertEquals(listOf(right), seen())
        assertEquals(5_070.0, dao.staffPaidBetween(MONEY_DAY - 1, MONEY_DAY + 10), 0.0)
        assertEquals("50,000.00", dao.auditInOrder().single { it.action == AuditAction.STAFF_PAY_DELETED }.detail)
    }
}
