package com.innovation313.roshankhata.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * The page Hudhud stands on, as in the film the owner approved on 31 Dec 2026: one quiet page, and behind him a soft light that lives with the
 * talk. At rest and with an answer it is warm and still; while he listens it is green and rises with the owner's voice; while he looks in the
 * book gold goes round him. His shadow on the ground is his own shape ([shade]), so it opens when his wings do.
 *
 * Pure: the phone (HudhudSceneDrawable, HudhudGround) and the computer (HudhudStage) draw the same numbers. Lengths are in the page's own dp,
 * drawn for a page [WIDE] dp wide, from the middle of his feet: x to the right, y down.
 */
object HudhudScene {

    const val WIDE = 360f
    /** A page wider than this many times [WIDE] has its light no bigger. */
    const val WIDEST = 1.3f

    /** The page from its top to its foot: where each colour stands. */
    val PAGE_AT = floatArrayOf(0f, 0.45f, 0.76f, 1f)

    /** A light's edge: how much of it is left at each part of its way out (a blur's own fall). */
    val SOFT_AT = floatArrayOf(0f, 0.25f, 0.45f, 0.64f, 0.82f, 1f)
    val SOFT = floatArrayOf(1f, 0.90f, 0.66f, 0.35f, 0.11f, 0f)

    /** The colours of a day and of a night, as ARGB. The [core] is the page's own near-colour: it keeps the middle clear behind him. */
    class Look internal constructor(
        val page: IntArray, val warm: Int, val leaf: Int, val hear: Int, val deep: Int, val core: Int,
        val gold: Int, val pale: Int, val mint: Int, val rise: Int, val floor: Int, val shadow: Int
    )

    val DAY = Look(
        intArrayOf(argb(0xFFFAFAF6), argb(0xFFF1F4ED), argb(0xFFE3EBE3), argb(0xFFD8E3DA)),
        warm = argb(0xF2FFF6DA), leaf = argb(0x8CBFE2CB), hear = argb(0xB8A0DDB8), deep = argb(0x6B56BA82), core = argb(0xF2FFFFFF),
        gold = argb(0xC7E2AA28), pale = argb(0xA6FFE28C), mint = argb(0x8278C89B), rise = argb(0x8C40AA70), floor = argb(0x9EFFFFFF), shadow = argb(0x45000000)
    )
    val NIGHT = Look(
        intArrayOf(argb(0xFF141B17), argb(0xFF17201B), argb(0xFF1B2721), argb(0xFF1F2C25)),
        warm = argb(0x8C3E3A24), leaf = argb(0x66285140), hear = argb(0x8C1F6B46), deep = argb(0x662E9A66), core = argb(0xE618211C),
        gold = argb(0x99B98A2B), pale = argb(0x73806A33), mint = argb(0x592F8F68), rise = argb(0x732F8F5F), floor = argb(0x662E4036), shadow = argb(0x73000000)
    )

    fun look(night: Boolean): Look = if (night) NIGHT else DAY

    private fun argb(v: Long): Int = v.toInt()

    /**
     * The light at a moment. [lay] fills the ovals to draw in their order ([count] of them: [x], [y], [rx], [ry], [colour], [alpha]); the
     * last, [rising], is measured from the page's own bottom edge, not from his feet. [loops] false (a weak phone, animations off): a look
     * comes and goes, and then stands still.
     */
    class Light(night: Boolean) {
        private val look = look(night)
        private val hue = intArrayOf(
            look.warm, look.leaf,
            look.hear, look.deep, look.core,
            look.gold, look.gold, look.gold, look.pale, look.pale, look.pale, look.mint, look.mint, look.core,
            look.floor, look.rise
        )
        val count = hue.size
        val rising = hue.size - 1
        val x = FloatArray(count)
        val y = FloatArray(count)
        val rx = FloatArray(count)
        val ry = FloatArray(count)
        val alpha = FloatArray(count)
        fun colour(i: Int): Int = hue[i]

        var loops = true
        private var phase = HudhudVoiceMode.Phase.IDLE
        private var rest = 1f
        private var hears = 0f
        private var thinks = 0f
        private var loud = 0f
        private var voice = 0f
        private var t = 0f

        init { lay() }

        fun show(p: HudhudVoiceMode.Phase) { phase = p }

        /** How loud the owner is, 0 to 1. */
        fun hear(level: Float) { voice = if (level.isNaN()) 0f else level.coerceIn(0f, 1f) }

        private fun wants(p: HudhudVoiceMode.Phase) = if (phase == p) 1f else 0f
        private val wantsRest get() = 1f - wants(HudhudVoiceMode.Phase.LISTENING) - wants(HudhudVoiceMode.Phase.THINKING)

        /** The voice as it is shown (eased), and the time the looks run on, in seconds. */
        val volume: Float get() = loud
        val time: Float get() = t

        /** Whether there is more to show after this moment; false: nothing changes until [show]. */
        val moving: Boolean
            get() = rest != wantsRest || hears != wants(HudhudVoiceMode.Phase.LISTENING) || thinks != wants(HudhudVoiceMode.Phase.THINKING) ||
                (loops && phase != HudhudVoiceMode.Phase.IDLE)

        /** [ms] later. */
        fun step(ms: Float) {
            val dt = ms.coerceIn(0f, MOST_STEP_MS)
            rest = toward(rest, wantsRest, dt / TURN_MS)
            hears = toward(hears, wants(HudhudVoiceMode.Phase.LISTENING), dt / TURN_MS)
            thinks = toward(thinks, wants(HudhudVoiceMode.Phase.THINKING), dt / TURN_MS)
            if (loops) {
                t += dt / 1000f
                val to = if (phase == HudhudVoiceMode.Phase.LISTENING) voice else 0f
                loud += (to - loud) * (1f - 0.65f.pow(dt / 42f))
            }
            lay()
        }

