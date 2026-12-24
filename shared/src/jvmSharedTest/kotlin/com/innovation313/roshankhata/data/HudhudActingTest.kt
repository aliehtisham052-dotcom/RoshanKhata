package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudActing.Act
import com.innovation313.roshankhata.data.HudhudActing.Doing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/** The limits of his acting (wp33): short, smooth, taken up at once, feet on the ground, still in the end. */
class HudhudActingTest {

    private val rig = HudhudRig()
    private fun HudhudActing.run(ms: Int, each: Float = 16f, see: (HudhudActing.Pose) -> Unit = {}) { var t = 0f; while (t < ms) { step(each); see(pose); t += each } }
    private fun corners(part: HudhudRig.Part, pose: HudhudActing.Pose) = FloatArray(part.corners * 2).also { rig.corners(part, pose, it) }

    @Test fun `every act is over in two seconds and he is quiet again`() {
        for (m in Act.entries) {
            val a = HudhudActing(); a.doing(Doing.SPEAK); a.run(400); a.play(m); a.run(2_000); a.doing(Doing.REST); a.run(1_200)
            for (i in listOf(HudhudActing.BOW, HudhudActing.SHRUG, HudhudActing.RISE, HudhudActing.SQUASH, HudhudActing.FAR, HudhudActing.RIGHT))
                assertEquals("$m part $i", 0f, a.pose.v[i], 0.12f)
        }
    }

    @Test fun `at rest he is his own drawing`() {
        val a = HudhudActing()
        for (part in listOf(HudhudRig.Part.BODY, HudhudRig.Part.NEAR, HudhudRig.Part.CREST7, HudhudRig.Part.BEAK)) {
            val c = corners(part, a.pose)
            for (r in 0..part.rows) for (q in 0..part.cols) {
                val i = 2 * (r * (part.cols + 1) + q)
                assertEquals("$part", part.x + q.toFloat() * part.w / part.cols, c[i], 0.6f); assertEquals("$part", part.y + r.toFloat() * part.h / part.rows, c[i + 1], 0.6f)
            }
            assertEquals(1f, rig.alpha(part, a.pose), 0f)
        }
    }

    @Test fun `the same act again is quieter, another one is whole`() {
        fun most(a: HudhudActing): Float { var m = 0f; a.play(Act.JOY); a.run(1_500) { m = maxOf(m, it.rise) }; a.run(2_000); return m }
        val a = HudhudActing(); a.doing(Doing.SPEAK)
        val one = most(a); val two = most(a); val three = most(a)
        assertTrue("$one $two $three", one > 20f && two < one * 0.7f && three < two)
        a.play(Act.PLAIN); a.run(300); assertTrue(most(a) > one * 0.9f)
    }

    @Test fun `the microphone ends a reaction at once and nothing jumps`() {
        for (m in Act.entries) for (cut in listOf(60, 200, 500, 900)) {
            val a = HudhudActing(); a.doing(Doing.SPEAK); a.play(m); a.run(cut)
            var last = corners(HudhudRig.Part.BODY, a.pose)
            a.doing(Doing.LISTEN)
            a.run(600) { p ->
                val now = corners(HudhudRig.Part.BODY, p)
                for (i in now.indices step 2) assertTrue("$m at $cut", hypot(now[i] - last[i], now[i + 1] - last[i + 1]) < 26f)
                last = now
            }
            assertTrue("$m at $cut", a.pose.rise < 1f && a.pose.crest > 0.7f)
        }
    }

    @Test fun `his feet stay where they are but in the one hop of good news`() {
        // the dance steps aside: it is asked for, and it is a step
        for (d in Doing.entries) for (m in Act.entries) if (m != Act.DANCE) {
            val a = HudhudActing(); val part = HudhudRig.Part.BODY
            val first = corners(part, a.pose); a.doing(d); a.play(m)
            a.run(2_500) { p ->
                val now = corners(part, p)
                val y = part.y + part.h - 1
                if (p.rise == 0f) for (i in now.indices step 2) if (first[i + 1] > y - 14) assertTrue("$d $m", abs(now[i] - first[i]) < 1.5f && abs(now[i + 1] - first[i + 1]) < 1.5f)
                if (m !in setOf(Act.JOY, Act.TAP, Act.FLY, Act.HOP)) assertEquals(0f, p.rise, 0f)
            }
        }
    }

