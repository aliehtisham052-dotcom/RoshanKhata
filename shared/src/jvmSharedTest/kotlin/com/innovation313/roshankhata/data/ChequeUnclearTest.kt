package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-086: the entry a cleared cheque wrote names the real way to change it: the cheque goes first, then the entry. */
class ChequeUnclearTest {
    @Test
    fun `the sentence says delete the cheque, then the entry`() {
        val en = StringsFiles.text("values", "entry_linked_cheque")
        assertTrue(en, en.contains("first delete the cheque in Cheques, then delete this entry"))
        for (f in StringsFiles.folders) {
            // Two steps in every language: the delete word stands twice, or the language says "then".
            val s = StringsFiles.text(f, "entry_linked_cheque")
            assertTrue("$f: $s", s.split(",", "،").size >= 2)
        }
    }
}
