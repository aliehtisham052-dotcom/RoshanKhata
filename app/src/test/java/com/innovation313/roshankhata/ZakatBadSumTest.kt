package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.ZakatBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-181: a box that cannot be read, or holds a minus, gives no figure; it counted as nought. */
class ZakatBadSumTest {

    @Test fun `figures, sums and an empty box are read`() {
        assertEquals(ZakatBox.Figure(0.0), ZakatBox.of(""))
        assertEquals(ZakatBox.Figure(900_000.0), ZakatBox.of("900000"))
        assertEquals(ZakatBox.Figure(5200.0), ZakatBox.of("5000+200"))
        assertEquals(ZakatBox.Figure(300.0), ZakatBox.of("-500+800"))
    }

    @Test fun `what cannot be read is never nought`() {
        assertEquals(ZakatBox.Unreadable, ZakatBox.of("5000++200"))
        assertEquals(ZakatBox.Unreadable, ZakatBox.of("5.0.0"))
        assertEquals(ZakatBox.BelowZero, ZakatBox.of("-50000"))
        assertEquals(ZakatBox.TooBig, ZakatBox.of("99999999999999999"))
        // Still being typed: no figure yet, and no red line.
        assertEquals(ZakatBox.Unfinished, ZakatBox.of("5000+"))
        assertEquals(ZakatBox.Unfinished, ZakatBox.of("5000\u00d7"))
        assertEquals(ZakatBox.Unfinished, ZakatBox.of("-"))
    }

    @Test fun `the page shows a dash for both figures then`() {
        val sum = BatchSource.body(BatchSource.code("ZakatActivity.kt"), "recalculate")
        val bad = sum.substringAfter("if (cashStock == null) {").substringBefore("return")
        assertTrue(bad.contains("tvWealth.text = dash") && bad.contains("tvZakatDue.text = dash"))
    }

}
