package com.innovation313.roshankhata.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** Who did what names the one who closed a shift, and whose it was (H4-14); a shift refused says why as a kind (S1-30, 22 Dec 2026). */
class ShiftClosedByOtherTest {

    @After fun out() = Access.resetForTest()

    @Test
    fun `a manager closing a cashier's shift`() = moneyBook { dao, _ ->
        val shift = dao.openShift(Shift(user = "Test Cashier", openingFloat = 500.0))
        dao.closeShift(shift, 500.0, null)
        val row = dao.auditInOrder().single { it.action == AuditAction.SHIFT_CLOSED }
        assertEquals("the owner closed it, and it was hers", Access.OWNER to "0.00 Test Cashier", row.user to row.detail)
    }

    @Test
    fun `refusals are kinds`() = moneyBook { dao, _ ->
        suspend fun why(block: suspend () -> Unit) = try { block(); null } catch (e: ShiftRefused) { e.why }
        val shift = dao.openShift(Shift(user = null, openingFloat = 500.0))
        assertEquals(ShiftRefused.Why.ALREADY_OPEN, why { dao.openShift(Shift(user = null, openingFloat = 1.0)) })
        assertEquals(ShiftRefused.Why.REASON_NEEDED, why { dao.closeShift(shift, 480.0, null) })
        assertEquals(null, why { dao.closeShift(shift, 480.0, "change given") })
        assertEquals("-20.00", dao.auditInOrder().single { it.action == AuditAction.SHIFT_CLOSED }.detail)
    }
}
