package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudActing.Act
import com.innovation313.roshankhata.data.HudhudActing.Doing
import com.innovation313.roshankhata.data.HudhudActing.Thought
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot

/** What Hudhud does (24 Dec 2026, his own whole pictures): held as rules, stepped by hand; how it looks is for the eye (HudhudAvatarDesktopTest leaves the sheets). */
class HudhudActingTest {
    private val rig = HudhudRig()
    private fun HudhudActing.run(ms: Int, each: Float = 16f, see: (HudhudActing.Pose) -> Unit = {}) { var t = 0f; while (t < ms) { step(each); see(pose); t += each } }
    private fun corners(l: HudhudActing.Layer, p: HudhudActing.Pose) = FloatArray(HudhudRig.CORNERS * 2).also { rig.corners(l, p, it) }

    @Test fun `every picture is a file of the app, and every look can be reached step by step`() {
        val dir = listOf("app/src/main/assets", "../app/src/main/assets").map(::File).first { it.isDirectory }
        for (p in HudhudPicture.entries) assertTrue(p.file, File(dir, p.file).length() in 500..60_000)
        // the walk_* pieces are HudhudWalker's own: him side on, cut at the legs
        val (walk, looks) = File(dir, "hudhud/bird").list()!!.partition { it.startsWith("walk_") }
        assertEquals(HudhudPicture.entries.size, looks.size)
        assertEquals(listOf("walk_body.webp", "walk_far_foot.webp", "walk_far_shank.webp", "walk_near_foot.webp", "walk_near_shank.webp"), walk.sorted())
        assertEquals("each is read once", HudhudPicture.entries.toSet(), (HudhudFace.FIRST + HudhudFace.TURN).toSet())
        assertEquals(HudhudPicture.entries.size, HudhudFace.FIRST.size + HudhudFace.TURN.size)
        val used = (HudhudActing.SCRIPTS.values.flatten() + HudhudActing.THOUGHTS.values.flatten().flatten()).map { it.look } + HudhudActing.MEANT.values + HudhudPicture.LISTEN
        for (from in used.toSet()) for (to in used.toSet()) {
            var at = from; var n = 0
            while (at != to) { at = HudhudActing.PATHS[at.ordinal][to.ordinal]!!; assertTrue("$from to $to", ++n < 14) }
        }
    }

    @Test fun `he goes only between pictures that lie next to each other, and a wing never skips a step`() {
        val next = HudhudActing.NEXT.flatMap { (a, b) -> listOf(a to b, b to a) }.toSet()
        for (d in Doing.entries) for (m in Act.entries) for (cut in listOf(60, 240, 700)) {
            val a = HudhudActing(); a.doing(d); a.play(m); var last = a.pose.under.picture
            fun see(p: HudhudActing.Pose) {
                val now = p.under.picture
                if (now != last) assertTrue("$d $m: $last to $now", last to now in next)
                if (p.changing) assertTrue("$d $m: $now to ${p.over.picture}", now to p.over.picture in next)
                last = now
            }
            a.run(cut, see = ::see); a.doing(Doing.REST); a.doing(Doing.LISTEN); a.run(1_200, see = ::see)
            assertEquals("$d $m at $cut", HudhudPicture.LISTEN, a.pose.now)
        }
    }

    @Test fun `every act shows what it is, is over in time and he stands again`() {
        val shows = mapOf(Act.LEDGER to setOf(HudhudPicture.READ, HudhudPicture.SHOW), Act.CASH to setOf(HudhudPicture.COUNT, HudhudPicture.SHOW), Act.JOY to setOf(HudhudPicture.GLAD), Act.BYE to setOf(HudhudPicture.BYE),
            Act.SALAAM to setOf(HudhudPicture.SALAAM), Act.WARN to setOf(HudhudPicture.WARN), Act.SOFT to setOf(HudhudPicture.SOFT), Act.ASK to setOf(HudhudPicture.PUZZLED), Act.DUE to setOf(HudhudPicture.PONDER, HudhudPicture.WARN),
            Act.STOCK to setOf(HudhudPicture.SHOW, HudhudPicture.WARN), Act.SHOW to setOf(HudhudPicture.SHOW), Act.NOTE to setOf(HudhudPicture.READ, HudhudPicture.SHOW), Act.FLY to setOf(HudhudPicture.GLAD, HudhudPicture.HALF),
            Act.GREET to setOf(HudhudPicture.GLAD, HudhudPicture.SALAAM))
        for (m in Act.entries) {
            val a = HudhudActing(); a.doing(Doing.REST); a.play(m); val seen = HashSet<HudhudPicture>()
            a.run(3_000) { seen += it.under.picture }
            assertTrue("$m: $seen", seen.containsAll(shows[m].orEmpty()))
            a.run(4_000)
            assertEquals("$m", HudhudPicture.STAND, a.pose.under.picture); assertFalse(a.pose.changing)
            assertEquals("$m hangs", 0f, a.pose.rise, 0.2f)
        }
    }

