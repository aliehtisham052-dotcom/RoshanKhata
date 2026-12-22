package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.awt.print.PageFormat
import java.awt.print.Paper

/**
 * An A4 sheet stays whole on whatever paper the printer holds (22 Dec 2026, the audit): scaled by the width alone, the last
 * lines of a page fell below what Letter paper prints.
 */
class PaperFitTest {

    private fun format(w: Double, h: Double, margin: Double) = PageFormat().apply {
        paper = Paper().apply { setSize(w, h); setImageableArea(margin, margin, w - 2 * margin, h - 2 * margin) }
    }

    private val papers = mapOf("A4" to (595.0 to 842.0), "A5" to (420.0 to 595.0), "Letter" to (612.0 to 792.0), "Legal" to (612.0 to 1008.0))

    @Test
    fun `the whole sheet lands inside the printable area of each paper`() {
        for ((name, size) in papers) {
            val f = format(size.first, size.second, 12.0)
            val g = BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB).createGraphics()
            try {
                PaperScale.apply(g, f)
                val sheet = g.transform.createTransformedShape(java.awt.geom.Rectangle2D.Double(0.0, 0.0, PaperScale.A4_W, PaperScale.A4_H)).bounds2D
                assertTrue("$name left", sheet.minX >= f.imageableX - 0.01)
                assertTrue("$name right", sheet.maxX <= f.imageableX + f.imageableWidth + 0.01)
                assertTrue("$name foot", sheet.maxY <= f.imageableY + f.imageableHeight + 0.01)
            } finally { g.dispose() }
        }
    }

    @Test
    fun `the app's own A4 pages keep their size`() {
        val a4 = StatementPrint.a4()
        assertEquals(1.0, PaperScale.of(a4.imageableWidth, a4.imageableHeight), 0.0001)
    }
}
