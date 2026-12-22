package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** A plan closes on what is in the book, not on what the screen last saw (D-17, 22 Dec 2026): 4,000 and another device's 3,000,
 * then 3,000 here, is 10,000 of 10,000. */
class PlanClosesOnRealSumTest {

    @Test
    fun `the instalment that finishes it closes it, whatever the screen says`() = moneyBook { dao, _ ->
        val p = dao.party("Kamran Test")
        dao.gave(p, 10_000.0)
        val plan = dao.insertPlanAudited(PaymentPlan(partyId = p, totalAmount = 10_000.0))
        dao.recordPlanPayment(plan, p, 4_000.0, 0.0, "Plan", null)
        dao.recordPlanPayment(plan, p, 3_000.0, 4_000.0, "Plan", null)
        assertEquals(false, dao.getPlan(plan)!!.isClosed)
        dao.recordPlanPayment(plan, p, 3_000.0, paidBefore = 4_000.0, entryNote = "Plan", note = null)
        assertEquals(true, dao.getPlan(plan)!!.isClosed)
        assertEquals(10_000.0, dao.paidOnPlan(plan), 0.0)
    }

    @Test
    fun `a screen that thinks more was paid does not close it early`() = moneyBook { dao, _ ->
        val p = dao.party("Kamran Test")
        val plan = dao.insertPlanAudited(PaymentPlan(partyId = p, totalAmount = 10_000.0))
        dao.recordPlanPayment(plan, p, 1_000.0, paidBefore = 9_000.0, entryNote = "Plan", note = null)
        assertEquals(false, dao.getPlan(plan)!!.isClosed)
    }
}
