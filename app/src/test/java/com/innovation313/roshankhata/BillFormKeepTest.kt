package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A bill being typed comes back when the screen is rebuilt, not only behind the camera (22 Dec 2026, P3-04). */
class BillFormKeepTest {
    @Test fun `the open form is saved and opened again`() {
        val s = PhoneSources.kt("BillsActivity.kt")
        val save = PhoneSources.body(s, "onSaveInstanceState")
        assertTrue(save.contains("openBill?.invoke() ?: reopenBill") && save.contains("STATE_FORM_OPEN"))
        for (keep in listOf("itemKeep", "returnKeep", "labelKeep")) assertTrue(keep, save.contains("$keep.save(outState)"))
        val back = PhoneSources.body(s, "restoreScanState")
        assertTrue(back.contains("reopenBill = kept") && back.contains("supplierId =") && back.contains("totalText ="))
        assertTrue(PhoneSources.body(s, "observe").contains("startNewBill(restore = draft)"))
    }

    @Test fun `a bill being written is not offered again`() {
        val s = PhoneSources.body(PhoneSources.kt("BillsActivity.kt"), "dispatchSaveBill")
        assertTrue(s.indexOf("openBill = null") in 1 until s.indexOf("AppScope.launch"))
    }

    @Test fun `schemes and products keep theirs`() {
        assertTrue(PhoneSources.body(PhoneSources.kt("SchemesActivity.kt"), "onSaveInstanceState").contains("STATE_FORM"))
        assertTrue(PhoneSources.body(PhoneSources.kt("ProductsActivity.kt"), "onSaveInstanceState").contains("formKeep.save(outState)"))
        assertTrue(PhoneSources.body(PhoneSources.kt("ExpiringActivity.kt"), "onSaveInstanceState").contains("returnKeep.save(outState)"))
    }

    @Test fun `a deleted bill keeps its photo for the bin`() {
        val s = PhoneSources.body(PhoneSources.kt("BillsActivity.kt"), "confirmDeleteBill")
        assertFalse(s.contains("clearSupplierBillPhoto") || s.contains("BillPhoto.delete"))
    }
}
