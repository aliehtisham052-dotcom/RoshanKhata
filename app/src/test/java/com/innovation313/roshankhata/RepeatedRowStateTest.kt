package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The class behind RK-005 and RK-006 (22 Dec 2026): a layout put on one screen several times gives every copy the same
 * ids, and Android keeps a view's own state by id, so after a turn the last copy's text or tick is on all of them. A row
 * or dialog part that holds a box or a switch with an id of its own must not let Android keep it.
 */
class RepeatedRowStateTest {

    @Test fun `every box of an invoice line keeps nothing of its own`() {
        val row = PhoneDSource.layouts().single { it.name == "item_invoice_editor_row.xml" }.readText()
        val boxes = Regex("""<(EditText|AutoCompleteTextView|CheckBox|Switch)\b[^>]*?@\+id/(\w+)""").findAll(row).map { it.groupValues[2] }.toList()
        assertEquals("a new box in the row must be added to the list in addRow", listOf("etRowName", "etRowQty", "etRowUnit", "etRowRate", "etRowBatch"), boxes)
        assertTrue(PhoneDSource.body(PhoneDSource.kt("InvoiceEditorActivity.kt"), "addRow")
            .contains("listOf(row.name, row.qty, row.unit, row.rate, row.batch).forEach { it.isSaveEnabled = false }"))
    }

    @Test fun `the invoice switches keep nothing of their own`() {
        val code = PhoneDSource.body(PhoneDSource.kt("InvoiceSettingsActivity.kt"), "onCreate")
        assertTrue(code.indexOf("switch.isSaveEnabled = false") in 0 until code.indexOf("setOnCheckedChangeListener"))
    }

    @Test fun `the poster's repeated parts have no box or tick with an id, or stand in a dialog`() {
        // The language rows stand in a sheet that is built anew each time; every other repeated part must have none.
        for (name in listOf("item_poster_show.xml", "item_poster_chip.xml", "item_poster_stock_row.xml", "item_poster_suggest.xml", "item_poster_design.xml")) {
            val xml = PhoneDSource.layouts().single { it.name == name }.readText()
            val kept = Regex("""<[\w.]*(EditText|TextView|CheckBox|Switch|Chip|RadioButton)\b[^>]*?@\+id/(\w+)""").findAll(xml)
                .filter { it.groupValues[1] != "TextView" }.map { it.groupValues[2] }.toList()
            assertEquals(name, emptyList<String>(), kept)
        }
    }
}
