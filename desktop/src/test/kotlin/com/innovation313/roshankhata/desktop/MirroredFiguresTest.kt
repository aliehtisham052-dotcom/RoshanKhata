package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.desktop.gfx.Color
import com.innovation313.roshankhata.desktop.gfx.Paint
import com.innovation313.roshankhata.desktop.gfx.PdfDocument
import com.innovation313.roshankhata.desktop.invoice.Context
import com.innovation313.roshankhata.desktop.invoice.PdfRtl
import com.innovation313.roshankhata.desktop.invoice.ProfileImages
import com.innovation313.roshankhata.words.desktopWords
import java.io.File
import java.nio.file.Files
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-2833: on a right-to-left paper a column of money stands under its last digit, as on an English one. */
class MirroredFiguresTest {

    private val figures = listOf("46,500", "25,600", "9,500", "190")

    /** Where the ink of each figure begins and ends, drawn one under the other in a 200 pt page. */
    private fun edges(rtl: Boolean): List<Pair<Int, Int>> {
        val dir = Files.createTempDirectory("rk-figures").toFile()
        val tag = Locale.forLanguageTag(if (rtl) "ur" else "en")
        val ctx = Context(desktopWords(tag), FileShopSettings(File(dir, "shop.properties")), ProfileImages(File(dir, "pictures")), rtl = rtl, locale = tag)
        val doc = PdfDocument()
        val page = PdfRtl.startPage(ctx, doc, PdfDocument.PageInfo.Builder(200, 200, 1).create())
        val p = Paint().apply { color = Color.BLACK; textSize = 12f; textAlign = Paint.Align.RIGHT; isAntiAlias = true }
        val widest = PdfRtl.widestOf(p, figures)
        figures.forEachIndexed { i, f -> PdfRtl.drawFigure(page.canvas, f, 190f, 40f + i * 40f, p, widest) }
        doc.finishPage(page)
        val img = doc.picture(0, 2f)
        return figures.indices.map { i ->
            val xs = (0 until img.width).filter { x -> (2 * (20 + i * 40) until 2 * (44 + i * 40)).any { y -> img.getRGB(x, y) and 0xFF < 128 } }
            xs.first() to xs.last()
        }
    }

    @Test
    fun `last digits stand in one line whichever way the page reads`() {
        for (rtl in listOf(false, true)) {
            val e = edges(rtl)
            // "0" ends all four; a pixel or two is the letter's own edge.
            assertTrue("rtl $rtl: $e", e.maxOf { it.second } - e.minOf { it.second } <= 2)
        }
        // The widest figure keeps its place: at the page's far edge from the reading start, 10 pt in.
        val mirrored = edges(true)
        assertTrue("$mirrored", mirrored[0].first in 18..26)
        assertEquals("no figure crosses the edge", true, mirrored.all { it.first >= 18 })
    }

    /** Where the ink of each figure ends in the last column of a [TablePrint] sheet (at two points a pixel's half). */
    private fun tableEnds(rtl: Boolean): List<Pair<Int, Int>> {
        val was = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag(if (rtl) "ur" else "en"))
        try {
            val sheet = TablePrint(rtl, "Sample Shop", "Test", listOf("", ""), figures.map { listOf("", it) }) { _, _ -> "" }
            val img = java.awt.image.BufferedImage(1190, 1684, java.awt.image.BufferedImage.TYPE_INT_RGB)
            val g = img.createGraphics()
            g.color = java.awt.Color.WHITE
            g.fillRect(0, 0, img.width, img.height)
            g.scale(2.0, 2.0)
            val paper = java.awt.print.Paper().apply { setSize(595.0, 842.0); setImageableArea(0.0, 0.0, 595.0, 842.0) }
            sheet.print(g, java.awt.print.PageFormat().apply { this.paper = paper }, 0)
            g.dispose()
            // The first row's baseline is 140 points down, each next one 22 lower.
            return figures.indices.map { i ->
                val rows = 2 * (131 + 22 * i) until 2 * (140 + 22 * i)
                val xs = (0 until img.width).filter { x -> rows.any { y -> img.getRGB(x, y) and 0xFF < 128 } }
                xs.first() to xs.last()
            }
        } finally { Locale.setDefault(was) }
    }

    /** BC-2852: the computer's own sheets (statement, register, report, tables) place a figure by the same rule. */
    @Test
    fun `the computer's sheets keep last digits in one line too`() {
        for (rtl in listOf(false, true)) {
            val e = tableEnds(rtl)
            assertTrue("rtl $rtl: $e", e.maxOf { it.second } - e.minOf { it.second } <= 2)
        }
    }

    @Test
    fun `every column of figures on a sheet gives its widest`() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "app/src/main").isDirectory }
        val here = File(root, "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop")
        for (name in listOf("StatementPrint.kt", "RegisterPrint.kt", "ReportPrint.kt")) {
            val bare = File(here, name).readLines().filter { "end = true" in it && "Format." in it && "widest" !in it }
            assertEquals("$name: $bare", 0, bare.size)
        }
        for (name in listOf("RegisterReport.kt", "LedgerReport.kt", "InspectorReport.kt")) {
            val text = File(root, "app/src/main/java/com/innovation313/roshankhata/data/$name").readText()
            assertTrue(name, "PdfRtl.figureStart(" in text)
        }
    }
}