    @Test fun `his head is one while the pictures change, and nothing of him jumps`() {
        for (d in Doing.entries) for (m in Act.entries) {
            val a = HudhudActing(); a.doing(d); var last = corners(a.pose.under, a.pose); var of = a.pose.under.picture; a.play(m)
            a.run(2_500) { p ->
                val now = corners(p.under, p)
                if (p.under.picture == of && !p.under.mirrored) for (i in now.indices step 2) assertTrue("$d $m $of", hypot(now[i] - last[i], now[i + 1] - last[i + 1]) < 26f)
                last = now; of = p.under.picture
                // both heads lean as far as each other all the way, and one of the two is always whole
                if (p.changing) {
                    assertEquals(p.under.picture.bend + p.under.bend, p.over.picture.bend + p.over.bend, 0.01f)
                    // and only one of the two is ever drawn: never two heads (BC-3903)
                    assertEquals(1f, maxOf(p.under.alpha, p.over.alpha), 0f)
                    assertEquals(0f, minOf(p.under.alpha, p.over.alpha), 0f)
                } else assertEquals(1f, p.under.alpha, 0f)
            }
        }
    }

    @Test fun `his feet stay where they are but in a hop, a dance or a turn`() {
        for (m in Act.entries) if (m != Act.DANCE) {
            val a = HudhudActing(); a.doing(Doing.SPEAK); a.play(m)
            a.run(2_500) { p ->
                val c = corners(p.under, p); val q = p.under.picture
                if (p.rise == 0f) for (i in c.size - 2 * (HudhudRig.COLS + 1) until c.size step 2) assertTrue("$m", abs(c[i + 1] - (q.y + q.h)) < 1.5f)
                if (m !in setOf(Act.GREET, Act.JOY, Act.TAP, Act.FLY, Act.HOP, Act.JOKE, Act.UP)) assertEquals("$m", 0f, p.rise, 0f)
            }
        }
    }

    @Test fun `a sad owner is never given a hop, a smile or raised wings`() {
        val a = HudhudActing(); a.doing(Doing.THINK); a.run(800); a.doing(Doing.SPEAK); a.play(Act.SOFT); var t = 0
        a.run(6_000) { t += 16; a.say(if (t % 900 < 600) 1f else 0f); assertEquals(0f, it.rise, 0f); if (t > 900) assertEquals(HudhudPicture.SOFT, it.now) }
    }

    @Test fun `while he speaks his wings rest between phrases, and it is not always the same one`() {
        val a = HudhudActing(); a.doing(Doing.SPEAK); a.play(Act.PLAIN); val seen = ArrayList<HudhudPicture>(); var up = 0f; var t = 0
        a.run(24_000) { p ->
            a.say(if (t % 1_600 < 1_300) 0.8f else 0f); t += 16
            val now = p.under.picture
            if (now == HudhudPicture.SHOW || now == HudhudPicture.HALF_NEAR) { up += 16f; if (seen.lastOrNull() != now) seen += now }
            assertTrue(abs(p.tilt) < 5f && p.rise == 0f)
        }
        assertTrue("$seen", seen.size in 3..6 && seen.toSet().size == 2); assertTrue("$up", up < 12_000f)
    }

    @Test fun `his thinking is never the same twice running and its first look comes at once`() {
        val firsts = mapOf(Thought.READ to HudhudPicture.READ, Thought.ADD to HudhudPicture.COUNT, Thought.PUZZLED to HudhudPicture.PUZZLED)
        for (about in Thought.entries) {
            val a = HudhudActing(5); var last: List<HudhudPicture>? = null; val all = HashSet<HudhudPicture>()
            repeat(6) {
                a.doing(Doing.REST); a.run(1_000); a.doing(Doing.THINK); a.run(100); a.think(about)
                val seen = ArrayList<HudhudPicture>(); val tilts = ArrayList<HudhudPicture>()
                var t = 0; a.run(2_600) { p -> t += 16; if (t % 208 == 0) seen += p.now; tilts += p.now }
                assertTrue("$about: nothing to be seen", tilts.any { it != HudhudPicture.STAND })
                assertFalse("$about twice the same", seen == last && about != Thought.ANY && about != Thought.PONDER && about != Thought.DAY)
                last = seen; all += tilts
            }
            firsts[about]?.let { assertTrue("$about", it in all) }
        }
    }

