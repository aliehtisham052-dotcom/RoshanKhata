package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where everything stands in Hudhud's panel (31 Dec 2026): he is under the answer, never over it, and nothing lies on anything. */
class HudhudRoomTest {

    private val head = 52
    private val foot = 74

    private fun each(check: (what: String, high: Int, words: Int, chips: Int, at: HudhudRoom.Places) -> Unit) {
        for (dp in listOf(1f, 1.25f, 1.5f, 2f)) for (high in listOf(240, 320, 400, 480, 560, 680, 760, 1000)) for (wide in listOf(360, 560, 900))
            for (chips in listOf(0, 42, 90)) for (needs in listOf(40, 110, 220, 300, 480, 2_000)) {
                fun px(v: Int) = (v * dp).toInt()
                val room = HudhudRoom.words(px(high), px(head), px(chips), px(foot))
                val words = minOf(px(needs), room)
                val at = HudhudRoom.lay(px(wide), px(high), dp, px(head), words, px(chips), px(foot))
                check("$wide x $high at $dp, chips $chips, words $needs: $at", px(high), words, px(chips), at)
            }
    }

    @Test
    fun `nothing lies on anything and nothing is past the edge, at any size`() = each { what, high, words, chips, at ->
        assertTrue(what, at.words + words <= at.chips)
        assertTrue(what, at.chips + chips <= at.foot)
        assertTrue(what, at.foot < high)
        if (at.side > 0) {
            assertTrue("$what: his crest is under the words", at.birdTop >= at.words + words)
            assertTrue("$what: his feet and his ground are over the chips", at.birdTop + at.side <= at.chips)
        }
    }

    @Test
    fun `he is big with a greeting, smaller under a longer answer, and gone when there is no room`() {
        fun side(words: Int, high: Int = 760) = HudhudRoom.lay(560, high, 1f, head, words, 42, foot).side
        assertEquals(300, side(120))
        val sizes = listOf(120, 220, 300, 400, 460, 560).map { side(it) }
        assertEquals("the longer the answer, the smaller he is", sizes.sortedDescending(), sizes)
        assertTrue("$sizes", sizes.toSet().size >= 5)
        assertEquals(0, sizes.last())
        assertTrue("a figure's card on a small laptop leaves him there", side(230, high = 560) >= 100)
        assertEquals("a low window is the answer's", 0, side(120, high = 320))
        assertTrue("never wider than a narrow page", HudhudRoom.bird(2_000f, 200f) in 1..160)
    }

    @Test
    fun `the chips go under the answer in a low window or with large text`() {
        assertTrue(HudhudRoom.chipsStand(680f, 1f))
        assertFalse(HudhudRoom.chipsStand(340f, 1f))
        assertFalse(HudhudRoom.chipsStand(680f, 2f))
        assertTrue("small text asks no less room", !HudhudRoom.chipsStand(340f, 0.8f))
    }
}
