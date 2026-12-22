package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-250: these forms closed before their write, so a failure lost everything typed. */
class FormStaysOnFailureTest {

    /** [close] stands after [write] inside the form's own save, and nothing closes it before. */
    private fun closesAfter(save: String, write: String, close: String) {
        val w = save.indexOf(write)
        assertTrue("no $write", w >= 0)
        assertTrue("$close before $write", save.indexOf(close) > w)
    }

    @Test
    fun `a new bill, a new and an edited document`() {
        val s = paneSource("RecordsPanes.kt")
        closesAfter(s.between("savingBill.run(scope) {", "onCancel = closeBill"), "saveBill(dao, b, words)", "adding = false")
        closesAfter(s.between("onSave = { inv, lines ->", "onCancel = closeNew"), "dao.saveInvoiceWithItems(", "adding = null")
        closesAfter(s.between("onSave = { updated, newLines ->", "onCancel = closeEdit"), "dao.updateInvoiceWithItems(", "editingInvoice = null")
    }

    @Test
    fun `a plan's instalment, with how it was paid`() {
        val s = paneSource("RecordsPanes.kt").between("fun pay() {", "val openedAmount")
        closesAfter(s, "dao.recordPlanPayment(", "paying = null")
        assertTrue("never drawer cash unasked (RK-015)", s.contains("method = method, reference = PaymentRef.clean(method, reference)"))
        assertTrue(s.contains("problem = planFailText("))
    }

    @Test
    fun `a scheme and its claim`() {
        val s = paneSource("SchemesPane.kt")
        assertTrue(s.contains(".onSuccess { done() }.onFailure { told = failText(words, it) }"))
        assertTrue(s.contains("writeForm({ adding = false; form = null }) { dao.saveScheme(s) }"))
        assertTrue(s.contains("writeForm({ claiming = null }) { dao.setSchemeClaimAudited(s.id, s.name, value, at, claimBy) }"))
    }

    @Test
    fun `a bill's line keeps its boxes until it is written`() {
        assertTrue(paneSource("BillEdit.kt").contains("keepTyped = true"))
        assertTrue(paneSource("BillForm.kt").contains("if (!keepTyped) { name = \"\""))
    }
}
