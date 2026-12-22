package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-253: a corrected phone number or note, the total the same, left the old sheet on show (and to be printed from). */
class DocPreviewRefreshTest {

    @Test
    fun `every saved edit draws the sheet again`() {
        val s = paneSource("RecordsPanes.kt")
        assertTrue(s.contains("LaunchedEffect(open, look, version) {"))
        assertTrue(s.between("dao.updateInvoiceWithItems(", ".onFailure").contains("version++"))
    }

    @Test
    fun `a document that fell back to the plain sheet is said`() {
        assertTrue(paneSource("RecordsPanes.kt").contains("if (sheet is InvoicePrint) refused = words.text(W.plain_layout_used)"))
    }
}
