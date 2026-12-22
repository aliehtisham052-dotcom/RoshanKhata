package com.innovation313.roshankhata.desktop

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The label's place on its paper, the A4 sheet as it always was, and a roll one label to a page. */
class LabelPaperTest {
    private val mm = 72.0 / 25.4

    @Test
    fun `the A4 sheet is the same four by eleven, inside the page`() {
        val a = LabelPaper.A4
        assertEquals(44, a.perPage); assertEquals(1, a.pages(44)); assertEquals(2, a.pages(45)); assertEquals(0, a.pages(0))
        assertEquals((595.0 - 200 * mm) / 2, a.at(0).first, 1e-9)
        assertEquals((842.0 - 275 * mm) / 2 + 25 * mm, a.at(4).second, 1e-9)
        val (x, y) = a.at(43)
        assertTrue(x + a.w <= 595.0 && y + a.h <= 842.0)
    }

    @Test
    fun `a roll is one label a page, never made larger`() {
        val r = LabelPaper.ROLL_50_25
        assertEquals(7, r.pages(7)); assertEquals(0.0 to 0.0, r.at(0))
        assertEquals("the driver's own label", 1.0, r.fit(50 * mm, 25 * mm), 1e-9)
        assertEquals("a driver left on A4", 1.0, r.fit(595.0, 842.0), 1e-9)
        val s = r.fit(46 * mm, 25 * mm)
        assertEquals("a printer with a margin", 0.92, s, 1e-9)
        for (p in LabelPaper.entries.filter { it.roll }) assertTrue(p.fit(38 * mm, 20 * mm) * p.w <= 38 * mm + 1e-6)
    }

    @Test
    fun `how many of each`() {
        assertEquals(1, LabelPaper.copies("1", 30)); assertEquals(12, LabelPaper.copies(" ۱۲ ", 30))
        for (bad in listOf("", "0", "-1", "2.5", "100", "x")) assertNull(bad, LabelPaper.copies(bad, 1))
        assertNull("more than a roll at one slip", LabelPaper.copies("99", 500))
    }

    @Test
    fun `the last one used is remembered, a spoiled note is the A4 sheet`() {
        val dir = Files.createTempDirectory("rk-label").toFile()
        assertEquals(LabelPaper.A4, LabelPaper.last(dir))
        LabelPaper.keep(dir, LabelPaper.ROLL_40_30)
        assertEquals(LabelPaper.ROLL_40_30, LabelPaper.last(dir))
        java.io.File(dir, "label_paper.txt").writeText("ROLL_9_9")
        assertEquals(LabelPaper.A4, LabelPaper.last(dir))
        dir.deleteRecursively()
    }
}
