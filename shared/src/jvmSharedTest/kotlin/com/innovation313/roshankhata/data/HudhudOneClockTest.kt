package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** The owner's recording of 31 Dec 2026: he hung in the air on standing legs (BC-3950), and his beak did not go with his voice (BC-3951). */
class HudhudOneClockTest {
    private val pack = listOf("app/src/main/assets/hudhud/bird.pack", "../app/src/main/assets/hudhud/bird.pack").map { java.io.File(it) }.first { it.isFile }.inputStream().use { HudhudPack.read(it) }
    private fun him() = HudhudActing(7).also { it.pack = pack }

    @Test fun `off the ground his legs are never the ones he stands on, and on it never the ones he flies with`() {
        for (act in listOf(HudhudActing.Act.CROSS, HudhudActing.Act.FLY, HudhudActing.Act.ARRIVE)) {
            val a = him(); a.play(act)
            var last = 0f; var landed = 0; var ms = 0
            while (true) {
                a.step(16f); ms += 16
                val t = a.flight
                if (t < 0f) break
                assertTrue("$act runs back", t >= last)
                val high = HudhudFlight.cross(t, 0f, 300f, 100f).lift
                if (act != HudhudActing.Act.ARRIVE && high > 12f) assertTrue("$act at $t hangs on standing legs: ${a.pose.tuck}", a.pose.tuck > 0.02f)
                if (t == 0f && act != HudhudActing.Act.ARRIVE || t == 1f) assertEquals("$act at $t", 0f, a.pose.tuck, 0f)
                if (t == 1f) landed++
                last = t
            }
            assertEquals("$act was flown to its end", 1f, last, 0f)
            assertTrue("$act folds his wings on the ground: $landed", landed > 20)
            assertTrue("$act $ms ms", ms in 1_800..5_200)
        }
    }

    /** 1 Jan 2027, the owner: his legs stagger. He bends his knees and does not sit on his feet, and in the air both hang still (BC-3958). */
    @Test fun `on a flight his legs bend a little and hang still`() {
        val a = him(); a.play(HudhudActing.Act.CROSS)
        var before = Float.NaN
        while (true) {
            a.step(16f)
            val t = a.flight
            if (t < 0f) break
            assertTrue("sat down at $t: ${a.pose.dip}", a.pose.dip <= 16f)
            if (t in 0.2f..0.55f) { if (!before.isNaN()) assertTrue("swings at $t", kotlin.math.abs(a.pose.legs - before) < 0.5f); before = a.pose.legs }
        }
    }

    @Test fun `his pieces come late - the flight waits with him`() {
        val a = him(); var there = false
        a.ready = { there }
        a.play(HudhudActing.Act.CROSS)
        repeat(60) { a.step(16f); assertEquals(0f, a.flight, 0f) }
        there = true
        repeat(60) { a.step(16f) }
        assertTrue(a.flight > 0f)
        a.doing(HudhudActing.Doing.LISTEN)
        assertEquals("asked, he flies no more", -1f, a.flight, 0f)
    }

    @Test fun `across he goes from edge to edge, whole on the page, and never over the words`() {
        for (wide in listOf(320f, 360f, 412f, 600f)) for (side in listOf(120f, 195f, 320f)) if (side <= wide) {
            val beside = (wide - side) / 2f
            val left = HudhudFlight.perch(false, beside, side); val right = HudhudFlight.perch(true, beside, side)
            assertTrue("$wide/$side a real flight: ${right - left}", right - left >= wide - side * 0.77f)
            // his tail is 18 hundredths from the edge of his square he turns his back to, and he looks over the page from both sides
            assertEquals(1, HudhudFlight.faces(left)); assertEquals(-1, HudhudFlight.faces(right))
            assertTrue("tail", beside + left + 0.18f * side >= 0f); assertTrue("tail", beside + right + 0.82f * side <= wide)
            for (i in 0..100) { val s = HudhudFlight.cross(i / 100f, left, right, HudhudFlight.over(side)); assertTrue("crest at $i", s.lift + s.scale * side * 0.88f <= side * 0.89f) }
        }
    }

    /** A voice that reads aloud: five syllables a second, and between two of them only 9 dB less. */
    private fun voice(seconds: Int): Pair<HudhudLips.Sound, Int> {
        val rate = 16_000; val s = HudhudLips.Sound(rate)
        val pcm = ByteArray(rate * seconds * 2)
        for (i in 0 until rate * seconds) {
            val t = i / rate.toDouble()
            val db = -14 - 4.5 * (1 - sin(2 * PI * 5 * t))
            val v = (Math.pow(10.0, db / 20) * 1.41 * sin(2 * PI * 180 * t) * 32_767).toInt()
            pcm[2 * i] = v.toByte(); pcm[2 * i + 1] = (v shr 8).toByte()
        }
        s.add(pcm)
        return s to seconds * 5
    }

    @Test fun `the beak shuts between the syllables of a voice that never falls silent`() {
        val (sound, syllables) = voice(4)
        val a = him(); a.doing(HudhudActing.Doing.SPEAK)
        var opened = 0; var was = 0
        for (ms in 0L until 4_000L step 16) { a.say(sound.at(ms)); a.step(16f); if (a.pose.beak > 0 && was == 0) opened++; was = a.pose.beak }
        assertTrue("$opened openings for $syllables syllables", abs(opened - syllables) <= 3)
        assertEquals("silence is a shut beak", 0f, HudhudLips.Sound(16_000).also { it.add(ByteArray(32_000)) }.at(500), 0f)
    }

    @Test fun `whatever he does with an answer, its words come out of a beak that can open`() {
        for (act in HudhudActing.Act.entries) {
            val a = him(); a.doing(HudhudActing.Doing.SPEAK); a.play(act)
            val him = HudhudFigure(pack); var shut = 0; var all = 0
            repeat(300) { a.say(0.9f); a.step(16f); him.lay(a.pose); all++; if ((0 until him.count).none { i -> him[i].name.endsWith("_2") }) shut++ }
            // his slow bow of regret has no open beak on its way down
            assertTrue("$act: shut in $shut of $all", shut < all / 5)
        }
    }

    @Test fun `the wing at his ear stays under his crest and joined to his shoulder`() {
        val p = HudhudFigure.Pose(); val him = HudhudFigure(pack)
        pack.pose("listen", 40f, p); him.lay(p)
        val wing = (0 until him.count).map { him[it] }.first { it.name.startsWith("nL") }
        val ys = wing.corners.filterIndexed { i, _ -> i % 2 == 1 }
        val eye = 175f
        assertTrue("up to his eye, no higher: ${ys.min()}", ys.min() > eye - 25f)
    }
}
