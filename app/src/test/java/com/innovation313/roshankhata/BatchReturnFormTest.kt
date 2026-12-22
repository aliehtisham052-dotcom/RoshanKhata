package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The send-back form stays until it is written, and its filled boxes say what they are (22 Dec 2026, P3-11). */
class BatchReturnFormTest {
    @Test fun `nothing closes the form before the write`() {
        val s = PhoneSources.code(PhoneSources.kt("ui/BatchReturnDialog.kt"))
        assertTrue(s.contains("FormGuard.onSaveWrite(dlg") && s.contains("FormGuard.guard(activity, dlg"))
        assertFalse(s.contains("dlg.dismiss()"))
    }

    @Test fun `both boxes have a label of their own`() {
        val l = PhoneSources.layout("dialog_batch_return")
        for (id in listOf("etReturnQty", "etReturnRate")) assertTrue(id, l.contains("android:labelFor=\"@+id/$id\""))
    }
}
