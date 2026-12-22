package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-166 (22 Dec 2026): Send said "none saved for this party", but it reads the number on the document, so a number added to the khata changed nothing. */
class InvoiceNoPhoneWordsTest {
    @Test fun `a document with no number says so and opens itself`() {
        val screen = PhoneDSource.kt("InvoicesActivity.kt")
        assertTrue(PhoneDSource.body(screen, "sendPdfToCustomer").contains("sayNoPhone(full)"))
        assertFalse(screen.contains("R.string.no_phone_number"))
        val say = PhoneDSource.body(screen, "sayNoPhone")
        assertTrue(say.contains("R.string.doc_no_phone") && say.contains("R.string.edit") && say.contains("openEditor(doc.id)"))
        assertTrue("a converted one offers no Edit that would refuse", say.contains("DocActions.canEdit(doc.status)"))
    }
}
