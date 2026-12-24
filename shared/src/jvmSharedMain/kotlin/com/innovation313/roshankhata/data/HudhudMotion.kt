package com.innovation313.roshankhata.data

import kotlin.math.PI
import kotlin.math.sin

/**
 * Hudhud's breath (22 Dec 2026, BC-1593): how deep, how often, and when a phone left open on the counter sees him still. His other movements
 * stood here too until he got his parts (wp33, 23 Dec 2026): they are [HudhudActing]'s now. Pure.
 */
object HudhudMotion {

    /** One breath, and how often he takes one: at rest, and while he speaks. */
    const val BREATH_MS = 2_400L
    const val REST_EVERY_MS = 6_000L
    const val SPEAK_EVERY_MS = 4_000L
    /** After this long at rest he is still. */
    const val STILL_AFTER_MS = 60_000L

    /** How full his chest is [t] milliseconds into a rest, breathing once [every]: 0 at both ends of a breath and between breaths, 1 at the height of one. */
    fun breath(t: Long, every: Long = REST_EVERY_MS): Float {
        val into = t.coerceAtLeast(0L) % every.coerceAtLeast(BREATH_MS)
        if (into >= BREATH_MS) return 0f
        val half = sin(PI * into / BREATH_MS)
        return (half * half).toFloat()
    }
}