    @Test fun `left alone he is still after a minute, and between breaths the phone may sleep`() {
        val a = HudhudActing(); var slept = 0f; var t = 0f; var end = 0f
        while (t < 90_000f) { val w = a.step(16f); t += 16f
            if (w == HudhudActing.STILL) { end = t; break }
            if (w > 0f) { slept += w; var left = w; while (left > 0f) { val s = minOf(left, 100f); a.step(s); left -= s; t += s } } }
        assertTrue("still at $end", end in 60_000f..66_000f)
        assertTrue("slept $slept", slept > 15_000f)
        a.doing(Doing.LISTEN); assertEquals(0f, a.step(16f), 0f)
    }

    @Test fun `a slow phone's long steps end in the same place`() {
        for (m in Act.entries) { val a = HudhudActing(); val b = HudhudActing()
            for (x in listOf(a, b)) { x.doing(Doing.SPEAK); x.play(m) }
            a.run(3_600, 16f); b.run(3_600, 80f)
            assertEquals("$m", a.pose.now, b.pose.now); assertEquals("$m", a.pose.rise, b.pose.rise, 1f) }
    }

    @Test fun `animations off, he looks what he means and does not move`() {
        for ((m, look) in HudhudActing.MEANT) { val a = HudhudActing(); a.doing(Doing.REST); a.play(m); a.settle()
            assertEquals("$m", look, a.pose.under.picture); assertFalse(a.pose.changing); assertEquals(0f, a.pose.breath, 0f); assertEquals(0f, a.pose.lid, 0f) }
        val a = HudhudActing(); a.doing(Doing.LISTEN); a.settle(); assertEquals(HudhudPicture.LISTEN, a.pose.under.picture)
    }

    @Test fun `he waits for a picture that is not read yet, and a turn that never comes is let be`() {
        val a = HudhudActing(); var there = false; a.ready = { there || it == HudhudPicture.STAND }
        a.doing(Doing.LISTEN); a.run(400) { assertEquals(HudhudPicture.STAND, it.now) }
        there = true; a.run(400); assertEquals(HudhudPicture.LISTEN, a.pose.now)
        val b = HudhudActing(); b.ready = { it !in HudhudFace.TURN }; b.play(Act.TAP); b.run(1_500); b.play(Act.TAP); b.run(3_000)
        assertEquals(HudhudPicture.STAND, b.pose.now); b.play(Act.WARN); b.run(900); assertEquals(HudhudPicture.WARN, b.pose.now)
    }

    @Test fun `every second tap turns him about once, and he ends as he stood`() {
        val a = HudhudActing(); a.play(Act.TAP); a.run(1_500); a.play(Act.TAP); val seen = LinkedHashSet<Pair<HudhudPicture, Boolean>>()
        a.run(2_500) { seen += it.under.picture to it.under.mirrored }
        assertEquals(HudhudActing.TURN.toSet(), seen)
        assertEquals(HudhudPicture.STAND, a.pose.under.picture); assertFalse(a.pose.under.mirrored)
    }

    @Test fun `the beak follows the sound and is shut in silence`() {
        val rate = 16_000; val s = HudhudLips.Sound(rate); val b = ByteArray(rate * 2)
        for (i in 0 until rate / 2) { val v = (9_000 * kotlin.math.sin(i * 0.06)).toInt(); b[2 * i] = v.toByte(); b[2 * i + 1] = (v shr 8).toByte() }
        s.add(b.copyOfRange(0, 777)); s.add(b.copyOfRange(777, b.size))
        assertEquals(25, s.steps); assertTrue(s.at(250) > 0.6f); assertEquals(0f, s.at(800), 0.001f); assertEquals(0f, s.at(5_000), 0f)
        assertTrue(HudhudLips.word(80, 6) > 0.5f); assertEquals(0f, HudhudLips.word(900, 6), 0f); assertFalse(HudhudLips.UNKNOWN > 0.3f)
        val a = HudhudActing(); a.doing(Doing.SPEAK); a.say(0.9f); a.run(200); assertEquals(2, a.pose.beak); a.say(0f); a.run(100); assertEquals(0, a.pose.beak)
        // every look he speaks in has a beak that opens
        for (p in listOf(HudhudPicture.STAND, HudhudPicture.SHOW, HudhudPicture.HALF_NEAR, HudhudPicture.WARN, HudhudPicture.BYE)) assertEquals(HudhudPicture.BEAK_OPEN, HudhudFace.beak(p, 2))
        assertEquals(HudhudPicture.SOFT_OPEN, HudhudFace.speaking(HudhudPicture.SOFT, 2)); assertEquals(HudhudPicture.SALAAM_HALF, HudhudFace.speaking(HudhudPicture.SALAAM, 1))
    }

    @Test fun `every corner is a number and near his place`() {
        for (d in Doing.entries) for (m in Act.entries) { val a = HudhudActing(); a.doing(d); a.play(m)
            a.run(1_500, 50f) { p -> a.hear(1f); a.say(1f); for (c in corners(p.under, p) + corners(p.over, p)) assertTrue("$d $m $c", c.isFinite() && c > -60f && c < 572f) } }
    }
}
