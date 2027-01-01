package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/** His flight about the screen (25 Dec 2026): held as rules on several screens, with his place on either side. */
class HudhudFlightTest {
    private val screens = listOf(1080f to 2400f, 720f to 1280f, 2400f to 1080f, 1600f to 2560f)

    @Test fun `he flies out of the screen and comes back, starts and ends in his place and never jumps`() {
        for ((w, h) in screens) for (side in listOf(150f, 260f)) for (homeX in listOf(24f, w - side - 24f)) for (homeY in listOf(120f, h - side - 120f)) {
            var last = HudhudFlight.lap(0f, homeX, homeY, side, w, h)
            assertEquals(homeX, last.x, 0f); assertEquals(homeY, last.y, 0f)
            var out = false; var top = last.y; var low = last.y
            for (i in 1..360) {
                val s = HudhudFlight.lap(i / 360f, homeX, homeY, side, w, h)
                assertTrue("$w x $h at $i: ${s.y}", s.y >= 0f && s.y <= h - side)
                assertTrue("$w x $h jumps at $i", hypot(s.x - last.x, s.y - last.y) < maxOf(w, h) / 40f)
                if (s.x >= w || s.x + side <= 0f) out = true
                top = minOf(top, s.y); low = maxOf(low, s.y); last = s
            }
            assertEquals(homeX, last.x, 0f); assertEquals(homeY, last.y, 0f); assertEquals(1f, last.scale, 0f)
            assertTrue("out $w x $h", out)
            assertTrue("up and down $w x $h", top < h * 0.2f && low > (h - side) * 0.6f)
        }
    }

    @Test fun `from a place at the top he flies down the screen too, upright, facing the way he goes`() {
        for ((w, h) in screens) for (homeX in listOf(24f, w - 260f - 24f)) {
            var low = 0f; val headings = HashSet<Int>()
            for (i in 1..179) {
                val s = HudhudFlight.lap(i / 180f, homeX, 120f, 220f, w, h)
                low = maxOf(low, s.y); headings.add(s.heading)
                assertTrue("upright $w x $h at $i: ${s.turn}", s.turn >= -10f && s.turn <= 10f)
            }
            assertTrue("down $w x $h: $low", low > (h - 220f) * 0.7f)
            assertTrue("both ways $w x $h", headings.contains(1) && headings.contains(-1))
        }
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

/** A tap on him while he speaks or listens is "that is all" (26 Dec 2026); only the source can show it on this machine. */
class HudhudTapStopsSourceTest {
    @Test fun `a tap while he speaks or listens ends it, and no tap turns him upside down`() {
        val sheet = listOf("app/src/main/java/com/innovation313/roshankhata/ui", "../app/src/main/java/com/innovation313/roshankhata/ui")
            .map { java.io.File(it, "HudhudSheet.kt") }.first { it.isFile }.readText()
        val tapped = sheet.substringAfter("private fun tapped() {").substringBefore("private fun held()")
        assertTrue(tapped.contains("Phase.SPEAKING") && tapped.contains("Phase.LISTENING") && tapped.contains("finishByTap()"))
        assertTrue(!sheet.contains("Kind.SPIN"))
    }

    /** BC-3912: a flight asked for by voice was ended by the look's own next refresh, and by the microphone opening again. */
    @Test fun `a flight asked for by voice is flown to its end before he listens again`() {
        val sheet = listOf("app/src/main/java/com/innovation313/roshankhata/ui", "../app/src/main/java/com/innovation313/roshankhata/ui")
            .map { java.io.File(it, "HudhudSheet.kt") }.first { it.isFile }.readText()
        val refresh = sheet.substringAfter("private fun refresh(").substringBefore("private fun nameTurns()")
        assertTrue(refresh.contains("if (shown != before && (shown == HudhudVoiceMode.Phase.LISTENING"))
        assertTrue(sheet.substringAfter("private fun listenSoon(").substringBefore("mayListenAgain(a)").contains("flight?.left()"))
    }

    @Test
    fun `across the first screen he starts where he is, faces the way he goes and lands there`() {
        val start = HudhudFlight.cross(0f, 0f, 120f, 40f)
        assertEquals(0f, start.x, 0.01f)
        assertEquals(0f, start.lift, 0.01f)
        val mid = HudhudFlight.cross(0.5f, 120f, -120f, 40f)
        assertEquals(0f, mid.x, 0.01f)
        assertEquals(40f, mid.lift, 0.01f)
        assertEquals("to the left he faces left", -1, mid.heading)
        val end = HudhudFlight.cross(1f, 120f, -120f, 40f)
        assertEquals(-120f, end.x, 0.01f)
        assertEquals(0f, end.lift, 0.01f)
        assertEquals("landed, he faces as he stands", 1, end.heading)
    }

    /** 1 Jan 2027, the owner's recording (BC-3956, BC-3957): half the page, a turn in one frame, and a bird as thin as a line. */
    @Test fun `from side to side he goes the whole way, needs no turn to leave and is never a line`() {
        for ((from, to) in listOf(-120f to 120f, 120f to -120f, 0f to 120f)) {
            val way = (0..200).map { HudhudFlight.cross(it / 200f, from, to, 40f) }
            assertEquals("he leaves from where he stands", from, way.first().x, 0.01f); assertEquals(to, way.last().x, 0.01f)
            val goes = if (to > from) 1f else -1f
            for (s in way.take(170)) assertEquals("he looks where he goes from the first", goes, s.face, 0.001f)
            assertEquals("he looks over the page", HudhudFlight.faces(to).toFloat(), way.last().face, 0.001f)
            assertTrue(way.all { kotlin.math.abs(it.face) >= HudhudFlight.THIN - 0.001f })
            for ((a, b) in way.zipWithNext()) assertTrue("no jump", kotlin.math.abs(b.x - a.x) < 2.5f)
        }
    }

    /** Android's end() on an animator that is over plays its last frame again: whatever he was at before would throw him there (BC-3956). */
    @Test fun `what is over is never ended again`() {
        val sheet = listOf("../app/src/main/java/com/innovation313/roshankhata/ui/HudhudSheet.kt", "app/src/main/java/com/innovation313/roshankhata/ui/HudhudSheet.kt").map { java.io.File(it) }.first { it.isFile }.readText()
        for (gone in listOf("walk?.end()", "growing?.end()")) assertFalse(gone, sheet.contains(gone))
        assertTrue(sheet.contains("private fun ValueAnimator.finish() { if (isStarted) end() }"))
    }

    /** His coming as the sheet opens (31 Dec 2026): from beside and over the page down to his feet, never past them and never up again. */
    @Test fun `he comes down in one easy line and lands on his place`() {
        val steps = (0..100).map { HudhudFlight.arrive(it / 100f, -400f, 300f) }
        assertEquals(-400f, steps.first().x, 0.01f); assertEquals(300f, steps.first().lift, 0.01f)
        assertEquals(0f, steps.last().x, 0.01f); assertEquals(0f, steps.last().lift, 0.01f)
        for ((a, b) in steps.zipWithNext()) { assertTrue(b.x >= a.x && b.x <= 0f); assertTrue(b.lift <= a.lift && b.lift >= 0f); assertEquals(1, b.heading) }
        assertTrue("no jump", steps.zipWithNext().all { (a, b) -> b.x - a.x < 8f && a.lift - b.lift < 10f })
    }
}
