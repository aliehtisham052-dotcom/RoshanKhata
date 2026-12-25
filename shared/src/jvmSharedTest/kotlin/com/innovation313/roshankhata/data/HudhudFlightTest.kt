package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/** His flight about the screen (25 Dec 2026): held as rules on several screens, with his place on either side. */
class HudhudFlightTest {
    private val screens = listOf(1080f to 2400f, 720f to 1280f, 2400f to 1080f, 1600f to 2560f)

    @Test fun `a lap starts and ends in his place, stays on the screen, goes across it and never jumps`() {
        for ((w, h) in screens) for (side in listOf(150f, 260f)) for (homeX in listOf(24f, w - side - 24f)) {
            val homeY = h - side - 120f
            var last = HudhudFlight.lap(0f, homeX, homeY, side, w, h)
            assertEquals(homeX, last.x, 0f); assertEquals(homeY, last.y, 0f)
            var left = last.x; var right = last.x; var top = last.y
            for (i in 1..180) {
                val s = HudhudFlight.lap(i / 180f, homeX, homeY, side, w, h)
                assertTrue("$w x $h at $i: ${s.x}, ${s.y}", s.x >= 0f && s.x <= w - side && s.y >= 0f && s.y <= h - side)
                assertTrue("$w x $h jumps at $i", hypot(s.x - last.x, s.y - last.y) < maxOf(w, h) / 25f)
                left = minOf(left, s.x); right = maxOf(right, s.x); top = minOf(top, s.y); last = s
            }
            assertEquals(homeX, last.x, 0f); assertEquals(homeY, last.y, 0f); assertEquals(0f, last.turn, 0f)
            assertTrue("across $w x $h", right - left > (w - side) * 0.8f)
            assertTrue("up $w x $h", top < h * 0.2f)
        }
    }

    @Test fun `a somersault turns him once right round and sets him down where he was`() {
        var most = 0f
        for (i in 0..60) {
            val s = HudhudFlight.spin(i / 60f, 40f, 900f, 200f)
            assertEquals(40f, s.x, 0f); assertTrue(s.y in 700f..900f); most = maxOf(most, s.turn)
        }
        assertTrue(most > 340f)
        val end = HudhudFlight.spin(1f, 40f, 900f, 200f)
        assertEquals(900f, end.y, 0f); assertEquals(0f, end.turn, 0f)
    }

    @Test fun `the phone's mishearing of his name is shown right only where he is being spoken to`() {
        assertEquals("السلام علیکم ہدہد بھیا", HudhudSay.heardName("السلام علیکم حدود بھیا"))
        assertEquals("ہدہد کیا حال ہے", HudhudSay.heardName("حدود کیا حال ہے"))
        assertEquals("سلام ہدہد", HudhudSay.heardName("سلام حد حد"))
        for (other in listOf("ادھار کی حدود کیا ہے", "حدود احمد کا حساب", "سلام حدودی")) assertEquals(other, HudhudSay.heardName(other))
    }
}

/** Two things only the source can show on this machine: the voice is really loaded ahead, and a greeting is not marked. */
class HudhudReadinessSourceTest {
    private fun source(name: String) = listOf("app/src/main/java/com/innovation313/roshankhata/ui", "../app/src/main/java/com/innovation313/roshankhata/ui")
        .map { java.io.File(it, name) }.first { it.isFile }.readText()

    @Test fun `the voice is loaded ahead without a sound, and a greeting is not asked about`() {
        assertTrue(source("HudhudVoice.kt").substringAfter("fun warmUp()").substringBefore("private fun").contains("synthesizeToFile("))
        assertTrue(source("HudhudSheet.kt").substringAfter("private fun offerCheck(").substringBefore("private fun markCheck(").contains("if (answer.greets || answer.act != null) return@launch"))
    }
}
