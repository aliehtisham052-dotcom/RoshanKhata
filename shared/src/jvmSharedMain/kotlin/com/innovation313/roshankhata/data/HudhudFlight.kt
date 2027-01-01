package com.innovation313.roshankhata.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Where Hudhud is when he flies (25 Dec 2026). 26 Dec 2026, from the owner's recording: his place is at the top of the screen, so the old
 * path between the top and his place never left a thin band there, and two taps turned him upside down. One flight now, over the whole
 * screen wherever his place is, always upright, facing the way he goes; he starts and ends exactly in his place. Pure arithmetic on px.
 */
object HudhudFlight {

    /** One full turn about the screen is over by then at the latest; its time is [HudhudActing.flight]'s. */
    const val LOOP_MS = 5_000L

    /** Where he is drawn: the left and top of his box, how far he leans (degrees), which way he goes (-1 left, 1 right, 0 as before), how near. */
    class Spot(@JvmField val x: Float, @JvmField val y: Float, @JvmField val turn: Float, @JvmField val heading: Int = 0, @JvmField val scale: Float = 1f)

    /**
     * His flight at [t] (0 to 1): off his place, up across the screen and out past the far edge; unseen he turns round, comes back lower
     * down, nearer and so a little larger, sweeps across the lower screen and climbs home. [homeX], [homeY]: the left and top of his box
     * in its place; [side]: that box; [wide], [high]: the screen.
     */
    fun lap(t: Float, homeX: Float, homeY: Float, side: Float, wide: Float, high: Float): Spot {
        val right = (wide - side).coerceAtLeast(0f)
        val floor = (high - side).coerceAtLeast(0f)
        val near = homeX.coerceIn(0f, right)
        val goesRight = near + side / 2f <= wide / 2f
        val far = if (goesRight) right else 0f
        val gone = if (goesRight) wide + side * 0.3f else -side * 1.3f
        val middle = right / 2f
        val top = minOf(high * 0.06f, homeY)
        val upper = floor * 0.24f
        val lower = floor * 0.56f
        val bottom = floor * 0.72f
        val xs = floatArrayOf(homeX, middle, far, gone, far, middle, near, homeX)
        val ys = floatArrayOf(homeY, top, top + (upper - top) * 0.4f, (upper + lower) / 2f, bottom, bottom, lower * 0.7f, homeY)
        val p = t.coerceIn(0f, 1f)
        if (p == 0f || p == 1f) return Spot(homeX, homeY, 0f)
        // eased only at the two ends, so that he takes off and lands gently and keeps one speed between
        val e = 0.5f * p + 0.5f * p * p * (3f - 2f * p)
        val at = e * (xs.size - 1)
        val i = at.toInt().coerceAtMost(xs.size - 2)
        val f = at - i
        val x = curve(xs, i, f).coerceIn(-side * 2f, wide + side)
        val y = curve(ys, i, f).coerceIn(0f, maxOf(homeY, floor))
        // he leans into the way he is going, and is upright again as he lands
        val going = curve(xs, i, (f + 0.05f).coerceAtMost(1f)) - curve(xs, i, f)
        val lean = (going / side * 20f).coerceIn(-4f, 4f) * sin(PI.toFloat() * p)
        val heading = if (abs(going) < side * 0.02f) 0 else if (going > 0f) 1 else -1
        val scale = if (p <= 0.5f) 1f else 1f + 0.3f * sin(PI.toFloat() * (p - 0.5f) * 2f)
        return Spot(x, y, lean, heading, scale)
    }

    /** Where he is on a flight across: how far from his place, how high in px, which way he faces ([face]: the same, on its way round) and how big. */
    class Step(@JvmField val x: Float, @JvmField val lift: Float, @JvmField val heading: Int, @JvmField val scale: Float = 1f, @JvmField val face: Float = heading.toFloat())

    /** So much smaller he is at the top of his way across: he goes over the page, away from the eye and back, and there is air over him to fly in. */
    const val AWAY = 0.3f
    /** The last of the way, in which he comes round to look back over the page. */
    private const val ROUND = 0.12f
    /** He is never thinner than this while he comes round: a picture turned on its edge was one line for a frame (BC-3957). */
    const val THIN = 0.45f

