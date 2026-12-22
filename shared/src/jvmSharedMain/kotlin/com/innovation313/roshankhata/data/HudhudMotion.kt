package com.innovation313.roshankhata.data

import kotlin.math.PI
import kotlin.math.sin

/**
 * The arithmetic of Hudhud's small movements on his one perch (22 Dec 2026, BC-1593; the owner: his flying about looked aimless). Until then
 * he had three perches and flew between them on arcs worked out here. Now each thing he does has one calm movement of its own, and
 * these are its limits, held by HudhudMotionTest: he breathes while he rests and speaks, sways a little while he looks in the book,
 * leans towards the voice while he listens. Pure; the phone draws it (ui/HudhudActs).
 */
object HudhudMotion {

    /** One breath, and how often he takes one: at rest, and while he speaks. */
    const val BREATH_MS = 2_400L
    const val REST_EVERY_MS = 6_000L
    const val SPEAK_EVERY_MS = 4_000L
    /** How much a breath raises him: under two pixels in a hundred. */
    const val BREATH = 0.018f
    /** After this long at rest he is still: nothing moves on a phone left open on the counter. */
    const val STILL_AFTER_MS = 60_000L

    const val SWAY_DEG = 1.5f
    const val SWAY_MS = 2_800L
    const val LEAN_DEG = 6f

    /** No act rises higher or lasts longer than this. */
    const val MAX_RISE_DP = 26f
    const val MAX_ACT_MS = 2_000L
    /** A change of what he is doing ends an act within this. */
    const val INTERRUPT_MS = 120L

    /** His height at [t] milliseconds into a rest, breathing once [every]: 1 at both ends of a breath and between breaths. */
    fun breathScale(t: Long, every: Long = REST_EVERY_MS): Float {
        val into = t.coerceAtLeast(0L) % every.coerceAtLeast(BREATH_MS)
        if (into >= BREATH_MS) return 1f
        val half = sin(PI * into / BREATH_MS)
        return 1f + BREATH * (half * half).toFloat()
    }

    /** His turn from side to side at [t] milliseconds of looking in the book, in degrees; it starts from upright. */
    fun swayDegrees(t: Long): Float = SWAY_DEG * sin(2.0 * PI * (t.coerceAtLeast(0L) % SWAY_MS) / SWAY_MS).toFloat()

    /** How far he leans towards a voice of [level] (0 to 1), in degrees. */
    fun leanDegrees(level: Float): Float = LEAN_DEG * level.coerceIn(0f, 1f)

    /** What he can be asked to do, in his place, and how long each lasts. [LITTLE_HOP] answers a tap and good news. */
    enum class Act(val millis: Long) { FLAP(1_300L), HOP(1_140L), DANCE(1_780L), LITTLE_HOP(380L) }

    /**
     * Where he is during an act: aside and up from his perch in dp, his turn in degrees, his height (1 is his own), and his wings
     * raised, folded, or (null) as the drawing of what he is doing has them.
     */
    data class Place(val xDp: Float, val riseDp: Float, val turn: Float, val scaleY: Float, val wingsUp: Boolean?)

    private val REST = Place(0f, 0f, 0f, 1f, null)

    /** His place [t] milliseconds into [act]: on his perch, upright, at both ends of it. */
    fun at(act: Act, t: Long): Place {
        if (t <= 0L || t >= act.millis) return REST
        val part = t.toFloat() / act.millis
        return when (act) {
            // Up from the perch, four beats of the wings, and down again.
            Act.FLAP -> Place(0f, FLAP_DP * arch(part), 0f, 1f, wingsUp = (part * 8).toInt() % 2 == 0)
            // Three hops, each lower than the one before.
            Act.HOP -> hop(part * 3, 24f, 0.75f)
            Act.LITTLE_HOP -> hop(part, 8f, 1f)
            // Two steps each way with a small lean, his wings opening on the second.
            Act.DANCE -> {
                val fade = arch(part)
                val step = sin(2.0 * PI * 2 * part).toFloat()
                Place(10f * step * fade, 4f * kotlin.math.abs(step) * fade, 7f * step * fade, 1f, wingsUp = part in 0.5f..0.9f)
            }
        }
    }

    private const val FLAP_DP = 26f

    /** One of [hops] equal hops: [high] dp, each next one [less] of the last. */
    private fun hop(hops: Float, high: Float, less: Float): Place {
        val n = hops.toInt()
        val up = arch(hops - n)
        var top = high
        repeat(n) { top *= less }
        return Place(0f, top * up, 0f, 1f, wingsUp = null)
    }

    /** 0 at both ends, 1 in the middle. */
    private fun arch(part: Float): Float = sin(PI * part.coerceIn(0f, 1f)).toFloat()
}