    @Test fun `left alone he is still after a minute, and between breaths the phone may sleep`() {
        val a = HudhudActing(); var slept = 0f; var t = 0f; var end = 0f
        while (t < 90_000f) { val w = a.step(16f); t += 16f
            if (w == HudhudActing.STILL) { end = t; break }
            if (w > 0f) { slept += w; var left = w; while (left > 0f) { val s = minOf(left, 100f); a.step(s); left -= s; t += s } } }
        assertTrue("still at $end", end in 60_000f..64_000f)
        assertTrue("slept $slept", slept > 20_000f)
        a.doing(Doing.LISTEN); assertEquals(0f, a.step(16f), 0f)
    }

    @Test fun `a sad owner is never given a hop, a smile or raised wings`() {
        val a = HudhudActing(); a.doing(Doing.THINK); a.run(800); a.doing(Doing.SPEAK); a.play(Act.SOFT)
        var t = 0
        a.run(6_000) { t += 16; a.say(1f); assertTrue(it.rise == 0f && it.smile == 0f && !(it.far > 0f && it.right > 0f) && (it.crest < 0.5f || t < 900) && it.beak <= 0.55f && it.raise <= 20f && it.raiseRight <= 20f) }
    }

    @Test fun `while he speaks his body is quiet and his wing rests between phrases`() {
        val a = HudhudActing(); a.doing(Doing.SPEAK); a.play(Act.PLAIN)
        var up = 0f; var opened = 0; var was = false; var t = 0
        a.run(20_000) { p ->
            a.say(if (t % 1_600 < 1_300) 0.8f else 0f); t += 16
            val now = p.far > 0.5f || p.right > 0.5f; if (now && !was) opened++; was = now; if (now) up += 16f
            if (t > 1_500) assertTrue("$t", abs(p.lean) < 0.1f && abs(p.bow) < 0.1f && abs(p.tilt) < 3f && abs(p.weight) < 8f && p.rise == 0f)
        }
        assertTrue("opened $opened", opened in 3..6); assertTrue("up $up of 20000", up < 12_000f)
    }

    @Test fun `a slow phone's long steps end in the same place`() {
        for (m in Act.entries) { val a = HudhudActing(); val b = HudhudActing()
            for (x in listOf(a, b)) { x.doing(Doing.SPEAK); x.play(m) }
            a.run(3_200, 16f); b.run(3_200, 80f)
            for (i in listOf(HudhudActing.CREST, HudhudActing.FAR, HudhudActing.SMILE)) assertEquals("$m $i", a.pose.v[i], b.pose.v[i], 0.12f) }
    }

    @Test fun `animations off, he looks what he means and does not move`() {
        val a = HudhudActing(); a.doing(Doing.REST); a.play(Act.SOFT); a.settle()
        assertTrue(a.pose.crest == 0f && a.pose.sad == 1f && a.pose.breath == 0f)
    }

    @Test fun `the beak follows the sound and is shut in silence`() {
        val rate = 16_000; val s = HudhudLips.Sound(rate); val b = ByteArray(rate * 2)
        for (i in 0 until rate / 2) { val v = (9_000 * kotlin.math.sin(i * 0.06)).toInt(); b[2 * i] = v.toByte(); b[2 * i + 1] = (v shr 8).toByte() }
        s.add(b.copyOfRange(0, 777)); s.add(b.copyOfRange(777, b.size))
        assertEquals(25, s.steps); assertTrue(s.at(250) > 0.6f); assertEquals(0f, s.at(800), 0.001f); assertEquals(0f, s.at(5_000), 0f)
        assertTrue(HudhudLips.word(80, 6) > 0.5f); assertEquals(0f, HudhudLips.word(900, 6), 0f)
        assertFalse(HudhudLips.UNKNOWN > 0.3f)
    }

    @Test fun `every corner is a number and near his place`() {
        for (d in Doing.entries) for (m in Act.entries) { val a = HudhudActing(); a.doing(d); a.play(m)
            a.run(1_500, 50f) { p -> a.hear(1f); a.say(1f); for (part in HudhudRig.Part.entries) for (c in corners(part, p)) assertTrue("$d $m $part $c", c.isFinite() && c > -60f && c < 572f) } }
    }

    // ---- the owner's two findings of 23 Dec: his thinking was always the same, and one wing was as if dead

