package com.innovation313.roshankhata.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Where Hudhud is when he flies (25 Dec 2026). 26 Dec 2026, from the owner's recording: his place is at the top of the screen, so the old
 * path between the top and his place never left a thin band there, and two taps turned him upside down. One flight now, over the whole
 * screen wherever his place is, always upright, facing the way he goes; he starts and ends exactly in his place. Pure arithmetic on px.
 */
object HudhudFlight {

    /** One full turn about the screen. */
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

    /** Where he is on a flight across: how far from his place, how high in px, which way he faces. */
    class Step(@JvmField val x: Float, @JvmField val lift: Float, @JvmField val heading: Int)

    /** From one side of the first screen to the other (28 Dec 2026, the owner: one tap flies him across, the next brings him back). */
    const val CROSS_MS = 1_700L

    /**
     * At [t] (0 to 1) of a flight from [from] to [to] px off his place: eased at both ends, up in an arc of [high] px, facing the way
     * he goes until he lands. [Step.lift] is in px here.
     */
    fun cross(t: Float, from: Float, to: Float, high: Float): Step {
        val p = t.coerceIn(0f, 1f)
        val e = p * p * (3f - 2f * p)
        val way = if (to >= from) 1 else -1
        return Step(from + (to - from) * e, high * sin(PI.toFloat() * p), if (p >= 1f) 1 else way)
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
