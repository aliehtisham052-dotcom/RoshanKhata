package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** BC-3105 (R2a-47, R2a-46, and R2a-03's place): a plan closed or deleted on the other device while its form stood open here. */
class PlanGoneMeanwhileTest {
    private suspend fun refused(block: suspend () -> Unit): PlanRefused.Why? = try { block(); null } catch (e: PlanRefused) { e.why }

    @Test fun `no instalment lands on a plan that is closed or gone, and nothing is written`() = moneyBook { dao, _ ->
        val c = dao.party("Kamran Test"); dao.gave(c, 9_000.0)
        val closed = dao.insertPlanAudited(PaymentPlan(partyId = c, totalAmount = 9_000.0)); dao.closePlanAudited(closed)
        val gone = dao.insertPlanAudited(PaymentPlan(partyId = c, totalAmount = 9_000.0)); dao.deletePlanAudited(gone)
        for (plan in listOf(closed, gone)) assertEquals(PlanRefused.Why.GONE, refused { dao.recordPlanPayment(plan, c, 1_000.0, 0.0, "Plan", null) })
        assertEquals(9_000.0, dao.liveBalance(c), 0.0)
        assertEquals(0, dao.allInstallmentsForBackup().size)
        assertFalse("closed twice is said as not done", dao.closePlanAudited(closed)); assertFalse(dao.deletePlanAudited(gone))
        dao.reopenPlanAudited(closed)
        assertEquals("opened again it takes one", null, refused { dao.recordPlanPayment(closed, c, 1_000.0, 0.0, "Plan", null) })
    }

    /** 5,000 paid and a deleted 4,000: 1,000 more is 6,000 of 10,000, and the plan stays open. */
    @Test fun `a deleted instalment pays nothing off`() = moneyBook { dao, _ ->
        val c = dao.party("Hina Test"); val plan = dao.insertPlanAudited(PaymentPlan(partyId = c, totalAmount = 10_000.0))
        dao.recordPlanPayment(plan, c, 5_000.0, 0.0, "Plan", null)
        dao.insertInstallment(Installment(planId = plan, amount = 4_000.0, ledgerEntryId = dao.allInstallmentsForBackup().single().ledgerEntryId, isDeleted = true))
        dao.recordPlanPayment(plan, c, 1_000.0, 5_000.0, "Plan", null)
        assertEquals(6_000.0, dao.paidOnPlan(plan), 0.0)
        assertFalse(dao.getPlan(plan)!!.isClosed)
    }
}