    /** What was seen of him over a while: every part, twelve times a second. */
    private fun seen(a: HudhudActing, ms: Int, each: (Int) -> Unit = {}): List<FloatArray> {
        val out = ArrayList<FloatArray>(); var t = 0
        a.run(ms) { t += 16; each(t); if (t % 80 == 0) out += it.v.copyOf() }
        return out
    }
    private val size = FloatArray(HudhudActing.PARTS) { 1f }.also { s ->
        for (i in listOf(HudhudActing.TILT, HudhudActing.DUCK, HudhudActing.LEAN, HudhudActing.BOW)) s[i] = 12f
        for (i in listOf(HudhudActing.LAG, HudhudActing.LAG_RIGHT, HudhudActing.RISE, HudhudActing.FOLLOW, HudhudActing.WEIGHT)) s[i] = 30f
        for (i in listOf(HudhudActing.RAISE, HudhudActing.RAISE_RIGHT)) s[i] = 60f
    }
    /** How unlike two sights are: the mean over time of the part that differs most, the beak and the lids left out (they go by the voice and by chance). */
    private fun unlike(a: List<FloatArray>, b: List<FloatArray>): Float {
        val n = minOf(a.size, b.size); var sum = 0f
        for (k in 0 until n) { var most = 0f; for (i in 0 until HudhudActing.PARTS) if (i != HudhudActing.BEAK && i != HudhudActing.LID && i != HudhudActing.BREATH) most = maxOf(most, abs(a[k][i] - b[k][i]) / size[i]); sum += most }
        return sum / n
    }
    private fun sweep(part: HudhudRig.Part, all: List<FloatArray>): Float {
        // the tip of the wing against the waistcoat beside it, so a lean of the whole body is not counted as the wing's own move
        var lo = 999f; var hi = -999f
        for (v in all) { val p = HudhudActing.Pose(v); val c = FloatArray(part.corners * 2); if (!rig.corners(part, p, c)) return 99f
            val n = c.size; val tip = if (part == HudhudRig.Part.NEAR) n - 2 * (part.cols + 1) else n - 2; val at = c[tip] - c[0]; lo = minOf(lo, at); hi = maxOf(hi, at) }
        return hi - lo
    }

    private fun talk(questions: Int, seed: Int, about: (Int) -> Pair<HudhudActing.Thought, Act>) {
        val a = HudhudActing(seed); var thought: List<FloatArray>? = null; var said: List<FloatArray>? = null
        for (q in 0 until questions) {
            val (think, act) = about(q)
            a.doing(Doing.LISTEN); a.run(900)
            a.doing(Doing.THINK); a.think(think)
            val t = seen(a, 900)
            a.doing(Doing.SPEAK); a.play(act)
            val s = seen(a, 4_800) { ms -> a.say(if (ms % 1_700 < 1_350) 0.7f else 0f) }
            thought?.let { assertTrue("question $q ($think): he thought as before, ${unlike(it, t)}", unlike(it, t) > 0.12f) }
            said?.let { assertTrue("question $q ($act): he spoke as before, ${unlike(it, s)}", unlike(it, s) > 0.12f) }
            assertTrue("question $q ($act): his right wing never moved, ${sweep(HudhudRig.Part.NEAR, s)}", sweep(HudhudRig.Part.NEAR, s) > 2.5f)
            assertTrue("question $q ($act): his left wing never moved, ${sweep(HudhudRig.Part.FOLD, s)}", sweep(HudhudRig.Part.FOLD, s) > 1f)
            thought = t; said = s
            a.doing(Doing.REST); a.run(500)
        }
    }

    @Test fun `ten and thirty questions of one kind never look the same twice running`() {
        val kinds = listOf(HudhudActing.Thought.READ to Act.LEDGER, HudhudActing.Thought.ADD to Act.PLAIN, HudhudActing.Thought.ADD to Act.CASH, HudhudActing.Thought.DAY to Act.DUE,
            HudhudActing.Thought.SHELF to Act.STOCK, HudhudActing.Thought.PONDER to Act.SHOW, HudhudActing.Thought.PUZZLED to Act.ASK, HudhudActing.Thought.ANY to Act.PLAIN)
        for (seed in listOf(7, 99)) for (k in kinds) talk(10, seed) { k }
        for (k in listOf(kinds[0], kinds[1])) talk(30, 5) { k }
    }

