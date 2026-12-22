package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.CounterDraft
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.data.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-2204: a scan is a scan wherever the cursor stands, and typing by hand never is. */
class ScanBurstTest {
    private val code = "6291041500213"
    private fun product(id: Long, name: String, barcode: String?) = Product(id = id, name = name, nameKey = name.lowercase(), normalisedName = name.lowercase(), barcode = barcode, salePrice = 100.0)

    /** [text] typed [gap] ms apart, then Enter [enter] ms after. */
    private fun type(text: String, gap: Long, enter: Long = gap, b: ScanBurst = ScanBurst(), from: Long = 1_000L): String? {
        var at = from
        text.forEachIndexed { i, ch -> if (i > 0) at += gap; b.key(ch, at) }
        return b.end(at + enter)
    }

    @Test
    fun `scanners fast and slow are read, hands are not`() {
        for (gap in listOf(0L, 1L, 8L, 20L, 35L)) assertEquals("$gap ms", code, type(code, gap))
        for (gap in listOf(60L, 80L, 150L, 400L)) assertNull("$gap ms", type(code, gap))
        assertNull("a hand's Enter after a fast run", type(code, 5, enter = 300))
        assertNull("too short: a quantity", type("12345", 5))
        assertEquals("letters and dashes", "AB-1203", type("AB-1203", 5))
    }

    @Test
    fun `a key held down is not a scan`() {
        assertNull(type("0000000000", 33))
        assertNull(type("1000000000", 33))
    }

    @Test
    fun `typing before it is not part of it, and the run starts where the scanner began`() {
        val b = ScanBurst()
        assertTrue(b.key('5', 1_000))
        assertTrue("the scan's first digit", b.key('6', 2_000))
        var at = 2_000L
        code.drop(1).forEach { at += 5; assertEquals(false, b.key(it, at)) }
        assertEquals(code, b.end(at + 5))
        assertNull("used once", b.end(at + 6))
    }

    @Test
    fun `the box gets back what it held`() {
        val d = CounterDraft()
        val line = d.add(product(1, "Test Soap", code), qty = 3.0)
        d.addPayment(PaymentMethod.CASH, 200.0)
        d.discount = "5"
        val was = d.snapshot()
        val boxes = CounterBoxes.of(d)
        line.qty += code; d.payments[0].amount = code; d.discount = "5$code"
        boxes.putBack()
        assertEquals(was, d.snapshot())
    }

    @Test
    fun `the code finds its own product and no other`() {
        val soap = product(1, "Test Soap", code); val us = product(2, "Test Tea", "0036000291452"); val name = product(3, "Item 6291041500213", null)
        val all = listOf(name, soap, us)
        assertEquals(1L, ScanBurst.product(all, code)!!.id)
        assertEquals("through a Persian keyboard", 1L, ScanBurst.product(all, "۶۲۹۱۰۴۱۵۰۰۲۱۳")!!.id)
        assertEquals("twelve digits", 2L, ScanBurst.product(all, "036000291452")!!.id)
        assertNull("only in a name", ScanBurst.product(listOf(name), code))
        assertNull(ScanBurst.product(all, "6291041500214"))
    }

    @Test
    fun `the sounds are short, different and start and end in silence`() {
        val good = Beeper.sound(true); val bad = Beeper.sound(false)
        assertEquals(22_050 * 70 / 1000 * 2, good.size)
        assertTrue(bad.size > good.size * 3)
        for (s in listOf(good, bad)) assertEquals(0, s[0].toInt() or s[1].toInt() or s[s.size - 1].toInt() or s[s.size - 2].toInt())
    }

    @Test
    fun `the page asks it before its own keys`() {
        val s = paneSource("CounterSalePane.kt").between("val pageKeys = ", "e.key == Key.F2")
        assertTrue(s.contains("scan.end(at)") && s.contains("getMostRecentEventTime()"))
        assertTrue(paneSource("CounterSalePane.kt").between("fun scanned(", "ring(exact)").contains("putBack()"))
    }
}
