package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Goods sent back to a supplier ask a PIN and leave a row in Who did what (22 Dec 2026, G-08, P3-10). */
class BatchReturnAuditedTest {
    @Test fun `the form opens only through the gate and writes the audited way`() {
        val s = PhoneSources.code(PhoneSources.kt("ui/BatchReturnDialog.kt"))
        assertTrue(s.contains(") = AccessUi.edit(activity, dao) { form("))
        assertTrue(s.contains("dao.insertEntryWithItemsAudited("))
        assertFalse(s.contains("insertEntryWithItems("))
    }

    @Test fun `what is left is counted again at the write`() {
        val s = PhoneSources.code(PhoneSources.kt("ui/BatchReturnDialog.kt"))
        val write = s.substring(s.indexOf("FormGuard.Pending({"), s.indexOf("dao.insertEntryWithItemsAudited("))
        assertTrue(write.contains("leftInBillUnit") && write.contains("throw MoreThanLeft()"))
    }
}
