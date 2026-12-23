package com.innovation313.roshankhata.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The sums that place a line of a card by its ink (23 Dec 2026): the same
 * numbers the computer's twin is held to, where the pictures are looked at
 * pixel by pixel (desktop CardInkTest). On a phone CardInkOnDeviceTest does it.
 */
class CardInkTest {

    private val latin = CardInk.Span(-20f, 5f)
    private val tall = CardInk.Span(-60f, 25f)

    @Test
    fun `short lines keep the design's gap and tall ones go down as far as their ink asks`() {
        assertEquals(142f, CardInk.below(100f, latin, latin, 42f), 0f)
        assertEquals(172f, CardInk.below(100f, latin, tall, 42f), 0f)
        assertEquals(192f, CardInk.below(100f, tall, tall, 42f), 0f)
        assertEquals("the ink never meets", CardInk.AIR, (192f + tall.top) - (100f + tall.bottom), 0f)
    }

    @Test
    fun `a line stands in the middle of its label by its ink`() {
        val y = CardInk.centred(tall, 0f, 100f)
        assertEquals(y + tall.top, 100f - (y + tall.bottom), 0.001f)
    }

    @Test
    fun `the name gives way first, the contact lines after it, and both stop at a readable size`() {
        assertEquals("a card that fits is not touched", 1f, CardInk.nameScale(0), 0f)
        assertEquals(1f, CardInk.rowScale(0), 0f)
        assertEquals(1f, CardInk.rowScale(4), 0f)
        assertEquals("the contact lines stand 22% larger", 1.22f, CardInk.DRAWN.rowScale, 0.0001f)
        assertEquals("a full card gives that back before anything else", "3/2",
            CardInk.fit { if (it.tight >= 3 && it.given >= 2) 0f else 9f }.let { "${it.tight}/${it.given}" })
        for (k in 1..CardInk.STEPS) {
            assertTrue(CardInk.nameScale(k) <= CardInk.nameScale(k - 1) && CardInk.nameScale(k) >= 0.42f)
            assertTrue(CardInk.rowScale(k) <= CardInk.rowScale(k - 1) && CardInk.rowScale(k) >= 0.8f)
        }
    }
}
