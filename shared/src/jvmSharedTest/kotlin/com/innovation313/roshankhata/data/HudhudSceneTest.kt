package com.innovation313.roshankhata.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The light behind Hudhud and his shadow (31 Dec 2026, BC-3917): the phone and the computer draw these numbers. */
class HudhudSceneTest {

    private fun Light(loops: Boolean = true) = HudhudScene.Light(night = false).also { it.loops = loops }
    private fun HudhudScene.Light.run(ms: Int) { repeat(ms / 16 + 1) { step(16f) } }

    @Test fun `at rest the light is warm and still, and asks for no frames`() {
        val l = Light()
        assertFalse(l.moving)
        assertEquals(1f, l.alpha[0], 0f)
        for (i in 2..13) assertEquals("light $i", 0f, l.alpha[i], 0f)
        assertEquals(0f, l.alpha[l.rising], 0f)
    }

    @Test fun `each look comes, is alone, and goes back to rest`() {
        val l = Light()
        l.show(HudhudVoiceMode.Phase.LISTENING); l.run(600)
        assertTrue(l.moving && l.alpha[2] > 0.5f && l.alpha[0] == 0f && l.alpha[5] == 0f && l.alpha[l.rising] > 0f)
        l.show(HudhudVoiceMode.Phase.THINKING); l.run(600)
        assertTrue(l.moving && l.alpha[6] > 0.5f && l.alpha[2] == 0f && l.alpha[l.rising] == 0f)
        l.show(HudhudVoiceMode.Phase.SPEAKING); l.run(600)
        assertTrue(l.moving && l.alpha[0] == 1f && l.alpha[5] == 0f)
        l.show(HudhudVoiceMode.Phase.IDLE); l.run(600)
        assertFalse(l.moving)
    }

    @Test fun `it rises with the owner's voice and falls when he is quiet`() {
        val l = Light()
        l.show(HudhudVoiceMode.Phase.LISTENING); l.run(600)
        val quiet = l.alpha[l.rising]; val small = l.rx[2]
        l.hear(1f); l.run(500)
        assertTrue(l.alpha[l.rising] > quiet + 0.4f && l.rx[2] > small)
        l.hear(Float.NaN); l.run(900)
        assertEquals(quiet, l.alpha[l.rising], 0.02f)
    }

    @Test fun `gold goes round him`() {
        val l = Light()
        l.show(HudhudVoiceMode.Phase.THINKING); l.run(600)
        val x = l.x[5]
        l.run(1350)
        assertTrue("half a turn on, on the other side", x * l.x[5] < 0f)
    }

    /** A weak phone: a look comes and goes, and between the two nothing is drawn again. */
    @Test fun `without its loops it stands still after a look has come`() {
        val l = Light(loops = false)
        for (p in HudhudVoiceMode.Phase.entries) {
            l.show(p); l.run(600)
            assertFalse("$p", l.moving)
            val at = l.x.copyOf(); l.hear(1f); l.step(16f)
            assertArrayEquals("$p", at, l.x, 0f)
        }
        l.show(HudhudVoiceMode.Phase.LISTENING); l.settle()
        assertFalse(l.moving); assertEquals(0f, l.alpha[0], 0f)
    }

    @Test fun `the light stands behind him, clear in the middle`() {
        val l = Light()
        for (p in listOf(HudhudVoiceMode.Phase.LISTENING, HudhudVoiceMode.Phase.THINKING)) {
            l.show(p); l.run(600)
            val core = if (p == HudhudVoiceMode.Phase.LISTENING) 4 else 13
            assertEquals(1f, l.alpha[core], 0f); assertEquals(0f, l.x[core], 0f)
            for (i in 0 until core) assertTrue("drawn under the clear middle", i < core)
        }
    }

    @Test fun `the bars stand higher with the voice, highest in the middle, and never leave the box`() {
        val mean = { loud: Float -> (0 until 40).map { HudhudScene.bar(15, it * 0.05f, loud) }.average() }
        assertTrue(mean(1f) > mean(0f) * 1.5)
        for (t in 0 until 60) for (i in 0 until HudhudScene.BARS) {
            val h = HudhudScene.bar(i, t * 0.07f, 1f)
            assertTrue(h in 0.1f..1f)
            if (i == 0 || i == HudhudScene.BARS - 1) assertTrue(h < 0.25f)
        }
    }

    // ---- his shadow

    private fun him(open: Boolean): IntArray = IntArray(HudhudScene.SHADE * HudhudScene.SHADE).also { a ->
        val n = HudhudScene.SHADE
        for (r in 10 until 70) for (c in 0 until n) if (c in 28..43 || open && r in 30..40 && c in 6..65) a[r * n + c] = 0xFFAA7733.toInt()
    }
    private fun shaded(open: Boolean) = him(open).also { HudhudScene.shade(it, IntArray(it.size), 70f) }
    private fun at(a: IntArray, r: Int, c: Int) = a[r * HudhudScene.SHADE + c] ushr 24

    @Test fun `his shadow is his own shape, whole at his feet and gone at his crest`() {
        val a = shaded(false)
        assertTrue(at(a, 66, 36) > 230)
        assertTrue(at(a, 40, 36) in 60..230)
        assertEquals(0, at(a, 3, 36)); assertEquals(0, at(a, 66, 5))
        assertTrue("a soft edge", at(a, 60, 27) in 40..220)
        assertTrue("only its alpha tells", a.all { it and 0xFFFFFF == 0xFFFFFF })
    }

    @Test fun `it opens when his wings do`() {
        assertEquals(0, at(shaded(false), 36, 10))
        assertTrue(at(shaded(true), 36, 10) > 60)
    }

    @Test fun `it fades as he rises`() {
        assertEquals(1f, HudhudScene.shadeLeft(0f), 0f)
        assertTrue(HudhudScene.shadeLeft(0.5f) < 0.7f)
        assertEquals(0.28f, HudhudScene.shadeLeft(5f), 0.001f)
    }

    @Test fun `the page and every colour is there by day and by night`() {
        for (night in listOf(false, true)) {
            val k = HudhudScene.look(night)
            assertEquals(HudhudScene.PAGE_AT.size, k.page.size)
            assertTrue(k.page.all { it ushr 24 == 0xFF })
        }
        assertEquals(HudhudScene.SOFT_AT.size, HudhudScene.SOFT.size)
        assertEquals(0f, HudhudScene.SOFT.last(), 0f)
    }
}
