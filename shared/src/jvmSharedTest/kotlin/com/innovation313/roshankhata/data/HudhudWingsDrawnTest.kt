package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudActing.Act
import com.innovation313.roshankhata.data.HudhudActing.Doing
import com.innovation313.roshankhata.data.HudhudActing.Thought
import com.innovation313.roshankhata.data.HudhudRig.Part
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot

/**
 * Hudhud drawn as the phone draws him, in every frame of every act and thought, at half size (wp33, 23 Dec 2026; the wing at his chin was a cut-off piece with
 * air between it and his shoulder, and nothing that measured angles saw it). Each wing is there, in one piece with his body, and joined to
 * it at the shoulder. The shapes are the parts' own (resources/bird/masks.txt, written by scripts/bird/build_parts.py).
 */
class HudhudWingsDrawnTest {

    private class Mask(val w: Int, val h: Int, val on: BooleanArray)

    private val masks: Map<String, Mask> = requireNotNull(javaClass.classLoader.getResource("bird/masks.txt")).readText().trim().lines().associate { l ->
        val f = l.split(' '); val rows = f.drop(1); val w = rows[0].length * 4
        f[0] to Mask(w, rows.size, BooleanArray(w * rows.size) { i -> rows[i / w][i % w / 4].digitToInt(16) shr (3 - i % 4) and 1 == 1 })
    }
    private fun mask(p: Part): Mask = masks.getValue(p.name.lowercase().replace("_", ""))
    private val rig = HudhudRig()
    private val c = FloatArray(4_000)

    private fun paint(part: Part, pose: HudhudActing.Pose, into: BooleanArray) {
        if (!rig.corners(part, pose, c) || rig.alpha(part, pose) < 0.5f) return
        val m = mask(part); val across = part.cols + 1
        for (r in 0 until part.rows) for (q in 0 until part.cols) {
            val a = r * across + q
            for (t in arrayOf(intArrayOf(a, a + 1, a + across + 1), intArrayOf(a, a + across + 1, a + across))) {
                fun x(i: Int) = c[2 * t[i]] / 2 + OFF
                fun y(i: Int) = c[2 * t[i] + 1] / 2 + OFF
                fun u(i: Int) = (t[i] % across).toFloat() / part.cols * part.w / 2
                fun v(i: Int) = (t[i] / across).toFloat() / part.rows * part.h / 2
                val area = (x(1) - x(0)) * (y(2) - y(0)) - (x(2) - x(0)) * (y(1) - y(0))
                if (area == 0f) continue
                for (py in floor(minOf(y(0), y(1), y(2))).toInt().coerceAtLeast(0)..ceil(maxOf(y(0), y(1), y(2))).toInt().coerceAtMost(SIDE - 1))
                    for (px in floor(minOf(x(0), x(1), x(2))).toInt().coerceAtLeast(0)..ceil(maxOf(x(0), x(1), x(2))).toInt().coerceAtMost(SIDE - 1)) {
                        val sx = px + 0.5f; val sy = py + 0.5f
                        val b = ((sx - x(0)) * (y(2) - y(0)) - (x(2) - x(0)) * (sy - y(0))) / area; val g = ((x(1) - x(0)) * (sy - y(0)) - (sx - x(0)) * (y(1) - y(0))) / area
                        if (b < -0.001f || g < -0.001f || b + g > 1.001f) continue
                        val mx = (u(0) + b * (u(1) - u(0)) + g * (u(2) - u(0))).toInt(); val my = (v(0) + b * (v(1) - v(0)) + g * (v(2) - v(0))).toInt()
                        if (mx in 0 until m.w && my in 0 until m.h && m.on[my * m.w + mx]) into[py * SIDE + px] = true
                    }
            }
        }
    }

    private val hisLeft = listOf(Part.FOLD, Part.FAR, Part.GLAD_R)
    private val hisRight = listOf(Part.NEAR, Part.GLAD_L)
    private val resting = HashMap<Boolean, Int>()

    /** What is wrong with a wing in this frame, or null. */
    private fun fault(right: Boolean, pose: HudhudActing.Pose): String? {
        val body = BooleanArray(SIDE * SIDE); paint(Part.BODY, pose, body)
        val wing = BooleanArray(SIDE * SIDE); for (p in if (right) hisRight else hisLeft) paint(p, pose, wing)
        // his left wing is behind the waistcoat: only what shows beside it counts
        if (!right) for (i in wing.indices) if (body[i]) wing[i] = false
        val area = wing.count { it }
        val whole = resting.getOrPut(right) { area }
        if (area < 0.6f * whole) return "only $area of $whole spots of it are seen"
        val s = rig.shoulder(right, pose)
        // joined at the shoulder: near it a spot of the wing lies on the body or right beside it
        val reach = REACH; var joined = false
        val seen = BooleanArray(SIDE * SIDE); val way = ArrayDeque<Int>()
        for (i in wing.indices) if (wing[i]) {
            val x = i % SIDE; val y = i / SIDE
            if (x == 0 || y == 0 || x == SIDE - 1 || y == SIDE - 1) continue
            var by = body[i]
            for (dy in -1..1) for (dx in -1..1) if (body[i + dy * SIDE + dx]) by = true
            if (by) { seen[i] = true; way += i; if (hypot(x - s[0] / 2 - OFF, y - s[1] / 2 - OFF) < reach) joined = true }
        }
        if (!joined) return "nothing of it touches him at the shoulder"
        while (way.isNotEmpty()) { val i = way.removeFirst(); for (dy in -1..1) for (dx in -1..1) { val n = i + dy * SIDE + dx; if (n in wing.indices && wing[n] && !seen[n]) { seen[n] = true; way += n } } }
        val on = seen.count { it }
        return if (on < 0.97f * area) "${area - on} of $area spots of it hang in the air" else null
    }

    private fun check(name: String, play: (HudhudActing, (Int) -> Unit) -> Unit) {
        val a = HudhudActing(); resting.clear(); fault(true, a.pose); fault(false, a.pose)
        var n = 0
        play(a) { ms -> repeat(ms / 67) { a.step(1000f / 30); a.step(1000f / 30); n++; for (right in listOf(true, false)) fault(right, a.pose)?.let { throw AssertionError("$name, ${n * 67} ms, his ${if (right) "right" else "left"} wing: $it") } } }
    }

    @Test fun `in every act both wings are there and joined to him`() {
        for (m in Act.entries) check("$m") { a, go -> repeat(2) { a.doing(Doing.SPEAK); a.play(m); a.say(0.7f); go(3_400); a.doing(Doing.REST); go(700) } }
    }

    @Test fun `in every thought both wings are there and joined to him`() {
        for (t in Thought.entries) check("$t") { a, go -> repeat(3) { a.doing(Doing.THINK); a.think(t); go(3_000); a.doing(Doing.SPEAK); a.play(Act.LEDGER); go(900) } }
    }

    @Test fun `the shapes are the parts'`() {
        for (p in Part.entries) if (p != Part.LID1 && p != Part.LID2 && p != Part.UNDER1 && p != Part.UNDER2) assertTrue("$p", mask(p).let { it.h == (p.h + 1) / 2 && it.w >= p.w / 2 })
    }

    private companion object {
        /** Half of the drawing's 512, and room round it for a wing that reaches out. */
        const val OFF = 24
        const val SIDE = 256 + 2 * OFF
        /** Of the shoulder, at half size. */
        const val REACH = 26f
    }
}
