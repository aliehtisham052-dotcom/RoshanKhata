package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A plan's payments are written as money received (22 Dec 2026): made for a supplier the shop owes, each one made the debt
 * grow (RK-002). And each was booked as drawer cash, whatever way it came (RK-015).
 */
class PlanOwedOnlyTest {
    private val plans = PhoneSource.kotlin("PlansActivity.kt")

    @Test fun `nobody the shop owes is offered, and one typed is refused in words before the write`() {
        val form = PhoneSource.body(plans, "showAddPlanDialog")
        assertTrue(form.contains("if (it.isCustomer) !Money.isNegative(it.balance) else Money.isPositive(it.balance)"))
        val refused = form.indexOf("if (Money.isNegative(party.balance))")
        assertTrue("refused before the write", refused in 0 until form.indexOf("dao.insertPlanAudited(plan)"))
        assertTrue(PhoneSource.body(plans, "noDebtWords").contains("R.string.plan_you_owe_them"))
    }

    @Test fun `a customer who owes nothing yet may have a plan, and the form says so`() {
        val form = PhoneSource.body(plans, "showAddPlanDialog")
        assertTrue(form.contains("tvOwes.setText(R.string.plan_owes_nothing)"))
        assertFalse("a balance of nought is not refused", form.contains("!Money.isPositive(party.balance)"))
    }

    @Test fun `the book's own refusal is said in words by both forms`() {
        assertTrue(PhoneSource.body(plans, "sayFailed").contains("is PlanRefused"))
        assertTrue(PhoneSource.body(plans, "showAddPlanDialog").contains("onFailed = { sayFailed(it)"))
        assertTrue(PhoneSource.body(plans, "showRecordPaymentDialog").contains("onFailed = { sayFailed(it)"))
    }

    @Test fun `an instalment asks how it came and hands it on with its reference`() {
        val form = PhoneSource.body(plans, "showRecordPaymentDialog")
        assertTrue(form.contains("R.id.paymentMethodSection).visibility = View.VISIBLE"))
        assertTrue("Cash ticked first", form.contains("?: R.id.chipCash)"))
        val write = PhoneSource.body(plans, "paymentWrite")
        assertTrue(write.contains("method = method") && write.contains("reference = PaymentRef.clean(method, reference)"))
    }

    @Test fun `closing asks first with the figures, and a closed plan with money left opens again`() {
        val close = PhoneSource.body(plans, "closePlan")
        assertTrue(close.indexOf("R.string.plan_close_confirm") in 0 until close.indexOf("dao.closePlanAudited(plan.id)"))
        assertTrue(plans.contains("if (plan.leftToPay) add(ChoiceSheet.Option(getString(R.string.plan_reopen)"))
        val cheque = PhoneSource.body(PhoneSource.kotlin("ChequesActivity.kt"), "confirmDelete")
        assertTrue(cheque.indexOf("R.string.cheque_delete_confirm") in 0 until cheque.indexOf("dao.deleteChequeAudited"))
        assertFalse(PhoneSource.body(PhoneSource.kotlin("ChequesActivity.kt"), "showChequeActions").contains("ChequeAudited"))
    }
}