    @Test fun `thirty mixed questions never look the same twice running`() {
        val mix = listOf(HudhudActing.Thought.READ to Act.LEDGER, HudhudActing.Thought.ADD to Act.CASH, HudhudActing.Thought.READ to Act.LEDGER, HudhudActing.Thought.DAY to Act.DUE, HudhudActing.Thought.ADD to Act.PLAIN)
        talk(30, 11) { mix[it % mix.size] }
    }

    // ---- the owner on film 3: "irregular movement of both wings". Measured frame by frame, thirty frames a second

    private class Frame(val angle: Float, val long: Float, val open: Boolean, val fan: Float)
    private class Film(val left: List<Frame>, val right: List<Frame>)

    /** Every frame of both wings while [play] runs him; at each: one drawing of a wing at a shoulder, whole. */
    private fun film(name: String, play: (HudhudActing, frame: (Int) -> Unit) -> Unit): Film {
        val a = HudhudActing(); val l = ArrayList<Frame>(); val r = ArrayList<Frame>(); val c = FloatArray(400)
        play(a) { ms ->
            repeat(ms * 30 / 1000) {
                a.step(1000f / 60); a.step(1000f / 60)
                for (right in listOf(true, false)) {
                    val b = rig.bone(right, a.pose)
                    val open = if (right) a.pose.right else a.pose.far
                    (if (right) r else l) += Frame(Math.toDegrees(kotlin.math.atan2((b[3] - b[1]).toDouble(), (b[2] - b[0]).toDouble())).toFloat(), hypot(b[2] - b[0], b[3] - b[1]), open > 0.01f, open)
                }
                val ofRight = listOf(HudhudRig.Part.NEAR, HudhudRig.Part.GLAD_L).filter { rig.corners(it, a.pose, c) }
                val ofLeft = listOf(HudhudRig.Part.FOLD, HudhudRig.Part.FAR, HudhudRig.Part.GLAD_R).filter { rig.corners(it, a.pose, c) }
                assertTrue("$name: $ofRight at his right shoulder", ofRight.isNotEmpty()); assertEquals("$name: $ofLeft at his left shoulder", 1, ofLeft.size)
                // turning over, two drawings lie in one outline and one of them is whole: he is never seen through
                for (side in listOf(ofRight, ofLeft)) assertEquals("$name: $side is seen through", 1f, side.maxOf { rig.alpha(it, a.pose) }, 0.02f)
            }
        }
        return Film(l, r)
    }

    private fun turned(a: Float, b: Float): Float { var d = abs(a - b); if (d > 180f) d = 360f - d; return d }

    private fun measured(name: String, f: List<Frame>) {
        var last = 0f
        for (i in 1 until f.size) {
            val step = turned(f[i].angle, f[i - 1].angle)
            assertTrue("$name frame $i turns $step degrees", step <= 9.1f)
            assertTrue("$name frame $i: ${f[i - 1].long} to ${f[i].long} long", abs(f[i].long - f[i - 1].long) <= 0.08f * f[i].long)
            // its speed gathers and dies away: never from standing to full, or back, in one frame
            assertTrue("$name frame $i: from $last to $step degrees a frame", abs(step - last) <= 3.6f)
            last = step
        }
    }

    @Test fun `in every act and every thought a wing moves evenly, whole, one at a shoulder`() {
        for (m in Act.entries) film("$m") { a, go -> repeat(2) { a.doing(Doing.SPEAK); a.play(m); a.say(0.7f); go(3_600); a.doing(Doing.REST); go(1_500) } }.let { measured("$m left", it.left); measured("$m right", it.right) }
        for (t in HudhudActing.Thought.entries) film("$t") { a, go -> repeat(3) { a.doing(Doing.THINK); a.think(t); go(2_600); a.doing(Doing.SPEAK); a.play(Act.LEDGER); go(2_600); a.doing(Doing.REST); go(1_000) } }.let {
            measured("$t left", it.left); measured("$t right", it.right)
        }
    }

    @Test fun `every thought has three orders, and while he thinks one wing opens a little, his left and his right in turn`() {
        for (t in HudhudActing.Thought.entries) {
            val f = List(4) { n -> film("$t") { a, go -> repeat(n) { a.doing(Doing.THINK); a.think(t); a.doing(Doing.REST) }; go(1_500); a.doing(Doing.THINK); a.think(t); go(2_800) } }
            fun reach(w: List<Frame>) = w.maxOf { turned(it.angle, w[0].angle) }
            for (x in f) { val l = reach(x.left); val r = reach(x.right); assertTrue("$t: left $l right $r", (l in 15f..55f) != (r in 15f..55f) && minOf(l, r) < 12f) }
        }
    }

