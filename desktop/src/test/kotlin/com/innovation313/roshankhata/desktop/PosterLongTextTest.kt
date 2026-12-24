package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.desktop.gfx.TextPaint
import com.innovation313.roshankhata.desktop.poster.PosterKit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-275, W4-18 and W4-35 (22 Dec 2026): a long line ran out of its pill, and an emoji was cut in half for the seal. */
class PosterLongTextTest {
    private fun paint() = TextPaint().apply { textSize = 38f }

    @Test fun `a message longer than its panel keeps its lines and says it was cut`() {
        var cut = false
        val made = PosterKit.fitBlock("Kamran and Hina welcome you all ".repeat(10), paint(), 780, false, 2, 26f) { cut = true }
        assertTrue("${made.lineCount} lines", made.lineCount <= 2)
        assertTrue(cut)
    }

    /** S-10 (BC-2589): the drawing knew, the page never said. */
    @Test fun `the page says when the message was cut`() {
        assertTrue(DeskSource.of("poster/PosterDraw.kt").contains("page.messageCut, page.titleCut, page.addressCut"))
        val pane = DeskSource.of("PosterPane.kt")
        assertTrue(pane.contains("messageCut = d.messageCut; titleCut = d.titleCut; addressCut = d.addressCut"))
        assertTrue(pane.contains("if (messageCut) StatusText(word(W.poster_message_cut), bad = true)"))
    }

    @Test fun `a short one is as it was`() {
        var cut = false
        assertEquals(1, PosterKit.fitBlock("Welcome", paint(), 780, false, 2, 26f) { cut = true }.lineCount)
        assertFalse(cut)
    }

    @Test fun `the cut falls after a word and never inside an emoji`() {
        assertEquals("New stock\u2026", PosterKit.shortened("New stock today", 12))
        assertEquals("ab\u2026", PosterKit.shortened("ab\uD83C\uDF3Ecd", 3))
    }

    @Test fun `initials are letters, and a whole Urdu word stays whole`() {
        assertEquals("AN", PosterKit.initials("\uD83C\uDF3E Al-Noor"))
        assertEquals("KT", PosterKit.initials("Kamran Traders"))
        assertEquals("\u2605", PosterKit.initials("\uD83C\uDF3E 786"))
        assertEquals("النور", PosterKit.initials("النور ایگری"))
    }
}
