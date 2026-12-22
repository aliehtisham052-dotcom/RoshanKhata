package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-167, RK-119, RK-121: sentences that must agree with what the code does. */
class StringsMatchBehaviourTest {
    @Test
    fun `nothing the bin keeps is called final`() {
        for (k in listOf("delete_invoice_confirm", "delete_bill_confirm", "delete_entry_confirm", "delete_entry_message", "bill_deleted")) {
            val en = StringsFiles.text("values", k)
            assertTrue("$k: $en", en.contains("Recycle Bin") && en.contains("30 days"))
            assertFalse("$k: $en", en.contains("cannot be restored"))
            for (f in StringsFiles.folders) assertTrue("$f $k", StringsFiles.text(f, k).contains("30"))
        }
        for (f in StringsFiles.folders) assertTrue("$f names the document", StringsFiles.text(f, "delete_invoice_confirm").contains("%1\$s"))
    }

    @Test
    fun `the report chips count days, not a calendar week`() {
        for (f in StringsFiles.folders) {
            assertTrue(f, StringsFiles.text(f, "range_7_days").contains("7"))
            assertTrue(f, StringsFiles.text(f, "range_30_days").contains("30"))
        }
    }

    @Test
    fun `the profit note follows the cost rule`() {
        val en = StringsFiles.text("values", "insights_profit_note")
        assertTrue(en, en.contains("cost price you wrote on the product"))
        assertFalse(en, en.contains("batch"))
        assertTrue(StringsFiles.text("values", "srep_expenses").contains("staff pay"))
        for (k in listOf("insights_up", "insights_down")) assertTrue(StringsFiles.text("values", k).contains("the same days last month"))
    }
}
