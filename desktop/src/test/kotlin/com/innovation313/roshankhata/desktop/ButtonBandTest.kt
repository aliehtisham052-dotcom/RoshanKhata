package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sums behind what grows with the text on the computer (22 Dec 2026, D01, D09): no button is ever left without room. */
class ButtonBandTest {

    @Test
    fun `buttons that fit stay on one line, else they go on to the next in their order`() {
        assertEquals(listOf(0..2), BandMath.lines(listOf(100, 100, 100), 8, 316))
        assertEquals(listOf(0..1, 2..2), BandMath.lines(listOf(100, 100, 100), 8, 315))
        assertEquals(listOf(0..0, 1..1, 2..2), BandMath.lines(listOf(300, 300, 300), 8, 320))
        assertEquals("one wider than the room still has its line", listOf(0..0, 1..1), BandMath.lines(listOf(400, 50), 8, 320))
        assertEquals(emptyList<IntRange>(), BandMath.lines(emptyList(), 8, 320))
    }

    @Test
    fun `at the normal size a title is shortened as before, with large text it has its own line sooner`() {
        assertEquals("one long word asks for no more than its share", 76, BandMath.startNeeds(300, 900, 512, large = false))
        assertEquals("a short one asks for itself", 40, BandMath.startNeeds(40, 40, 512, large = false))
        assertEquals(179, BandMath.startNeeds(300, 900, 512, large = true))
    }

    @Test
    fun `the rail is what it was up to Large, and never takes the page's room`() {
        for (scale in listOf(0.9f, 1f, 1.15f)) assertEquals(212, railWidth(212, scale, 1093))
        assertEquals(240, railWidth(212, 1.3f, 1093))
        assertEquals("24% of the laptop's window", 262, railWidth(212, 2f, 1093))
        assertEquals("a small window keeps the rail it had", 212, railWidth(212, 2f, 720))
    }

    @Test
    fun `no foot or bar of buttons is a plain Row again, and words' heights may grow`() {
        assertTrue(paneSource("Fluent.kt").substringAfter("fun DialogFrame(").contains("start = footerStart) {"))
        assertTrue(paneSource("PdfPreview.kt").contains("ButtonBand("))
        assertTrue(paneSource("EntryEditor.kt").contains("ButtonBand("))
        assertFalse(paneSource("Panes.kt").contains(".height(36.dp)"))
        assertFalse(paneSource("Panes.kt").contains("modifier = Modifier.height(32.dp)"))
    }
}
