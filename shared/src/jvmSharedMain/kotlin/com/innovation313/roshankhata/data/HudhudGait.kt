package com.innovation313.roshankhata.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * How Hudhud walks (28 Dec 2026, the owner: he looks where he is going and both legs take turns): side on, to a place and back, each
 * foot staying where it is put while the body goes over it. Pure arithmetic in his own 512 units; the pieces he is drawn from are the
 * walk_* pictures.
 */
object HudhudGait {
    /** One step of both legs, in milliseconds, and how far it takes him. */
    const val PERIOD_MS = 750f
    const val STRIDE = 51.9f
    private const val ON_GROUND = 0.6f
    /** His speed: a foot on the ground goes back under him exactly as fast as he goes on, so it does not slide. */
    const val SPEED = STRIDE / (ON_GROUND * PERIOD_MS)
    /** The most he goes to one side. */
    const val MOST = 180f
    /** His rest at the far end, and how long a step takes to begin and to end. */
    const val PAUSE_MS = 500f
    private const val EASE_MS = 250f
    private const val LIFT = 16.2f
    private const val TOE_DEGREES = 28f
    private const val SET = 4.3f
    private const val DIP = 2.7f

    /** A leg: its knee and ankle as he is drawn standing side on. */
    class Leg(@JvmField val kneeX: Float, @JvmField val kneeY: Float, @JvmField val ankleX: Float, @JvmField val ankleY: Float)

    val NEAR = Leg(206f, 440.3f, 194.9f, 479.4f)
    val FAR = Leg(261.9f, 440.4f, 292.1f, 477.1f)

    /** A foot now: where its ankle is, how high it is lifted and how far its toes hang. */
    class Foot(@JvmField val ankleX: Float, @JvmField val ankleY: Float, @JvmField val toes: Float)

    /** Him on the walk: how far from his place, which way he faces, how far his body dips, his two feet. */
    class Pose(@JvmField val x: Float, @JvmField val heading: Int, @JvmField val dip: Float, @JvmField val near: Foot, @JvmField val far: Foot)

    /** How long one way takes, and the whole walk there and back, for [reach] units. */
    fun leg(reach: Float): Float = minOf(abs(reach), MOST) / SPEED
    fun whole(reach: Float): Float = 2f * leg(reach) + PAUSE_MS

    fun at(ms: Float, reach: Float): Pose {
        val one = leg(reach)
        val to = minOf(abs(reach), MOST) * if (reach < 0f) -1f else 1f
        val back = ms >= one + PAUSE_MS
        val t = if (back) ms - one - PAUSE_MS else ms
        val gone = (SPEED * t.coerceIn(0f, one)) * if (to < 0f) -1f else 1f
        // stepping grows from standing and settles into it again
        val e = smooth(t / EASE_MS) * smooth((one - t) / EASE_MS)
        val phase = (t / PERIOD_MS).let { it - it.toInt() }
        val way = if (to < 0f) -1 else 1
        return Pose(
            if (back) to - gone else gone,
            if (back) -way else way,
            DIP * abs(sin(2f * PI.toFloat() * t / PERIOD_MS)) * e,
            foot(NEAR, phase, e),
            foot(FAR, (phase + 0.5f) % 1f, e)
        )
    }

    private fun foot(leg: Leg, phase: Float, e: Float): Foot {
        var off = 0f
        var lift = 0f
        var toes = 0f
        if (phase < ON_GROUND) off = STRIDE / 2f - STRIDE * phase / ON_GROUND
        else {
            val q = (phase - ON_GROUND) / (1f - ON_GROUND)
            val s = sin(PI.toFloat() * q)
            off = -STRIDE / 2f + STRIDE * smooth(q)
            lift = LIFT * s
            toes = TOE_DEGREES * s * (1f - q) - 7f * s * q
        }
        val rest = leg.ankleX - leg.kneeX
        return Foot(leg.kneeX + rest * (1f - e) + (off + SET) * e, leg.ankleY - lift * e, toes * e)
    }

    private fun smooth(x: Float): Float = x.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
}
