package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-086, B-10: the entry a cleared cheque wrote names the button that undoes it, by its own words in every language. */
class ChequeUnclearTest {
    @Test
    fun `the sentence names the button`() {
        for (f in StringsFiles.folders) {
            val s = StringsFiles.text(f, "entry_linked_cheque")
            assertTrue("$f: $s", s.contains(StringsFiles.text(f, "cheque_take_back")))
        }
    }

    @Test
    fun `the question names its two buttons, the customer and the sum`() {
        for (f in StringsFiles.folders) {
            val s = StringsFiles.text(f, "cheque_take_back_message")
            for (part in listOf(StringsFiles.text(f, "cheque_reopen"), StringsFiles.text(f, "mark_bounced"), "%1\$s", "%2\$s")) assertTrue("$f: $s lacks $part", s.contains(part))
        }
    }

    @Test
    fun `the delete-shop question counts customers and suppliers, as its figure does`() {
        // D-06: 40 customers and 6 suppliers were "46 customers".
        for (k in listOf("business_delete_confirm_body", "business_delete_confirm_body_pc")) assertTrue(StringsFiles.text("values", k).contains("%1\$d customers and suppliers"))
        for (f in StringsFiles.folders) assertFalse(f, StringsFiles.text(f, "business_delete_confirm_body") == StringsFiles.text(f, "business_delete_confirm_body_pc"))
    }
}
