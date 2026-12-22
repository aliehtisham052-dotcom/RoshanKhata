package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Adding or changing a line of a saved bill asks for the right to change the book, as on the computer (22 Dec 2026, H4-11). */
class BillLineGateParityTest {
    @Test fun `both forms open only through the gate`() {
        val s = PhoneSources.code(PhoneSources.kt("BillsActivity.kt"))
        val writes = Regex("dao\\.saveBillLine\\(").findAll(s).toList()
        assertEquals(2, writes.size)
        for (w in writes) {
            val form = s.lastIndexOf("showAddItemDialog", w.range.first)
            assertTrue(s.substring(form - 60, form).contains("AccessUi.edit(this, dao) {"))
        }
    }
}
