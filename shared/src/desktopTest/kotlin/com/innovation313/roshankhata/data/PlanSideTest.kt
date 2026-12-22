package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** A plan is money owed to the shop (P2-01, 22 Dec 2026): one for a supplier the shop owes wrote each instalment as money
 * received, so paying him 10,000 of 50,000 made the shop owe 60,000. */
class PlanSideTest {

    private suspend fun refused(block: suspend () -> Unit): PlanRefused.Why? = try { block(); null } catch (e: PlanRefused) { e.why }

    @Test
    fun `a supplier the shop owes gets no plan, and an old one is not added to`() = moneyBook { dao, _ ->
        val s = dao.party("Nayab Seeds", customer = false)
        dao.got(s, 50_000.0)
        assertEquals(PlanRefused.Why.YOU_OWE, refused { dao.insertPlanAudited(PaymentPlan(partyId = s, totalAmount = 50_000.0)) })
        assertEquals(0, dao.allPlansForBackup().size)
        val old = dao.insertPlan(PaymentPlan(partyId = s, totalAmount = 50_000.0))
        assertEquals(PlanRefused.Why.YOU_OWE, refused { dao.recordPlanPayment(old, s, 10_000.0, 0.0, "Plan", null) })
        assertEquals("nothing moved", -50_000.0, dao.liveBalance(s), 0.0)
        assertEquals("the old plan is as it was", dao.getPlan(old), dao.allPlansForBackup().single())
    }

    @Test
    fun `a customer's instalment lowers what he owes`() = moneyBook { dao, _ ->
        val c = dao.party("Kamran Test")
        dao.gave(c, 50_000.0)
        val plan = dao.insertPlanAudited(PaymentPlan(partyId = c, totalAmount = 50_000.0))
        dao.recordPlanPayment(plan, c, 10_000.0, 0.0, "Plan", null)
        assertEquals(40_000.0, dao.liveBalance(c), 0.0)
    }

    @Test
    fun `a plan agreed before the sale is written is allowed, and his instalment is an advance`() = moneyBook { dao, _ ->
        val c = dao.party("Hina Test")
        val plan = dao.insertPlanAudited(PaymentPlan(partyId = c, totalAmount = 9_000.0))
        dao.recordPlanPayment(plan, c, 1_000.0, 0.0, "Plan", null)
        dao.recordPlanPayment(plan, c, 1_000.0, 0.0, "Plan", null)
        assertEquals(-2_000.0, dao.liveBalance(c), 0.0)
    }
}