    @Test fun `cut short at any moment a wing still moves evenly`() {
        for (m in listOf(Act.JOY, Act.CASH, Act.UP, Act.LEDGER, Act.SALAAM)) for (cut in 200..1_800 step 200) film("$m") { a, go ->
            a.doing(Doing.SPEAK); a.play(m); go(cut); a.doing(Doing.LISTEN); go(400); a.doing(Doing.THINK); a.think(HudhudActing.Thought.PONDER); go(900); a.doing(Doing.SPEAK); a.play(Act.CASH); go(2_500)
        }.let { measured("$m cut at $cut, left", it.left); measured("$m cut at $cut, right", it.right) }
    }

    @Test fun `opening takes about half a second, closing a little longer, and there is rest between two gestures`() {
        val f = film("words") { a, go -> repeat(4) { a.doing(Doing.SPEAK); a.play(Act.PLAIN); for (k in 0 until 7) { a.say(0.7f); go(1_300); a.say(0f); go(300) }; a.doing(Doing.REST); go(1_500) } }
        var sides = ""
        for ((side, w, rest) in listOf(Triple("left", f.left, f.left[0].angle), Triple("right", f.right, f.right[0].angle))) {
            // a gesture: from the first spread of the feathers to the first stand, and from the last stand to folded; a folded wing that gives a little with a
            // breath or a nod makes none
            var i = 1; var ended = -99; var n = 0
            while (i < w.size) {
                if (w[i].fan <= 0.05f) { i++; continue }
                val from = i; while (i < w.size && w[i].fan > 0.05f) i++
                val to = i; val top = (from until to).maxOf { turned(w[it].angle, rest) }
                val up = (from until to).first { turned(w[it].angle, rest) > top * 0.97f }; val down = (from until to).last { turned(w[it].angle, rest) > top * 0.97f }
                val opening = (up - from) * 1000 / 30; val closing = (to - down) * 1000 / 30
                // one the end of the answer cut short in its opening is not a whole gesture
                if (to < w.size && down - up > 6) { assertTrue("$side opens in $opening ms", opening in 380..700); assertTrue("$side closes in $closing ms", closing < 900); assertTrue("softer than it opens: $opening $closing", closing > opening) }
                assertTrue("$side: ${(from - ended) * 1000 / 30} ms after the last", (from - ended) * 1000 / 30 >= 1_190)
                ended = to; n++
            }
            assertTrue("$side $n", n >= 2)
        }
    }

    /** Found by the test above: an answer that ended while a wing was only beginning to open left its feathers spread at his side for eight seconds. */
    @Test fun `a wing called back at any moment of its opening is folded within a second and a half`() {
        for (after in 1..40) {
            val w = HudhudWing(HudhudActing.LEFT_REST)
            w.want(true, 20f); repeat(after) { w.step(1f / 60) }
            w.want(false, 20f); repeat(90) { w.step(1f / 60) }
            assertTrue("called back after $after frames: ${w.fan.x} spread, ${w.high.x} high", w.fan.still && w.high.still)
        }
    }

    @Test fun `one answer has one wing, and a pair moves as one with a small lead`() {
        for (m in listOf(Act.PLAIN, Act.LEDGER, Act.UP, Act.DUE, Act.WARN, Act.STOCK, Act.SORRY, Act.SOFT)) for (n in 1..3) {
            val f = film("$m") { a, go -> repeat(n - 1) { a.play(Act.PLAIN) }; a.doing(Doing.SPEAK); a.play(m); for (k in 0 until 5) { a.say(0.7f); go(1_300); a.say(0f); go(300) } }
            assertFalse("$m: both wings in one answer", f.left.any { it.open } && f.right.any { it.open })
        }
        for (m in listOf(Act.CASH, Act.SALAAM, Act.JOY)) {
            val f = film("$m") { a, go -> a.doing(Doing.SPEAK); a.play(m); go(1_900) }
            val l = f.left.indexOfFirst { it.open }; val r = f.right.indexOfFirst { it.open }
            assertTrue("$m: right at $r, left at $l", l - r in 1..4)
            // up at the same time, to the same height on either side
            val at = f.left.indices.maxBy { i -> minOf(turned(f.left[i].angle, f.left[0].angle) - 120f, turned(f.right[i].angle, f.right[0].angle) - 88f) }
            assertEquals("$m", 180f, turned(f.left[at].angle, 0f) + turned(f.right[at].angle, 0f), 14f)
        }
    }

