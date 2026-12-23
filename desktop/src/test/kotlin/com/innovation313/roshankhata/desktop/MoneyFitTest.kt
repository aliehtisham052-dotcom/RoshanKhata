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
        assertEquals("none fits: the smallest, made smaller still (wholeSize)", 2, firstThatFits(listOf(100, 80, 60), 20))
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

    /** The rule of both platforms (23 Dec 2026, BC-2583): never an ellipsis in a money figure. */
    @Test
    fun `where even the smallest size does not fit the figure is drawn smaller, whole`() {
        val sizes = listOf(22, 18, 16, 14)
        assertEquals(22f, wholeSize(sizes, listOf(100, 82, 73, 64), 100), 0f)
        assertEquals(16f, wholeSize(sizes, listOf(100, 82, 73, 64), 75), 0f)
        val least = wholeSize(sizes, listOf(100, 82, 73, 64), 40)
        assertTrue("$least", least < 14f && 64 * least / 14f <= 40f)
        assertTrue("never nothing", wholeSize(sizes, listOf(9000, 9000, 9000, 9000), 1) >= 1f)
        val fn = DeskSource.of("DeskKit.kt").substringAfter("fun MoneyText(").substringBefore("\n}\n")
        assertTrue(!fn.contains("Ellipsis") && fn.contains("figureLtr(text)"))
    }

    /** S-08 (BC-2585): "+ Rs 7,450" stood as "Rs 7,450 +" in the Urdu cashbook and cash flow. */
    @Test
    fun `a sign stays before its figure in a right-to-left window`() {
        val was = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.ENGLISH)
            assertEquals("as it was in English", "+ Rs 7,450", figureLtr("+ Rs 7,450"))
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("ur"))
            for (f in listOf("+ Rs 7,450", "\u2212 Rs 3,200", "+Rs 20,000")) {
                val said = figureLtr(f)
                val runs = java.text.Bidi(said, java.text.Bidi.DIRECTION_RIGHT_TO_LEFT)
                val at = said.indexOf(f)
                assertTrue(f, at >= 0 && (at until at + f.length).all { runs.getLevelAt(it) % 2 == 0 })
                val plain = java.text.Bidi(f, java.text.Bidi.DIRECTION_RIGHT_TO_LEFT)
                assertTrue("the fault was real: $f", plain.getLevelAt(0) % 2 == 1)
            }
            val words = "2 \u0627\u0646\u062f\u0631\u0627\u062c\u0627\u062a"
            assertEquals("a figure with a word of the language is left to it", words, figureLtr(words))
        } finally {
            java.util.Locale.setDefault(was)
        }
        // A cheque's and a bill's number the same: "#000123" stood as "000123#".
        for (f in listOf("ChequesPane.kt", "RecordsPanes.kt"))
            assertEquals(f, 0, Regex("""let \{ "[^"]*#\${'$'}it" }(?!\.orEmpty)""").findAll(DeskSource.of(f)).count())
        val bare = Regex("""\(if \([^)]*\) "[+\u2212] ?" else [^)]*\) \+ Format\.money""")
        for (f in listOf("CashbookPane.kt", "InvoiceForm.kt", "InsightsPane.kt", "CounterExtras.kt"))
            assertEquals(f, emptyList<String>(), DeskSource.of(f).lines().filter { bare.containsMatchIn(it) && "ltr(" !in it && "MoneyText(" !in it && !it.trim().startsWith("(if (e.isIncome)") }.map { it.trim() })
    }
}
