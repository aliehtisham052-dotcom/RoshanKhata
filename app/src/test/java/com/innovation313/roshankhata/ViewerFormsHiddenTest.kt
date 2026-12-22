package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** A read-only phone is offered no form it cannot save (22 Dec 2026, RK-138). */
class ViewerFormsHiddenTest {
    @Test fun `the buttons that open a form are hidden on it`() {
        // BaseActivity hides every WRITE_BUTTON after setContentView.
        val buttons = PhoneSource.kotlin("data/ViewerMode.kt").substringAfter("WRITE_BUTTONS = intArrayOf(").substringBefore(")")
        for (id in listOf("fabAddCash", "btnCloseDay", "fabAddCheque", "fabAddPlan")) assertTrue(id, buttons.contains("R.id.$id"))
        assertTrue(PhoneSource.kotlin("BaseActivity.kt").contains("ViewerMode.lockWriteButtons(this)"))
    }

    @Test fun `the ways in beside the buttons are closed too`() {
        val cash = PhoneSource.kotlin("CashbookActivity.kt")
        for (f in listOf("showDayClose", "showDirectionChoice", "confirmDelete"))
            assertTrue(f, PhoneSource.body(cash, f).contains("ViewerMode.refuse(this)) return"))
        val plan = PhoneSource.body(PhoneSource.kotlin("PlansActivity.kt"), "showPlanActions")
        assertTrue("no plan menu", plan.indexOf("ViewerMode.isOn(this)) return") in 0 until plan.indexOf("ChoiceSheet"))
    }
}