    @Test fun `glances, blinks and the leg he stands on do not keep time`() {
        val a = HudhudActing(); val blinks = ArrayList<Int>(); val looks = ArrayList<Boolean>(); var t = 0; var shut = false; var side = 0
        a.run(58_000) { t += 16; val s = it.lid > 0.6f; if (s && !shut) blinks += t; shut = s; val n = if (it.lookX > 0.5f) 1 else if (it.lookX < -0.5f) -1 else 0; if (n != 0 && side == 0) looks += n > 0; side = n }
        val gaps = blinks.zipWithNext { x, y -> y - x }
        assertTrue("$gaps", gaps.size >= 8 && gaps.max() > gaps.min() * 1.6f)
        assertTrue("$looks", looks.size >= 5 && looks.toSet().size == 2)
    }

    // ---- the beak's clock (HudhudLips.Mouth)

    private fun tone(rate: Int, ms: Int) = ByteArray(rate * ms / 1000 * 2).also { b -> for (i in 0 until b.size / 2) { val v = (9_000 * kotlin.math.sin(i * 0.06)).toInt(); b[2 * i] = v.toByte(); b[2 * i + 1] = (v shr 8).toByte() } }

    @Test fun `the beak keeps to the sound that is heard, piece by piece`() {
        val m = HudhudLips.Mouth()
        assertEquals("nothing said", 0f, m.at(1_000), 0f)
        m.begin("a", 16_000, 1, true); m.add("a", tone(16_000, 400)); m.begin("b", 16_000, 1, true); m.add("b", ByteArray(16_000)); m.add("b", tone(16_000, 400))
        m.started("a", 5_000)
        assertTrue(m.at(5_200) > 0.6f); assertEquals("the first piece is over", 0f, m.at(5_600), 0f)
        m.started("b", 6_000)
        assertEquals("the second begins with a silence", 0f, m.at(6_200), 0.01f); assertTrue(m.at(6_700) > 0.6f)
        m.word("b", 6_800, 5, 16_000 / 2)   // half a second of the piece is heard now, not eight tenths
        assertTrue(m.at(6_900) > 0.6f); assertEquals(0f, m.at(7_300), 0f)
        m.clear(); assertEquals(0f, m.at(7_300), 0f)
    }

    @Test fun `without the sound the words move it, and without either it is a little open and still`() {
        val m = HudhudLips.Mouth()
        m.begin("a", 16_000, 1, false); m.add("a", tone(16_000, 400)); m.started("a", 1_000)
        assertEquals(0f, m.at(1_100), 0f)
        for (t in 1_600L..9_000L step 100) assertEquals(HudhudLips.UNKNOWN, m.at(t), 0f)
        m.word("a", 9_000, 6, 0)
        assertTrue(m.at(9_080) > 0.5f); assertEquals(0f, m.at(9_900), 0f)
        m.word("other", 9_900, 6, 0); assertEquals("another answer's word", 0f, m.at(9_980), 0f)
    }

    /** The owner, 24 Dec: closing, the folded wing stood out in the air. It turns over (its two drawings change places) by his side only, and the same way opening as closing. */
    @Test fun `a wing turns over by his side, not in the air`() {
        for (act in listOf(Act.PLAIN, Act.CASH, Act.JOY)) for (seed in 1..6) {
            val a = HudhudActing(seed); val at = ArrayList<Float>(); var was = false
            val rest = a.pose.raiseRight
            fun go(ms: Int) = a.run(ms) { val open = a.pose.right >= HudhudRig.SWAP; if (open != was) at += a.pose.raiseRight; was = open }
            a.doing(Doing.SPEAK); a.play(act); for (k in 0 until 3) { a.say(0.7f); go(1_300); a.say(0f); go(300) }; a.doing(Doing.REST); go(1_500)
            for (h in at) assertTrue("$act: turned over ${turned(h, rest)} degrees from his side", turned(h, rest) < 34f)
        }
    }
}
