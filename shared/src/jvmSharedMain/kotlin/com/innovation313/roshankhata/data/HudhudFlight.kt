package com.innovation313.roshankhata.data

import kotlin.math.PI
import kotlin.math.sin

/**
 * Where Hudhud is when he leaves his place for a moment (25 Dec 2026, the owner: "screen ke upar aik martaba ure", and a different act for
 * each tap). Pure arithmetic on the screen's own px; the phone draws him there. He always starts and ends exactly in his place and is never
 * carried off the screen.
 */
object HudhudFlight {

    /** One full turn about the screen. */
    const val LOOP_MS = 3_000L
    /** One somersault in the air. */
    const val SPIN_MS = 900L

    /** Where he is drawn: the left and top of his box, and how far he is turned about its middle, in degrees. */
    class Spot(@JvmField val x: Float, @JvmField val y: Float, @JvmField val turn: Float)

    /**
     * His lap at [t] (0 to 1): out to the far side, up to the top, across it and down again. [homeX], [homeY]: the left and top of his box
     * in its place; [side]: that box; [wide], [high]: the screen.
     */
    fun lap(t: Float, homeX: Float, homeY: Float, side: Float, wide: Float, high: Float): Spot {
        val right = (wide - side).coerceAtLeast(0f)
        val near = homeX.coerceIn(0f, right)
        val far = if (near + side / 2f <= wide / 2f) right else 0f
        val top = minOf(high * 0.08f, homeY)
        val middle = top + (homeY - top) * 0.55f
        val xs = floatArrayOf(homeX, far, far, right / 2f, near, near, homeX)
        val ys = floatArrayOf(homeY, middle, top + (homeY - top) * 0.12f, top, top + (homeY - top) * 0.15f, middle, homeY)
        val p = t.coerceIn(0f, 1f)
        if (p == 0f || p == 1f) return Spot(homeX, homeY, 0f)
        // eased, so that he takes off and lands gently
        val e = p * p * (3f - 2f * p)
        val at = e * (xs.size - 1)
        val i = at.toInt().coerceAtMost(xs.size - 2)
        val f = at - i
        val x = curve(xs, i, f).coerceIn(minOf(0f, homeX), maxOf(right, homeX))
        val y = curve(ys, i, f).coerceIn(0f, maxOf(homeY, (high - side).coerceAtLeast(0f)))
        // he leans into the way he is going, and is upright again as he lands
        val going = curve(xs, i, (f + 0.05f).coerceAtMost(1f)) - curve(xs, i, f)
        val lean = (going / side * 40f).coerceIn(-14f, 14f) * sin(PI.toFloat() * p)
        return Spot(x, y, lean)
    }

    /** A somersault at [t] (0 to 1): up, once right round, and down on the same feet. */
    fun spin(t: Float, homeX: Float, homeY: Float, side: Float): Spot {
        val p = t.coerceIn(0f, 1f)
        if (p == 0f || p == 1f) return Spot(homeX, homeY, 0f)
        val up = sin(PI.toFloat() * p) * minOf(side * 0.8f, homeY)
        return Spot(homeX, homeY - up, 360f * p * p * (3f - 2f * p))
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
