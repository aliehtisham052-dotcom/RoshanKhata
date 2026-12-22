package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A bill line with no name or no quantity keeps the form, and is never saved as 1 unseen (22 Dec 2026, P3-12). */
class BillItemValidationTest {
    @Test fun `save is checked before the form closes`() {
        val s = PhoneSources.body(PhoneSources.kt("BillsActivity.kt"), "showAddItemDialog")
        assertTrue(s.contains("FormGuard.onSave(itemForm)"))
        assertTrue(s.contains("etProduct.error =") && s.contains("etQty.error ="))
        assertTrue(s.contains("qty == null || qty <= 0.0"))
        assertFalse(s.contains("?: 1.0"))
        assertTrue("the one stands in the box", s.contains("etQty.setText(\"1\")"))
    }

    @Test fun `a due day before the bill is refused on a new bill and a corrected one`() {
        val s = PhoneSources.kt("BillsActivity.kt")
        for (fn in listOf("saveBill", "showEditBillDialog")) assertTrue(fn, PhoneSources.body(s, fn).contains("dueBeforeBill(billDate, dueDate)"))
    }
}
