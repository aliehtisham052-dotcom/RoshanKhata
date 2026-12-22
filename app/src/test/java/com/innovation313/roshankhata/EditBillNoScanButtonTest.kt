package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** Correcting a bill offers no Scan button: it did nothing there (22 Dec 2026, P3-06). */
class EditBillNoScanButtonTest {
    @Test fun `the button is gone from the edit form`() {
        assertTrue(PhoneSources.body(PhoneSources.kt("BillsActivity.kt"), "showEditBillDialog").contains("R.id.btnBillScan).visibility = View.GONE"))
    }
}