        /** Straight to the end of the look in hand, for where nothing moves. */
        fun settle() {
            rest = wantsRest; hears = wants(HudhudVoiceMode.Phase.LISTENING); thinks = wants(HudhudVoiceMode.Phase.THINKING); loud = 0f
            lay()
        }

        private fun toward(from: Float, to: Float, by: Float): Float =
            if (abs(to - from) <= by) to else if (to > from) from + by else from - by

        private fun ease(v: Float) = v * v * (3f - 2f * v)

        private fun spot(i: Int, ax: Float, ay: Float, w: Float, h: Float, a: Float) { x[i] = ax; y[i] = ay; rx[i] = w; ry[i] = h; alpha[i] = a.coerceIn(0f, 1f) }

        private fun lay() {
            val r = ease(rest); val h = ease(hears); val g = ease(thinks)
            // He speaks: the warm light breathes with him, hardly seen.
            val breath = if (loops && phase == HudhudVoiceMode.Phase.SPEAKING) 1f + 0.03f * sin(t * 1.8f) else 1f
            spot(0, 0f, -175f, 235f * breath, 225f * breath, r)
            spot(1, 75f, -160f, 180f * breath, 175f * breath, r)
            val grow = 0.92f + 0.13f * loud
            val sway = if (loops) 6f * sin(t * 2.1f) else 0f
            val lit = h * (0.62f + 0.38f * loud)
            spot(2, sway, -170f, 260f * grow, 245f * grow, lit)
            spot(3, sway - 105f, -75f, 185f * grow, 165f * grow, lit)
            spot(4, 0f, -175f, 185f, 190f, h)
            // Gold, pale gold and a little green on a ring round him; a turn takes 2.7 s.
            val turn = if (loops) t * (2.0 * PI / 2.7).toFloat() else 0f
            for (k in RING.indices) {
                val at = turn + RING[k]
                spot(5 + k, RING_R * cos(at), -180f + RING_R * sin(at), 132f, 132f, g * RING_LEFT[k])
            }
            spot(13, 0f, -180f, 175f, 175f, g)
            spot(14, 0f, 9f, 250f, 65f, 1f)
            spot(15, 0f, -20f + 26f - 46f * loud, 220f, 130f, h * (0.35f + 0.65f * loud))
        }

        private companion object {
            const val TURN_MS = 420f
            const val MOST_STEP_MS = 64f
            const val RING_R = 112f
            /** Eight lights a step apart, so they run into one: gold, then pale, then green, and how strong each is. */
            val RING = FloatArray(8) { (it * PI / 4).toFloat() }
            val RING_LEFT = floatArrayOf(0.55f, 0.85f, 0.75f, 0.75f, 0.45f, 0.30f, 0.60f, 0.60f)
        }
    }

    /** The bars of the owner's voice in the box: how high bar [i] of [BARS] is, 0 to 1, at [t] seconds with the voice at [loud]. */
    const val BARS = 30
    fun bar(i: Int, t: Float, loud: Float): Float {
        val off = (i - (BARS - 1) / 2f) / 9f
        val hill = exp(-off * off)
        val beat = 0.25f + 0.75f * abs(sin(t * 11f + i * 1.35f) * cos(t * 5f + i * 0.6f))
        return (0.12f + 0.88f * hill * beat * (0.35f + 0.65f * loud.coerceIn(0f, 1f))).coerceIn(0f, 1f)
    }

    // ------------------------------------------------------------------------------------------------ his shadow

    /** The side of the small picture his shadow is made in. */
    const val SHADE = 72
    /** Its lie on the ground: how high it is of his height, and how far it leans to the right of its own height. */
    const val SHADE_HIGH = 0.21f
    const val SHADE_LEAN = 0.90f

    /** How much of his shadow is left when he is [rise] of his own height over the ground. */
    fun shadeLeft(rise: Float): Float = 1f - 0.72f * (rise / 0.95f).coerceIn(0f, 1f)

    /**
     * Turns him, drawn small ([px], [SHADE] by [SHADE] ARGB, any colours), into his shadow in the same array: his outline alone, soft, whole at
     * his feet ([sole], his ground's row) and gone at his crest. [spare] is as long as [px]. White, its alpha the shadow: tinted by who draws it.
     */
    fun shade(px: IntArray, spare: IntArray, sole: Float) {
        val n = SHADE
        for (i in 0 until n * n) px[i] = px[i] ushr 24
        for (pass in 0 until 2) {
            blur(px, spare, 1, n)
            blur(spare, px, n, 1)
        }
        for (r in 0 until n) {
            // 0 at his feet, 1 at the top of his square
            val up = ((sole - r) / sole).coerceIn(0f, 1f)
            val left = when {
                up <= 0.14f -> 1f
                up <= 0.48f -> 1f - 0.40f * (up - 0.14f) / 0.34f
                up <= 0.90f -> 0.60f * (1f - (up - 0.48f) / 0.42f)
                else -> 0f
            }
            for (c in 0 until n) px[r * n + c] = ((px[r * n + c] * left + 0.5f).toInt() shl 24) or 0xFFFFFF
        }
    }

    /** One pass of three along [step], from [a] to [b]; past the edge there is nothing. */
    private fun blur(a: IntArray, b: IntArray, step: Int, across: Int) {
        val n = SHADE
        for (line in 0 until n) for (k in 0 until n) {
            val i = line * across + k * step
            val before = if (k > 0) a[i - step] else 0
            val after = if (k < n - 1) a[i + step] else 0
            b[i] = (before + a[i] + after) / 3
        }
    }
}
