package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** An instalment moves the drawer only when it came in cash (A-08, 22 Dec 2026), and a transfer keeps its number. */
class PlanPaymentMethodTest {

    private fun instalment(method: String, reference: String?, inDrawer: Double, kept: String?) = moneyBook { dao, _ ->
        val p = dao.party("Kamran Test")
        dao.gave(p, 1_000.0, MONEY_DAY - 10)
        val plan = dao.insertPlanAudited(PaymentPlan(partyId = p, totalAmount = 1_000.0))
        val id = dao.recordPlanPayment(plan, p, 300.0, 0.0, "Plan", null, now = MONEY_DAY, method = method, reference = reference)
        assertEquals(inDrawer, dao.khataCashBetween(false, MONEY_DAY - 1, MONEY_DAY), 0.0)
        assertEquals(method to kept, dao.getEntry(id)!!.let { it.paymentMethod to it.paymentRef })
        assertEquals(700.0, dao.liveBalance(p), 0.0)
    }

    @Test fun `by bank it is not in the drawer`() = instalment(PaymentMethod.BANK, " TRX-55 ", 0.0, "TRX-55")
    @Test fun `in cash it is`() = instalment(PaymentMethod.CASH, "ignored", 300.0, null)
}
