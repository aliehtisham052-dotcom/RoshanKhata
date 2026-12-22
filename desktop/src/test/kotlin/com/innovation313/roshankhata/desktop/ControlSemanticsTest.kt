package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-232, RK-284, RK-285, RK-287: what a screen reader is told on the money pages. */
class ControlSemanticsTest {

    @Test
    fun `a row that shows it is chosen also says it`() {
        val records = paneSource("RecordsPanes.kt")
        assertTrue("an open bill", records.contains("press(selected = open == b.id)"))
        assertTrue("the open document", records.contains(".press(selected = on)"))
        assertTrue("the match Enter takes", paneSource("CounterSalePane.kt").contains(".press(selected = on)"))
        assertTrue("the printer in use", paneSource("ThermalReceipt.kt").contains("press(Look.ctl, selected = on)"))
    }

    @Test
    fun `the printer alone has its words as a name`() {
        assertTrue(paneSource("CounterSalePane.kt").substringAfter("private fun PrintAndComplete(").contains("name = word(W.pos_post_and_print)"))
    }

    @Test
    fun `no box of the ticket is spoken as a bare nought`() {
        val s = paneSource("CounterSalePane.kt")
        for (box in listOf("line.qty", "line.rate", "line.discount", "p.amount")) {
            val call = s.lines().dropWhile { !it.contains("FluentField($box,") }.take(3).joinToString(" ")
            assertTrue(box, call.contains("placeholder = word("))
        }
    }

    @Test
    fun `ticks are joined to their words and results speak by themselves`() {
        for (name in listOf("BillForm.kt", "CounterSettings.kt", "InvoiceForm.kt")) assertFalse(name, Regex("""[^.\w]Checkbox\(""").containsMatchIn(paneSource(name)))
        assertTrue(paneSource("CounterSettings.kt").contains("TickRow("))
        assertTrue(paneSource("InvoiceForm.kt").contains("toggleable(on, role = Role.Switch"))
        assertTrue(paneSource("CounterSalePane.kt").contains("liveRegion = LiveRegionMode.Polite"))
        // Red words beside a Save are said at once, not only drawn.
        assertEquals(emptyList<String>(), MONEY_PANES.filter { paneSource(it).contains("problem?.let { Text(") })
    }

    @Test
    fun `the main button is the accent by night too`() {
        for (name in listOf("BillEdit.kt", "BillForm.kt", "InvoiceForm.kt")) assertFalse(name, Regex("""FillButton\([^\n]*brandGreen""").containsMatchIn(paneSource(name)))
        assertFalse(paneSource("RateListPane.kt").contains("brandGreen"))
    }
}
