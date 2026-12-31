package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot

/** Where Hudhud's pieces are drawn, at every frame of every movement: one of each, whole, joined at the thigh and the shoulder, his feet on the ground. */
class HudhudFigureTest {
    private val figure = HudhudFigure(pack)
    private fun each(step: Float = 0.25f, what: (String, Float, HudhudFigure.Pose) -> Unit) {
        val p = HudhudFigure.Pose()
        for (t in TRACKS) { var f = 0f; while (f < pack.frames(t) - 1) { pack.pose(t, f, p); figure.lay(p); what(t, f, p); f += step } }
    }
    private fun parts() = (0 until figure.count).map { figure[it] }
    /** A point of the drawing ([x], [y]) in the piece [name], where it is now. */
    private fun at(name: String, x: Float, y: Float): Pair<Float, Float>? {
        val part = parts().firstOrNull { it.name == name } ?: return null
        val piece = pack.piece(name)!!
        val c = ((x - piece.x) / piece.w * HudhudFigure.COLS).coerceIn(0f, HudhudFigure.COLS - 0.001f); val r = ((y - piece.y) / piece.h * HudhudFigure.ROWS).coerceIn(0f, HudhudFigure.ROWS - 0.001f)
        val i = r.toInt() * (HudhudFigure.COLS + 1) + c.toInt(); val u = c - c.toInt(); val v = r - r.toInt(); val w = HudhudFigure.COLS + 1
        fun mix(k: Int): Float { val q = part.corners; return (q[2 * i + k] * (1 - u) + q[2 * i + 2 + k] * u) * (1 - v) + (q[2 * (i + w) + k] * (1 - u) + q[2 * (i + w) + 2 + k] * u) * v }
        return mix(0) to mix(1)
    }

    @Test fun `there is one of him in every frame, and every piece is in the pack`() = each { t, f, _ ->
        val names = parts().map { it.name }
        assertEquals("$t $f", names.size, names.toSet().size)
        assertEquals("$t $f: heads $names", 1, names.count { it[0] == 'h' && it != "hole" && !it.endsWith("+") })
        assertEquals("$t $f: near wings $names", 1, names.count { it.matches(Regex("n[OLSC]\\d+")) })
        assertEquals("$t $f: far wings $names", 1, names.count { it.matches(Regex("f[OW]\\d+")) })
        assertEquals("$t $f: bodies $names", 1, names.count { it.startsWith("body") })
        assertEquals("$t $f: legs $names", 2, names.count { it.startsWith("leg") })
        for (p in parts()) for (v in p.corners) assertTrue("$t $f ${p.name} $v", v.isFinite() && v > -260f && v < 780f)
    }

    @Test fun `every piece a movement draws is among those it asked for`() {
        for (t in TRACKS) {
            val needs = HudhudFigure.needs(pack, t)
            val p = HudhudFigure.Pose()
            var f = 0f
            while (f < pack.frames(t) - 1) { pack.pose(t, f, p); figure.lay(p); for (q in parts()) assertTrue("$t $f ${q.name}", q.name in needs); f += 0.125f }
            // and on his way back to standing from anywhere in it
            val left = HudhudFigure.Pose()
            for (i in 0 until pack.frames(t) step 6) { pack.pose(t, i.toFloat(), p); for (k in 0..20) { left.fade(p, k / 20f); figure.lay(left); for (q in parts()) assertTrue("$t $i ${q.name}", q.name in needs) } }
        }
    }

    /** 31 Dec 2026, the owner: a leg came off when he sat, and looked broken in the air. */
    @Test fun `both legs begin at the thigh and end on the ground, however low he sits`() = each { t, f, p ->
        if (p.tuck > 0f || abs(p.legs) > 0.5f) return@each
        val k = HudhudFigure.K
        for ((leg, thigh, ankle) in listOf(Triple("legNear", 250f to 481f, 249f to 519f), Triple("legFar", 289f to 481f, 301f to 521f))) {
            val body = if (parts().any { it.name == "bodyUp" }) "bodyUp" else "body"
            val top = at(leg, thigh.first * k, thigh.second * k)!!; val joint = at(body, thigh.first * k, 478f * k)!!
            assertTrue("$t $f $leg is off its thigh by ${hypot(top.first - joint.first, top.second - joint.second)}", abs(top.first - joint.first) < 9f && top.second - joint.second < 9f)
            val foot = at(leg, ankle.first * k, (ankle.second + 6f) * k)!!
            assertEquals("$t $f $leg slides", ankle.first * k, foot.first, 2.5f); assertEquals("$t $f $leg leaves the ground", (ankle.second + 6f) * k - p.rise, foot.second, 3f)
        }
    }

    @Test fun `in the air both legs hang side by side and neither wing is higher than the other`() = each { t, f, p ->
        if (t != "fly") return@each
        val k = HudhudFigure.K
        val near = at("legNearAir", 249f * k, 530f * k)!!
        val far = parts().first { it.name.startsWith("legAir") }.name.let { at(it, 288f * k, 529f * k)!! }
        assertEquals("$f", near.second, far.second, 4f)
        assertEquals("$f", p.near, p.far, 0.01f)
    }

    @Test fun `the pack is what the app and the computer carry, and is small`() {
        assertTrue("${file().length()}", file().length() in 1_000_000L..2_900_000L)
        assertEquals(24f, HudhudActing.FPS, 0f)
        assertEquals("STAND", pack.heads[0])
        for (n in HudhudFigure.FIRST) if ("+" !in n) assertTrue(n, pack.piece(n) != null)
    }

    companion object {
        val TRACKS = listOf("stand", "salaam", "listen", "think", "read", "count", "tell", "puzzled", "warn", "soft", "glad", "sit", "bye", "takeoff", "fly", "land")
        fun file(): File = listOf("../app/src/main/assets/hudhud/bird.pack", "app/src/main/assets/hudhud/bird.pack").map(::File).first { it.isFile }
        val pack: HudhudPack by lazy { file().inputStream().use { HudhudPack.read(it) } }
    }
}
