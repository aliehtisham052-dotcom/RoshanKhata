package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-301: the good-batch chip on the inspector's register means "not expired", never "date of arrival". */
class InspectorStatusWordTest {
    @Test
    fun `the chip cannot be read as an arrival`() {
        assertEquals("Not expired", StringsFiles.text("values", "pdf_insp_status_ok"))
        assertEquals("मियाद बाकी है", StringsFiles.text("values-hi", "pdf_insp_status_ok"))
        assertEquals("মেয়াদ আছে", StringsFiles.text("values-bn", "pdf_insp_status_ok"))
    }

    @Test
    fun `an heir's open door names the button that closes it, and a restore names the day`() {
        for (k in listOf("waris_state_open_now", "waris_asked_open_body")) {
            assertFalse(StringsFiles.text("values", k).contains("Refuse to close"))
            for (f in StringsFiles.folders) assertTrue("$f $k", StringsFiles.text(f, k).contains(StringsFiles.text(f, "waris_refuse")))
        }
        assertFalse(StringsFiles.text("values-in", "snapshot_restore_title").contains("hari ini"))
    }
}
