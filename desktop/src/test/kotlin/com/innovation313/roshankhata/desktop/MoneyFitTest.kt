package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Font
import java.awt.image.BufferedImage
import java.io.File

/**
 * A money figure is made smaller before it is ever cut (22 Dec 2026, the audit): "Rs 12,345,678.50" without its last digits
 * reads as another amount. Widths by Java's own fonts, at the two laptop widths and the four text sizes.
 */
class MoneyFitTest {

    private val sizes = listOf(22, 18, 16, 14)

    private fun widths(s: String, scale: Float): List<Int> {
        val g = BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics()
        try {
            return sizes.map { size -> g.font = Font(Font.SANS_SERIF, Font.BOLD, 1).deriveFont(size * scale); g.fontMetrics.stringWidth(s) }
        } finally { g.dispose() }
    }

    @Test
    fun `nine digits fit a dues card at every text size`() {
        // Two cards across the page at large text or on a narrow window, four otherwise (AgingPane): the room inside each.
        for (window in listOf(1093, 1043)) for (scale in listOf(0.85f, 1f, 1.15f, 1.30f)) {
            val across = if (scale >= 1.15f) 2 else 4
            val room = (window - 224 - 48 - 12 * (across - 1)) / across - 28
            val w = widths("Rs 123,456,789", scale)
            val i = firstThatFits(w, room)
            assertTrue("$window at $scale: ${w[i]} in $room", w[i] <= room)
        }
    }

    @Test
    fun `the largest size that fits is taken`() {
        assertEquals(0, firstThatFits(listOf(100, 80, 60), 120))
        assertEquals(1, firstThatFits(listOf(100, 80, 60), 90))
        assertEquals("none fits: the smallest, with its ellipsis", 2, firstThatFits(listOf(100, 80, 60), 20))
    }

    @Test
    fun `the report pages draw their figures by it`() {
        val rel = "src/main/kotlin/com/innovation313/roshankhata/desktop"
        val dir = listOf(File(rel), File("desktop/$rel")).first { it.isDirectory }
        for (page in listOf("AgingPane.kt", "InsightsPane.kt", "ReportPane.kt", "ZakatPane.kt")) {
            val src = dir.resolve(page).readText()
            assertTrue(page, src.contains("MoneyText("))
            assertFalse("$page: a figure of 20 sp or more on a line of its own size", Regex("""Text\(Format\.money[^\n]*fontSize = 2\d\.sp""").containsMatchIn(src))
        }
    }
}