    /** Which way he looks where he stands, [x] px from the middle: over the page, never out of it, so his next flight needs no turn first. */
    fun faces(x: Float): Int = if (x > 0.5f) -1 else 1

    /** Round from looking [from] to looking [to] at [u] (0 to 1) of it: narrower, over, and wide again. */
    fun round(from: Int, to: Int, u: Float): Float =
        if (from == to) to.toFloat() else if (u < 0.5f) from * (1f - (1f - THIN) * HudhudFigure.smooth(u * 2f)) else to * (THIN + (1f - THIN) * HudhudFigure.smooth(u * 2f - 1f))

    /**
     * At [t] (0 to 1) of a flight from [from] to [to] px off his place: eased at both ends, up in an arc of [high] px, facing the way
     * he goes; as he comes down he turns to look over the page ([faces]). [Step.lift] is in px here. What his wings do meanwhile is
     * [HudhudActing]'s, which also keeps the time ([HudhudActing.flight]): since 31 Dec 2026 there is one clock, so he never hangs in the
     * air on standing legs (BC-3950).
     */
    fun cross(t: Float, from: Float, to: Float, high: Float): Step {
        val p = t.coerceIn(0f, 1f)
        val e = p * p * (3f - 2f * p)
        val way = if (to >= from) 1 else -1
        val top = sin(PI.toFloat() * p)
        // only a man who stood looking the other way (one from the page's middle) turns as he leaves
        val was = faces(from)
        val face = if (p < ROUND && was != way) round(was, way, p / ROUND) else round(way, faces(to), (p - 1f + ROUND) / ROUND)
        return Step(from + (to - from) * e, high * top, if (face > 0f) 1 else -1, 1f - AWAY * top, face)
    }

    /** How high he may go on his way across, a stage [side] px high: as he grows smaller, so his crest never reaches the words over him. */
    fun over(side: Float): Float = side * AWAY * 0.86f

    /**
     * His place at the [right] or the left of a page with [beside] px at each side of his square of [side] px: what he is drawn on stands
     * whole on the page, his tail a little from its edge; he looks over the page from both ([faces]). From the middle, in px.
     */
    fun perch(right: Boolean, beside: Float, side: Float): Float = (beside + side * TAIL_FREE) * if (right) 1f else -1f

    /** Empty air in his square beside his tail, less a little to the page's edge. */
    private const val TAIL_FREE = 0.12f

    /**
     * How he holds himself at [air] of a flight (0 off the ground, 1 on it again): his legs go back together only as he leaves the ground
     * ([leaves]; else he is in the air already), and before he touches it he leans back and lets them down (BC-3950).
     */
    fun hold(o: HudhudFigure.Pose, air: Float, leaves: Boolean) {
        val up = if (leaves) HudhudFigure.smooth(air / 0.14f) else 1f
        val k = minOf(up, HudhudFigure.smooth((1f - air) / 0.16f))
        val flare = HudhudFigure.smooth((air - 0.6f) / 0.3f)
        // they hang still: swung with every beat of his wings they looked loose (1 Jan 2027, the owner, BC-3958)
        val sway = if (o.tuck > 0f) (o.legs - 35f) * 0.06f else 0f
        o.tuck = k
        o.legs = k * (44f - 38f * flare + sway)
        o.lean += k * (10f - 15f * flare)
    }

    /**
     * At [t] (0 to 1) of his coming, as the sheet opens (31 Dec 2026, his film): from [from] px beside his place and [high] px over it, down
     * in one easy line that ends at his feet.
     */
    fun arrive(t: Float, from: Float, high: Float): Step {
        val p = t.coerceIn(0f, 1f)
        val left = 1f - p
        return Step(from * (1f - p * p * (3f - 2f * p)), high * left * left * left, 1)
    }

    /** A smooth way through the points (Catmull-Rom), from point [i] to the next, [f] of the way. */
    private fun curve(v: FloatArray, i: Int, f: Float): Float {
        val a = v[(i - 1).coerceAtLeast(0)]
        val b = v[i]
        val c = v[i + 1]
        val d = v[(i + 2).coerceAtMost(v.size - 1)]
        return 0.5f * (2f * b + (c - a) * f + (2f * a - 5f * b + 4f * c - d) * f * f + (3f * b - a - 3f * c + d) * f * f * f)
    }
}
