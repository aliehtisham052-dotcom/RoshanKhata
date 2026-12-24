package com.innovation313.roshankhata.data

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * One wing of Hudhud over time (wp33, 23 Dec 2026; the owner: "irregular movement of both wings"). A wing is slow and heavy: it starts from standing, comes
 * up to a speed it never passes ([FASTEST]), and lands softly. Opening, the shoulder lifts first, the arm turns out, the feathers fan and the
 * tips come last; closing is the same way back: the arm comes down
 * first, the feathers fold by his side, and it takes a little longer. A new wish in the middle is taken up from the speed it
 * has. Pure; [HudhudActing] owns two of them, HudhudActingTest measures them frame by frame.
 *
 * [rest]: how high the folded wing points, in degrees above level (it hangs, so it is below).
 */
class HudhudWing(private val rest: Float) {

    /** How high it points, how far it is fanned out (0 folded, 1 a full fan), how far its shoulder is lifted (0 to 1), and its size. */
    val high = Slide(rest, 0.05f)
    val fan = Slide(0f, 0.002f)
    val lift = Slide(0f, 0.004f)
    val size = Slide(SMALL, 0.002f)

    /** Whether it is wanted open now. */
    var open = false
        private set
    private var goal = rest
    private var big = SMALL
    private var fanned = 0f

    /** Folded at his side, and still. */
    val folded: Boolean get() = !open && high.still && fan.still && lift.still
    /** The tips lag behind the arm: degrees they are bent back, by the way it turns. */
    val lag: Float get() = (-high.speed * LAG_S).coerceIn(-LAG_MAX, LAG_MAX)

    /** What is wanted now: [open] and so [high], or at his side. [slow]: more than 1, a gentler move. [least]: the move takes at least so long (two wings as one). [part]: less than 1, only so much of its reach. */
    fun want(open: Boolean, to: Float, large: Boolean = false, slow: Float = 1f, least: Float = 0f, part: Float = 1f) {
        // only a part of its reach: so far from his side, and so far fanned
        val aim = if (!open) rest else if (part < 1f) rest + (LEVEL - rest) * part else to.coerceIn(LOWEST, HIGHEST)
        val spread = if (open) part else 0f
        val was = this.open
        if (open == was && spread == fanned && abs(aim - goal) < 5f) return
        val more = spread != fanned
        fanned = spread
        this.open = open
        goal = aim
        if (open && !was) big = if (large) LARGE else SMALL
        val far = abs(aim - high.x)
        when {
            // up from his side
            open && !was -> {
                lift.go(1f, 0.26f * slow, 0f)
                // the feathers begin to spread while it still hangs, so it turns over by his side and not in the air
                high.go(aim, maxOf(OPEN_S, least) * slow, SHOULDER_S + 0.01f, FASTEST)
                fan.go(spread, 0.5f * slow, 0f)
                size.go(big, 0.46f * slow, SHOULDER_S)
            }
            // from one height to another
            open -> {
                high.go(aim, (OPEN_S * (far / 70f)).coerceIn(0.26f, OPEN_S) * slow, 0f, FASTEST)
                if (more) fan.go(spread, 0.42f * slow, 0f)
            }
            else -> {
                // the way it opened, back again: the arm comes down with its feathers spread, and only by his side do they fold
                high.go(aim, maxOf(CLOSE_S, least) * slow, 0f, FASTEST)
                fan.go(0f, 0.6f * slow, FOLD_AFTER * maxOf(CLOSE_S, least) * slow)
                lift.go(0f, 0.42f * slow, 0.26f)
                size.go(SMALL, 0.5f * slow, 0f)
            }
        }
    }

    /** [dt] seconds on. True while anything of it moves. */
    fun step(dt: Float): Boolean {
        val a = high.step(dt); val b = fan.step(dt); val c = lift.step(dt); val d = size.step(dt)
        return a || b || c || d
    }

    /** At once as wanted, for a phone with its animations off. */
    fun settle() { high.settle(); fan.settle(); lift.settle(); size.settle() }

    /**
     * One figure on its way: it gathers speed evenly, keeps to a speed, and slows down to nothing at the end. Taken up again in the middle it goes on from
     * the speed it has.
     */
    class Slide(start: Float, private val there: Float) {
        var x = start; private set
        var speed = 0f; private set
        private var to = start
        private var most = 1f
        private var gather = 1f
        private var next = start
        private var nextSeconds = 1f
        private var nextFastest = Float.MAX_VALUE
        private var wait = -1f

        val still: Boolean get() = wait < 0f && x == to && speed == 0f

        fun go(aim: Float, seconds: Float, after: Float, fastest: Float = Float.MAX_VALUE) {
            next = aim
            nextSeconds = seconds
            nextFastest = fastest
            wait = after
        }

        /** The wish takes hold. Its speed is measured from where it is now, not from where it was when it was wished: feathers that went on spreading meanwhile took eight seconds to fold. */
        private fun takeUp() {
            val ramp = nextSeconds * RAMP
            val off = next - x
            // called back while it goes the other way, it has the way it still runs on to come back as well
            val runOn = if (off * speed <= 0f) abs(speed) * ramp / 2f else 0f
            val far = (abs(off) + runOn).coerceAtLeast(there)
            to = next
            most = min(far / (nextSeconds - ramp), nextFastest)
            // it never brakes harder than a wing at full speed gathers: a wish close by, taken up at speed, is passed a little and come back to
            gather = min(maxOf(most, abs(speed)) / ramp, if (nextFastest < Float.MAX_VALUE) nextFastest / 0.115f else Float.MAX_VALUE)
        }

        fun step(dt: Float): Boolean {
            if (still) return false
            var left = dt
            while (left > 1e-6f) {
                val h = min(left, FINE)
                left -= h
                if (wait >= 0f) { wait -= h; if (wait < 0f) takeUp() }
                val off = to - x
                // as fast as it may, and as slow as it must to stop there; the last of it is let go gently
                val wish = sign(off) * min(most, min(sqrt(2f * gather * abs(off)), SOFT * abs(off)))
                speed += (wish - speed).coerceIn(-gather * h, gather * h)
                x += speed * h
                if (abs(to - x) < there && abs(speed) < there * 30f) { x = to; speed = 0f; if (wait < 0f) return true }
            }
            return true
        }

        fun settle() { if (wait >= 0f) to = next; wait = -1f; x = to; speed = 0f }
    }

    companion object {
        /** Degrees a second: under eight to a frame, and the feathers' own spread comes on top at thirty frames. */
        const val FASTEST = 206f
        const val OPEN_S = 0.52f
        const val CLOSE_S = 0.74f
        const val SHOULDER_S = 0.08f
        /** Closing, so much of the arm's way down is over before the feathers fold. */
        const val FOLD_AFTER = 0.38f
        const val LOWEST = -10f
        const val HIGHEST = 58f
        /** Where a part of its reach is measured to. */
        const val LEVEL = 15f
        /** Its size for a word and for joy, of the drawing of his raised wings. */
        const val SMALL = 0.7f
        const val LARGE = 0.86f
        const val LAG_MAX = 9f
        private const val LAG_S = 0.022f
        private const val RAMP = 0.22f
        private const val SOFT = 16f
        private const val FINE = 0.004f
    }
}
