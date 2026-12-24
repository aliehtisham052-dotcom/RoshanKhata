package com.innovation313.roshankhata.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * How Hudhud acts (wp33, 23 Dec 2026; the owner: he must react when he is asked, and his act must belong to what was asked). What he is doing sets
 * where each part of him wants to be; every part goes there on a spring of its own, from wherever it is and at whatever speed it has, so any
 * change is taken up at once and nothing jumps. At rest he stands exactly as he was drawn. An answer's [Act] ([HudhudActChoice]) adds a few
 * beats; it never holds the answer back, never repeats by itself, and is quieter when the same one comes again. Pure, and the same
 * each time for the same calls; [HudhudRig] draws from [pose].
 *
 * While he speaks his body is quiet (14 Nov 2026, the owner: "bolte waqt hilta rehta hai"): the beak goes with the voice, and one wing opens slowly,
 * waits and comes down, the same one all through an answer, once to a phrase and with a rest between; both only for a sum, a welcome and joy.
 */
class HudhudActing(private var seed: Int = 7) {

    /** What he does with an answer. */
    enum class Act {
        /** Only the words. */ PLAIN,
        /** Somebody's ledger: he bends to the page under him, reads along a line, and looks up with it. */ LEDGER,
        /** More than before: his look and his wing go up. */ UP,
        /** Less than before: they go down, plainly. */ DOWN,
        /** A day that comes, a cheque: he looks up to remember the day, then is serious. */ DUE,
        /** Goods running out or past their date: he looks over to the shelf and points once. */ STOCK,
        /** The drawer: he counts, two small nods, and looks up with the sum. */ CASH,
        /** Something to be written: he takes it down, then looks at the owner to have it confirmed. */ NOTE,
        /** How something is done: he points down to where the button is. */ SHOW,
        /** He asks back: head to one side, waiting. */ ASK,
        /** He does not know, or did not understand: an honest small shrug. */ SORRY,
        /** Very good news: both wings. */ JOY,
        WARN, SOFT, SALAAM, JOKE, BYE,
        /** The owner's finger on him: one small hop. */ TAP,
        /** What he can be asked to show: he flies up from his place, dances, hops. */ FLY, DANCE, HOP
    }

    /** What he is thinking about: each has its own look, in two ways at least, and never the same way twice running. */
    enum class Thought { ANY, READ, ADD, DAY, SHELF, PONDER, PUZZLED }

    enum class Doing { REST, LISTEN, THINK, SPEAK }

    /** Where every part of him is. All 0 but [crest], which is 1: he stands as he was drawn. */
    class Pose(val v: FloatArray = FloatArray(PARTS)) {
        val crest get() = v[CREST]; val crestLate get() = v[CREST_LATE]
        val tilt get() = v[TILT]; val duck get() = v[DUCK]; val turn get() = v[TURN]
        val lookX get() = v[LOOK_X]; val lookY get() = v[LOOK_Y]
        val lid get() = v[LID]; val smile get() = v[SMILE]; val brow get() = v[BROW]; val sad get() = v[SAD]
        val beak get() = v[BEAK]
        val lean get() = v[LEAN]; val bow get() = v[BOW]; val shrug get() = v[SHRUG]; val breath get() = v[BREATH]
        val far get() = v[FAR]; val raise get() = v[RAISE]; val lag get() = v[LAG]
        val tail get() = v[TAIL]; val rise get() = v[RISE]; val squash get() = v[SQUASH]; val lift get() = v[LIFT]; val liftRight get() = v[LIFT_RIGHT]; val sizeRight get() = v[SIZE_RIGHT]
        /** His left wing opens as the raised one of the glad drawing, not as the speaking drawing has it: only high up, for joy. */
        val glad get() = v[GLAD] > 0.5f
        /** His left wing is [far], [raise], [lag], [lift]; his right one the same with Right. Fanned out 0 to 1, degrees above level, the tips' bend, the shoulder. */
        val right get() = v[RIGHT]; val raiseRight get() = v[RAISE_RIGHT]; val lagRight get() = v[LAG_RIGHT]; val follow get() = v[FOLLOW]
        val aside get() = v[ASIDE]; val weight get() = v[WEIGHT]
    }

    val pose = Pose()

    private val at = FloatArray(PARTS)
    private val speed = FloatArray(PARTS)
    private val want = FloatArray(PARTS)
    private val leftWing = HudhudWing(LEFT_REST)
    private val rightWing = HudhudWing(RIGHT_REST)
    /** How long both have been at his sides. */
    private var wingsRest = 9_000f
    private var lead = 0f
    private var doing = Doing.REST
    private var act = Act.PLAIN
    private var beats: Array<Beat>? = null
    private var beatT = 0f
    /** How much of the act is played: all of it, less when the same comes again. */
    private var much = 1f
    private var t = 0f
    private var since = 0f
    private var quietSince = 0f
    private var level = 0f
    private var voice = 0f
    private var hush = 0f
    private var phrase = false
    private var openT = -1f
    private var opened = 0
    private var wingHigh = 20f
    private var wingHold = 1f
    private var actHigh = 0f
    /** The wing of this answer is his right one; the next answer takes the other. */
    private var right = false
    private var mirror = false
    private var thought = Thought.ANY
    private var way = 0
    private val lastWay = IntArray(Thought.entries.size) { -1 }
    private var thinkT = 0f
    /** This time's own pace: no two of the same are quite as long. */
    private var pace = 1f
    private var thinkPace = 1f
    /** The wing that opens a little while he thinks: his left, his right, in turn. */
    private var thinkRight = false
    private var tiltTo = 1f
    private var stand = 0f
    private var standAt = 7_000f
    private var twice = false
    private var blinkAt = 1_500f
    private var blinkT = -1f
    private var slowBlink = false
    private var glanceAt = 3_400f
    private var glanceT = -1f
    private var glanceTo = 0f

    init { aim(); want.copyInto(at); wings(0f); compose() }

    /** What he is doing changed. An act goes on while he says its answer; the microphone or a new question ends it at once. */
    fun doing(now: Doing) {
        if (now == doing) return
        if (now == Doing.LISTEN || now == Doing.THINK) beats = null
        if (now == Doing.LISTEN) { blink(); tiltTo = -tiltTo }
        if (now == Doing.THINK) think(Thought.ANY)
        doing = now
        since = 0f; quietSince = 0f
        level = 0f; voice = 0f; hush = 0f
        phrase = now == Doing.SPEAK; openT = -1f; opened = 0
        glanceT = -1f; glanceAt = t + 3_000f
    }

    /**
     * What he is thinking about, as soon as it is known; until then he only looks up. The way of it is not the last one, and its pace is its own.
     * An answer that is ready never waits for it.
     */
    fun think(about: Thought) {
        if (doing == Doing.THINK && about == thought && thinkT < 200f) return
        thought = about
        val ways = THOUGHTS.getValue(about).size
        val i = about.ordinal
        way = if (lastWay[i] < 0) (chance() * ways).toInt().coerceAtMost(ways - 1) else (lastWay[i] + 1 + (chance() * (ways - 1)).toInt().coerceAtMost(ways - 2)) % ways
        lastWay[i] = way
        thinkT = 0f
        thinkPace = 0.86f + 0.3f * chance()
        thinkRight = !thinkRight
    }

    /** The answer is on show: what he does with it. */
    fun play(what: Act) {
        much = if (what == act) (much * AGAIN).coerceAtLeast(LEAST) else 1f
        act = what
        quietSince = 0f
        beatT = 0f
        pace = 0.92f + 0.16f * chance()
        // each time a little higher or lower than the last
        val was = actHigh
        do actHigh = -11f + 22f * chance() while (abs(actHigh - was) < 8f)
        mirror = !mirror
        right = if (what in LEFT_ONLY) false else !right
        wingsRest = maxOf(wingsRest, WINGS_REST_MS)
        openT = -1f
        glanceT = -1f; glanceAt = t + 4_000f
        // his eyes stay open through the moment itself
        if (blinkAt < t + 900f) blinkAt = t + 900f
        beats = BEATS[what]
    }

    /** How loud the owner is, 0 to 1. */
    fun hear(loud: Float) { level += (loud.coerceIn(0f, 1f) - level) * 0.3f }

    /** How loud his own voice is now, 0 to 1 (from the sound itself, or [HudhudLips] when the phone gives none). */
    fun say(loud: Float) { voice = loud.coerceIn(0f, 1f) }

    /**
     * [ms] have passed. The answer: 0 draw the next frame; more: nothing moves for so many milliseconds; [STILL]: nothing moves until
     * something happens.
     */
    fun step(ms: Float): Float {
        val dt = ms.coerceIn(0f, MAX_STEP_MS)
        t += dt; since += dt; quietSince += dt
        val asleep = doing == Doing.REST && quietSince >= STILL_AFTER_MS
        if (doing == Doing.THINK) thinkT += dt / thinkPace
        beats?.let { beatT += dt / pace; if (beatT >= it.last().at) beats = null }
        phrases(dt)
        aim()
        var moving = false
        for (i in 0 until PARTS) if (i !in OF_WINGS && spring(i, dt / 1000f)) moving = true
        if (wings(dt / 1000f)) moving = true
        if (blinkT < 0f && t >= blinkAt && !asleep) blink()
        if (blinkT >= 0f) { blinkT += dt; moving = true; if (blinkT > BLINK_MS * (if (slowBlink) 2f else 1f)) { blinkT = -1f; blinkAt = t + if (!twice && chance() < 0.18f) { twice = true; 140f } else { twice = false; 1_900f + 4_600f * chance() } } }
        if (t >= standAt && !asleep) { stand = if (stand > 0f) -2.5f * chance() - 1f else 2.5f * chance() + 1f; standAt = t + 7_000f + 7_000f * chance() }
        if (doing == Doing.REST && beats == null && !asleep) {
            if (glanceT < 0f && t >= glanceAt) { glanceT = 0f; glanceTo = (if (glanceTo > 0f == (chance() < 0.72f)) -1f else 1f) * (0.65f + 0.35f * chance()) }
            if (glanceT >= 0f) { glanceT += dt; if (glanceT > GLANCE_MS) { glanceT = -1f; glanceAt = t + 5_000f + 5_000f * chance() } }
        }
        compose()
        if (doing != Doing.REST || moving || beats != null || glanceT >= 0f) return 0f
        if (asleep) return if (breathing()) 0f else STILL
        if (breathing()) return 0f
        val breath = HudhudMotion.REST_EVERY_MS - quietSince % HudhudMotion.REST_EVERY_MS
        return minOf(breath, blinkAt - t, glanceAt - t, standAt - t).coerceAtLeast(1f)
    }

    /** At once as he ends up, for a phone with its animations off: nothing moves, but he still looks what he means. */
    fun settle() {
        beats = null; blinkT = -1f; glanceT = -1f; openT = -1f; phrase = false
        aim()
        want.copyInto(at); speed.fill(0f)
        repeat(2) { wings(0f); leftWing.settle(); rightWing.settle(); lead = 0f }
        wings(0f)
        compose()
    }

    // ------------------------------------------------------------------------------------------- inside

    private fun every(): Long = if (doing == Doing.SPEAK) HudhudMotion.SPEAK_EVERY_MS else HudhudMotion.REST_EVERY_MS
    private fun breathing(): Boolean = quietSince % HudhudMotion.REST_EVERY_MS < HudhudMotion.BREATH_MS && quietSince < STILL_AFTER_MS + HudhudMotion.BREATH_MS

    /** A new phrase begins with the first sound after a silence; his wing opens with it if it has rested long enough. */
    private fun phrases(dt: Float) {
        if (doing != Doing.SPEAK) return
        if (voice < 0.08f) hush += dt else { if (hush > PHRASE_GAP_MS) phrase = true; hush = 0f }
        if (openT >= 0f) { openT += dt / wingHold; if (openT > HOLD_MS) openT = -1f }
        if (openT < 0f && phrase && beats == null && wingsRest >= WINGS_REST_MS && act !in QUIET_WING) {
            openT = 0f; opened++; phrase = false
            // the same wing all through one answer, each time a little higher or lower, a little longer or shorter
            val was = wingHigh
            do wingHigh = 5f + 21f * chance() while (abs(wingHigh - was) < 7f)
            wingHold = 0.9f + 0.3f * chance()
        }
    }

    /** The two wings, towards what is wanted. True while they move. */
    private fun wings(dt: Float): Boolean {
        val soft = if (act == Act.SOFT) 1.35f else 1f
        val l = want[FAR] > 0.3f
        val r = want[RIGHT] > 0.3f
        val both = l && r
        if (l && !leftWing.open && leftWing.folded) at[GLAD] = if (act == Act.JOY || act == Act.FLY) 1f else 0f
        // as a pair they take the same time, though the left one has further to come; his right one leads
        if (both && !rightWing.open && !leftWing.open) lead = 0.06f + 0.04f * chance()
        val as1 = if (both) (want[RAISE] - LEFT_REST) / HudhudWing.FASTEST + 0.15f else 0f
        val large = act == Act.JOY || act == Act.FLY
        // lost in thought a wing opens only a little, and slowly
        val part = if (doing == Doing.THINK) A_LITTLE else 1f
        val slow = if (doing == Doing.THINK) 1.5f else soft
        rightWing.want(r, want[RAISE_RIGHT], large, slow, as1, part)
        if (both && !leftWing.open && lead > 0f) lead -= dt else leftWing.want(l, want[RAISE], large, slow, as1, part)
        val a = leftWing.step(dt); val b = rightWing.step(dt)
        wingsRest = if (leftWing.folded && rightWing.folded) wingsRest + dt * 1000f else 0f
        at[FAR] = leftWing.fan.x; at[RAISE] = leftWing.high.x; at[LIFT] = leftWing.lift.x
        at[RIGHT] = rightWing.fan.x; at[RAISE_RIGHT] = rightWing.high.x; at[LIFT_RIGHT] = rightWing.lift.x; at[SIZE_RIGHT] = rightWing.size.x
        return a || b || lead > 0f && both
    }

    private fun aim() {
        want.fill(0f)
        want[CREST] = 1f
        when (doing) {
            Doing.REST -> mooded()
            Doing.LISTEN -> {
                want[CREST] = 0.97f + 0.09f * level
                want[TURN] = 1f
                want[LEAN] = 1.5f + 4f * level
                want[TILT] = (if (tiltTo > 0f) 4f else -1f) + 5f * level
                want[BROW] = 0.7f + 0.3f * level
                want[TAIL] = 0.5f
            }
            Doing.THINK -> {
                val w = THOUGHTS.getValue(thought)[way]
                // it goes round again after its last beat, for a book that takes long
                put(w, thinkT % w.last().at, 1f, thinkRight, false)
            }
            Doing.SPEAK -> {
                want[CREST] = 0.84f
                want[TURN] = 0.6f
                mooded()
                if (openT >= 0f) { want[if (right) RIGHT else FAR] = 1f; want[if (right) RAISE_RIGHT else RAISE] = wingHigh; want[TILT] += if (right) -1.2f else 1.2f }
            }
        }
        beats?.let { put(it, beatT, much, right, if (act in LEFT_ONLY) mirror && act != Act.STOCK && act != Act.SHOW else right) }
        // he stands now more on one leg, now on the other, and leans a little away from the wing that opens
        want[WEIGHT] = stand - 3.5f * want[FAR].coerceAtMost(1f) + 3.5f * want[RIGHT].coerceAtMost(1f)
        // the folded wings come after: they lift with a breath, swing on after a bow or a nod, and give a little when the other one opens
        want[FOLLOW] = 1.6f * HudhudMotion.breath(quietSince.toLong(), every()) + 0.5f * at[LEAN] + 0.4f * at[BOW] + 0.16f * at[TILT] + 3.4f * at[FAR] + 3.4f * at[RIGHT] + 0.6f * at[ASIDE]
    }

    /** The places of the beat at [ms] of [all], [part] of the way; [swap]: with the other wing; [turned]: he looks the other way. */
    private fun put(all: Array<Beat>, ms: Float, part: Float, swap: Boolean, turned: Boolean = swap) {
        var now = all[0]
        for (x in all) if (ms >= x.at) now = x
        for (k in now.parts.indices) {
            var i = now.parts[k]
            var place = now.places[k]
            if (turned && i == LOOK_X) place = -place
            if (swap) when (i) {
                FAR -> i = RIGHT
                RAISE -> i = RAISE_RIGHT
                RIGHT -> i = FAR
                RAISE_RIGHT -> i = RAISE
            }
            // a wing is open or it is not; a quieter time only holds it less high
            want[i] = if (i == FAR || i == RIGHT) place else if (i == RAISE || i == RAISE_RIGHT) 14f + (place - 14f) * (0.4f + 0.6f * part) + actHigh else want[i] + (place - want[i]) * part
        }
    }

    /** How he goes on standing while such an answer is on show. */
    private fun mooded() {
        when (act) {
            Act.JOY, Act.UP, Act.JOKE, Act.BYE, Act.SALAAM, Act.TAP, Act.FLY, Act.DANCE, Act.HOP -> if (doing == Doing.SPEAK || quietSince < GLAD_MS) { want[SMILE] = 0.6f; want[CREST] = 1f; want[BROW] = 0.45f }
            Act.DUE, Act.STOCK, Act.WARN -> if (doing == Doing.SPEAK || quietSince < GRAVE_MS) { want[CREST] = 1f; want[BROW] = -0.4f; want[SAD] = -0.7f; want[TURN] = 0.8f; want[TILT] = 3f }
            Act.SORRY -> { want[CREST] = 0f; want[SAD] = 0.7f; want[TILT] = 5f }
            Act.SOFT -> { want[CREST] = 0f; want[SAD] = 1f; want[TILT] = 8f; want[DUCK] = 2f; want[LID] = 0.32f; want[TURN] = 0.7f; if (doing == Doing.SPEAK && since > 1_300f && since < 3_900f) { want[if (right) RIGHT else FAR] = 1f; want[if (right) RAISE_RIGHT else RAISE] = 6f } }
            Act.ASK, Act.NOTE -> { want[TILT] = 9f; want[TURN] = 0.9f; want[BROW] = 0.8f }
            else -> Unit
        }
    }

    /** A damped spring worked out exactly, so a slow phone's long step is as safe as a short one. True while it still moves. */
    private fun spring(i: Int, dt: Float): Boolean {
        val soft = act == Act.SOFT && doing != Doing.LISTEN && doing != Doing.THINK && i != LID && i != LOOK_X && i != LOOK_Y
        val slow = if (soft) 0.5f else 1f
        val w = 2f * PI.toFloat() * QUICK[i] * slow
        val z = if (soft) 1f else DAMP[i]
        val x0 = at[i] - want[i]
        val v0 = speed[i]
        if (abs(x0) < THERE[i] && abs(v0) < THERE[i] * 4f) { at[i] = want[i]; speed[i] = 0f; return false }
        val x: Float
        val v: Float
        if (z >= 1f) {
            val e = exp(-w * dt)
            val c = v0 + w * x0
            x = (x0 + c * dt) * e
            v = (c - w * (x0 + c * dt)) * e
        } else {
            val e = exp(-z * w * dt)
            val wd = w * sqrt(1f - z * z)
            val c = (v0 + z * w * x0) / wd
            val co = cos(wd * dt)
            val si = sin(wd * dt)
            x = e * (x0 * co + c * si)
            v = e * ((c * wd - z * w * x0) * co - (x0 * wd + z * w * c) * si)
        }
        at[i] = want[i] + x
        speed[i] = v
        return true
    }

    private fun compose() {
        val o = pose.v
        at.copyInto(o)
        o[CREST_LATE] = at[CREST] - speed[CREST] * 0.05f
        o[LAG] = leftWing.lag
        o[LAG_RIGHT] = rightWing.lag
        // his voice, or his call before the microphone opens
        if (voice > 0f) o[BEAK] = maxOf(o[BEAK], voice.toDouble().pow(0.75).toFloat() * if (act == Act.SOFT) SPEAKS_SOFT else SPEAKS)
        if (blinkT >= 0f) {
            val b = blinkT / (if (slowBlink) 2f else 1f)
            val shut = when { b < 70f -> b / 70f; b < 110f -> 1f; else -> 1f - (b - 110f) / (BLINK_MS - 110f) }
            o[LID] = maxOf(o[LID], HudhudRig.smooth(0f, 1f, shut))
        }
        // eyes that look down bring their lids with them
        o[LID] = maxOf(o[LID], 0.3f * o[LOOK_Y])
        if (glanceT >= 0f) {
            val g = HudhudRig.smooth(0f, 90f, glanceT) * (1f - HudhudRig.smooth(GLANCE_MS - 110f, GLANCE_MS, glanceT))
            val h = HudhudRig.smooth(60f, 420f, glanceT) * (1f - HudhudRig.smooth(GLANCE_MS - 380f, GLANCE_MS, glanceT))
            o[LOOK_X] += glanceTo * g
            o[TURN] -= 0.7f * glanceTo * h
        }
        o[BREATH] = if (quietSince < STILL_AFTER_MS + HudhudMotion.BREATH_MS) HudhudMotion.breath(quietSince.toLong(), every()) else 0f
        o[LID] = o[LID].coerceIn(0f, 1f); o[SMILE] = o[SMILE].coerceIn(0f, 1f); o[BEAK] = o[BEAK].coerceIn(0f, 1f)
        o[CREST] = o[CREST].coerceIn(0f, 1.07f)
        o[RISE] = o[RISE].coerceIn(0f, MAX_RISE)
    }

    private fun blink() { blinkT = 0f; slowBlink = act == Act.SOFT }
    private fun chance(): Float { seed = seed * 1_103_515_245 + 12_345; return ((seed ushr 16) and 0x7fff) / 32_768f }

    /** From [at] milliseconds into an act these [parts] want these [places]. */
    private class Beat(val at: Float, vararg to: Pair<Int, Float>) {
        val parts = IntArray(to.size) { to[it].first }
        val places = FloatArray(to.size) { to[it].second }
    }

    companion object {
        const val STILL = -1f
        const val STILL_AFTER_MS = HudhudMotion.STILL_AFTER_MS.toFloat()
        const val MAX_STEP_MS = 100f
        const val BLINK_MS = 230f
        const val GLANCE_MS = 1_250f
        /** So long a phrase's wing is wanted up. */
        const val HOLD_MS = 1_400f
        const val PHRASE_GAP_MS = 150f
        const val GLAD_MS = 2_600f
        const val GRAVE_MS = 4_000f
        const val SPEAKS = 0.9f
        const val SPEAKS_SOFT = 0.5f
        /** The same act again: this much of the last, and never less than so much. */
        const val AGAIN = 0.55f
        const val LEAST = 0.3f
        /** A hop's height on the 512 drawing. */
        const val MAX_RISE = 60f
        /** Pointed to one place on the screen, always with his left wing. */
        private val LEFT_ONLY = setOf(Act.STOCK, Act.SHOW, Act.CASH, Act.SALAAM, Act.JOY, Act.FLY, Act.DANCE)
        private val OF_WINGS = setOf(FAR, RAISE, LAG, LIFT, GLAD, RIGHT, RAISE_RIGHT, LAG_RIGHT, LIFT_RIGHT, SIZE_RIGHT)
        /** How his folded wings point, in degrees above level. */
        internal const val LEFT_REST = -92.5f
        internal const val RIGHT_REST = -61f
        /** Both wings at his sides at least so long between two gestures. */
        const val WINGS_REST_MS = 1_200f
        /** How much of its reach a wing opens while he thinks. */
        const val A_LITTLE = 0.36f
        private val QUIET_WING = setOf(Act.SOFT, Act.ASK, Act.NOTE, Act.SORRY)

        internal const val CREST = 0; internal const val TILT = 1; internal const val DUCK = 2; internal const val TURN = 3; internal const val LOOK_X = 4; internal const val LOOK_Y = 5
        internal const val LID = 6; internal const val SMILE = 7; internal const val BROW = 8; internal const val SAD = 9; internal const val BEAK = 10; internal const val LEAN = 11
        internal const val BOW = 12; internal const val SHRUG = 13; internal const val FAR = 14; internal const val RAISE = 15; internal const val GLAD = 16; internal const val SIZE_RIGHT = 17
        internal const val TAIL = 18; internal const val RISE = 19; internal const val SQUASH = 20; internal const val BREATH = 21; internal const val LAG = 22; internal const val CREST_LATE = 23
        internal const val LIFT = 24
        internal const val RIGHT = 25; internal const val RAISE_RIGHT = 26; internal const val LAG_RIGHT = 27; internal const val FOLLOW = 28; internal const val WEIGHT = 29; internal const val ASIDE = 30; internal const val LIFT_RIGHT = 31
        const val PARTS = 32

        /** How quick each part is (swings a second), how firmly it stops (1: no swing past), and when it is there. */
        private val QUICK = floatArrayOf(2.4f, 2.2f, 2.2f, 2.1f, 7f, 7f, 5f, 4f, 4.5f, 3f, 6f, 1.8f, 1.6f, 2.8f, 2.1f, 2f, 2.3f, 2.1f, 2.1f, 3.4f, 4.5f, 5f, 5f, 5f, 5f, 1.95f, 1.9f, 5f, 1.7f, 1.1f, 2.4f, 5f)
        private val DAMP = floatArrayOf(0.55f, 0.8f, 0.9f, 0.9f, 1f, 1f, 1f, 1f, 0.9f, 1f, 1f, 0.9f, 0.95f, 0.8f, 0.74f, 0.72f, 0.68f, 0.85f, 0.45f, 0.95f, 0.7f, 1f, 1f, 1f, 1f, 0.74f, 0.72f, 1f, 0.34f, 0.9f, 0.85f, 1f)
        private val THERE = FloatArray(PARTS) { if (it == TILT || it == LEAN || it == BOW || it == RAISE || it == RISE || it == DUCK || it == RAISE_RIGHT || it == FOLLOW || it == WEIGHT || it == ASIDE) 0.04f else 0.003f }

        private infix fun Int.at(place: Float) = this to place
        private fun b(from: Int, vararg to: Pair<Int, Float>) = Beat(from.toFloat(), *to)
        private fun reads(from: Int, x: Float) = b(from, BOW at 5f, TILT at 17f, DUCK at 7f, LOOK_Y at 1f, LOOK_X at x, TURN at 0.1f, BROW at 0.2f, CREST at 0.8f)

        /** Each begins with the small move the other way or the look that explains it, then the move, then he is himself again: two seconds at most. */
        private val BEATS: Map<Act, Array<Beat>> = mapOf(
            Act.LEDGER to arrayOf(
                reads(0, -0.9f), reads(330, -0.2f), reads(560, 0.5f), reads(780, 1f),
                b(1_000, TILT at -2f, LOOK_Y at 0f, LOOK_X at 0f, TURN at 1f, BROW at 0.9f, CREST at 1f, FAR at 1f, RAISE at 31f, SMILE at 0.2f),
                b(1_950)
            ),
            Act.UP to arrayOf(
                b(0, TILT at 5f, FAR at 1f, RAISE at 14f, LOOK_Y at 0.4f, LOOK_X at 0.6f),
                b(420, TILT at -8f, FAR at 1f, RAISE at 46f, LOOK_Y at -0.9f, LOOK_X at 0.9f, SMILE at 0.6f, BROW at 1f, CREST at 1.05f, TAIL at 1f, TURN at -0.3f),
                b(1_150, TILT at -2f, FAR at 1f, RAISE at 46f, SMILE at 0.75f, BROW at 0.7f, CREST at 1.03f, TURN at 0.9f),
                b(1_800)
            ),
            Act.DOWN to arrayOf(
                b(0, TILT at -3f, FAR at 1f, RAISE at 32f, LOOK_X at 0.9f, LOOK_Y at -0.3f),
                b(620, TILT at 8f, FAR at 1f, RAISE at -4f, LOOK_Y at 0.9f, LOOK_X at 0.9f, SAD at 0.4f, CREST at 0.6f, TURN at -0.2f),
                b(1_200, TILT at 3f, FAR at 1f, RAISE at -4f, SAD at 0.4f, CREST at 0.7f, TURN at 0.9f),
                b(1_850)
            ),
            Act.DUE to arrayOf(
                b(0, TILT at -10f, LOOK_Y at -1f, LOOK_X at 0.6f, BROW at 0.8f, CREST at 0.6f, TURN at -0.4f),
                b(700, TILT at 7f, LOOK_Y at 0f, LOOK_X at 0f, BROW at -0.6f, SAD at -1f, CREST at 1.05f, TURN at 1f, LEAN at 3f, FAR at 1f, RAISE at 45f),
                b(1_750)
            ),
            Act.STOCK to arrayOf(
                b(0, TURN at -1f, LOOK_X at 1f, TILT at -2f, CREST at 0.75f, BROW at 0.3f),
                b(280, TURN at -1f, LOOK_X at 1f, TILT at 2f, CREST at 1f, FAR at 1f, RAISE at 37f, BROW at -0.2f, LEAN at 2.5f),
                b(1_000, TURN at 1f, LOOK_X at 0f, TILT at 5f, CREST at 1.03f, FAR at 1f, RAISE at 33f, BROW at -0.5f, SAD at -0.8f),
                b(1_700)
            ),
            Act.CASH to arrayOf(
                b(0, TILT at 9f, DUCK at 3f, LOOK_Y at 1f, LOOK_X at -0.9f, TURN at 0.2f, CREST at 0.8f),
                b(260, TILT at 15f, DUCK at 6f, LOOK_Y at 1f, LOOK_X at -0.9f, TURN at 0.2f, CREST at 0.8f),
                b(480, TILT at 8f, DUCK at 3f, LOOK_Y at 1f, LOOK_X at 0.9f, TURN at 0.2f, CREST at 0.8f),
                b(720, TILT at 15f, DUCK at 6f, LOOK_Y at 1f, LOOK_X at 0.9f, TURN at 0.2f, CREST at 0.8f),
                b(960, TILT at -2f, TURN at 1f, BROW at 0.8f, CREST at 1.02f, FAR at 1f, RAISE at 20f, RIGHT at 1f, RAISE_RIGHT at 20f, SMILE at 0.3f),
                b(1_800)
            ),
            Act.NOTE to arrayOf(
                b(0, TILT at 13f, DUCK at 4f, LOOK_Y at 1f, LOOK_X at -0.6f, TURN at 0.2f, CREST at 0.7f),
                b(280, TILT at 11f, DUCK at 4f, LOOK_Y at 1f, LOOK_X at 0f, TURN at 0.2f, CREST at 0.7f),
                b(480, TILT at 13f, DUCK at 5f, LOOK_Y at 1f, LOOK_X at 0.6f, TURN at 0.2f, CREST at 0.7f),
                b(760, TILT at 9f, TURN at 1f, BROW at 1f, CREST at 1.04f, LEAN at 2f, FAR at 1f, RAISE at 11f),
                b(1_700)
            ),
            Act.SHOW to arrayOf(
                b(0, TILT at -3f, TURN at 0.8f, FAR at 1f, RAISE at 33f, BROW at 0.5f),
                b(240, TILT at 11f, TURN at -0.6f, LOOK_X at 1f, LOOK_Y at 1f, FAR at 1f, RAISE at -11f, LEAN at 3f),
                b(1_050, TILT at 2f, TURN at 1f, FAR at 1f, RAISE at -9f, SMILE at 0.4f, BROW at 0.7f),
                b(1_700)
            ),
            Act.ASK to arrayOf(
                b(0, TILT at -4f, BROW at 0.4f),
                b(170, TILT at 13f, TURN at 1f, BROW at 1f, CREST at 1.05f, LEAN at 2.5f, FAR at 1f, RAISE at 11f),
                b(1_500)
            ),
            Act.SORRY to arrayOf(
                b(0, SHRUG at -0.3f, CREST at 0.6f),
                b(140, SHRUG at 1.2f, FAR at 1f, RAISE at 8f, TILT at 13f, DUCK at 4f, CREST at 0f, SAD at 1f, BROW at 0.6f, TURN at 0.9f),
                b(1_350)
            ),
            Act.JOY to arrayOf(
                b(0, CREST at 0.6f, SQUASH at 0.075f, TILT at 6f, DUCK at 3f, RIGHT at 1f, RAISE_RIGHT at 46f, FAR at 1f, RAISE at 46f),
                b(190, CREST at 1.06f, RISE at 38f, RIGHT at 1f, RAISE_RIGHT at 46f, FAR at 1f, RAISE at 46f, SMILE at 0.8f, BROW at 1f, TILT at -6f, TAIL at 1.2f, BEAK at 1f, TURN at 0.5f),
                b(420, CREST at 1.06f, RIGHT at 1f, RAISE_RIGHT at 46f, FAR at 1f, RAISE at 46f, SMILE at 0.8f, BROW at 1f, TILT at -5f, SQUASH at 0.03f, BEAK at 1f, TURN at 0.6f),
                b(880, CREST at 1.05f, RIGHT at 1f, RAISE_RIGHT at 54f, FAR at 1f, RAISE at 54f, SMILE at 0.8f, BROW at 0.8f, TILT at -4f, BEAK at 0.9f, TURN at 0.8f),
                b(1_300, CREST at 1.05f, RIGHT at 1f, RAISE_RIGHT at 46f, FAR at 1f, RAISE at 46f, SMILE at 0.8f, BROW at 0.8f, TILT at -4f, BEAK at 0.8f, TURN at 0.8f),
                b(1_750)
            ),
            Act.WARN to arrayOf(
                b(0, CREST at 0.55f, TILT at -4f, BROW at 0.7f),
                b(150, CREST at 1.06f, TILT at 7f, LEAN at 3.5f, BROW at -0.6f, SAD at -1f, TURN at 1f, FAR at 1f, RAISE at 47f),
                b(1_450)
            ),
            // no wing: his right one cannot be bent to his chest from the drawings, and the left is not for a salaam
            Act.SALAAM to arrayOf(
                b(0, TILT at -3f, TURN at 1f, SMILE at 0.4f, BROW at 0.7f),
                b(200, BOW at 11f, TILT at 17f, DUCK at 5f, LID at 0.85f, CREST at 0.45f, TURN at 0.8f, SMILE at 0.5f),
                b(1_050, TURN at 1f, SMILE at 0.8f, CREST at 1.05f, BROW at 0.8f, TILT at -2f, RIGHT at 1f, RAISE_RIGHT at 24f, FAR at 1f, RAISE at 24f),
                b(1_950)
            ),
            Act.SOFT to arrayOf(
                b(0, CREST at 0f, SAD at 1f, TILT at 14f, DUCK at 5f, BOW at 4f, LID at 0.6f, TURN at 0.7f),
                b(1_300)
            ),
            Act.JOKE to arrayOf(
                b(0, TILT at 5f, SMILE at 0.4f),
                b(150, TILT at -8f, SMILE at 0.95f, SHRUG at 0.7f, BEAK at 0.5f, BROW at 0.8f, CREST at 1.05f),
                b(380, TILT at -5f, SMILE at 0.95f, BEAK at 0.35f, BROW at 0.7f, CREST at 0.95f),
                b(580, TILT at -7f, SMILE at 0.95f, SHRUG at 0.5f, BEAK at 0.45f, BROW at 0.7f, CREST at 1.04f),
                b(1_000)
            ),
            Act.BYE to arrayOf(
                b(0, FAR at 1f, RAISE at 55f, SMILE at 0.7f, TURN at 1f),
                b(480, FAR at 1f, RAISE at 29f, SMILE at 0.7f, TURN at 1f),
                b(800, FAR at 1f, RAISE at 55f, SMILE at 0.7f, TURN at 1f, TILT at 5f),
                b(1_120, FAR at 1f, RAISE at 33f, SMILE at 0.7f, TURN at 1f, TILT at 3f),
                b(1_600)
            ),
            Act.TAP to arrayOf(
                b(0, SQUASH at 0.05f, BROW at 0.8f, SMILE at 0.6f, TURN at 1f),
                b(90, RISE at 26f, SMILE at 0.8f, BROW at 1f, CREST at 1.05f, TURN at 1f, TAIL at 0.8f),
                b(230, SMILE at 0.8f, BROW at 0.7f, CREST at 1.05f, TURN at 1f, SQUASH at 0.03f),
                b(700)
            ),
            Act.FLY to arrayOf(
                b(0, SQUASH at 0.08f, TILT at 6f, CREST at 0.7f, RIGHT at 1f, RAISE_RIGHT at 50f, FAR at 1f, RAISE at 50f),
                b(420, RIGHT at 1f, RAISE_RIGHT at 50f, FAR at 1f, RAISE at 50f, RISE at 60f, TILT at -6f, SMILE at 0.7f, TAIL at 1.2f), b(640, RIGHT at 1f, RAISE_RIGHT at 14f, FAR at 1f, RAISE at 14f, RISE at 60f, TILT at -5f, SMILE at 0.7f, TAIL at 1.2f),
                b(900, RIGHT at 1f, RAISE_RIGHT at 50f, FAR at 1f, RAISE at 50f, RISE at 54f, TILT at -5f, SMILE at 0.7f, TAIL at 1.2f), b(1_160, RIGHT at 1f, RAISE_RIGHT at 14f, FAR at 1f, RAISE at 14f, RISE at 56f, TILT at -5f, SMILE at 0.7f, TAIL at 1f),
                b(1_420, RIGHT at 1f, RAISE_RIGHT at 40f, FAR at 1f, RAISE at 40f, RISE at 20f, TILT at -3f, SMILE at 0.7f), b(1_600, RIGHT at 1f, RAISE_RIGHT at 40f, FAR at 1f, RAISE at 40f, SQUASH at 0.04f, SMILE at 0.7f),
                b(1_800)
            ),
            Act.DANCE to arrayOf(
                b(0, ASIDE at -16f, LEAN at -4f, TILT at 6f, SMILE at 0.8f, RIGHT at 1f, RAISE_RIGHT at 20f, FAR at 1f, RAISE at 20f), b(480, ASIDE at 16f, LEAN at 4f, TILT at -6f, SMILE at 0.8f, RIGHT at 1f, RAISE_RIGHT at 40f, FAR at 1f, RAISE at 6f),
                b(960, ASIDE at -16f, LEAN at -4f, TILT at 6f, SMILE at 0.8f, RIGHT at 1f, RAISE_RIGHT at 6f, FAR at 1f, RAISE at 40f), b(1_440, SMILE at 0.8f, TILT at 0f, RIGHT at 1f, RAISE_RIGHT at 24f, FAR at 1f, RAISE at 24f), b(1_850)
            ),
            Act.HOP to arrayOf(
                b(0, SQUASH at 0.07f, SMILE at 0.7f), b(110, RISE at 44f, SMILE at 0.7f, CREST at 1.05f, TAIL at 1f), b(270, SQUASH at 0.05f, SMILE at 0.7f), b(400, RISE at 34f, SMILE at 0.7f, CREST at 1.05f, TAIL at 1f),
                b(550, SQUASH at 0.04f, SMILE at 0.7f), b(680, RISE at 24f, SMILE at 0.7f, CREST at 1.05f), b(820, SQUASH at 0.02f, SMILE at 0.7f), b(1_150)
            )
        )

        private fun down(from: Int, x: Float, y: Float, tilt: Float) = b(from, BOW at 4f, TILT at tilt, DUCK at 6f, LOOK_X at x, LOOK_Y at y, CREST at 0.72f, TURN at 0.1f, BROW at 0.15f)
        private fun sum(from: Int, x: Float, tilt: Float, wing: Float) = b(from, LOOK_X at x, LOOK_Y at -0.25f, TILT at tilt, CREST at 0.62f, BROW at 0.35f, TURN at 0.3f - 0.4f * x, SHRUG at wing)

        /**
         * Each kind of thought, the ways of it: the head to one side and the other, the eyes up or along, the crest half down, one wing (here his left; the
         * other the next time) a little open and back, a blink, in another order each time. A way goes round after its last beat.
         */
        private val THOUGHTS: Map<Thought, List<Array<Beat>>> = mapOf(
            // not known yet what about: he only takes it in
            Thought.ANY to listOf(
                arrayOf(b(0, TILT at -5f, LOOK_X at 0.6f, LOOK_Y at -0.6f, CREST at 0.8f, BROW at 0.5f, TURN at 0.4f), b(700, TILT at -5f, LOOK_X at 0.2f, LOOK_Y at -0.8f, CREST at 0.62f, BROW at 0.6f, TURN at 0.5f, FAR at 1f), b(2_000, TILT at 6f, LOOK_X at -0.5f, LOOK_Y at -0.7f, CREST at 0.6f, BROW at 0.5f, TURN at 0.7f), b(3_300)),
                arrayOf(b(0, TILT at 7f, LOOK_X at -0.6f, LOOK_Y at -0.5f, CREST at 0.84f, BROW at 0.4f, TURN at 0.8f), b(900, TILT at -4f, LOOK_X at 0.7f, LOOK_Y at -0.8f, CREST at 0.58f, BROW at 0.7f), b(1_300, TILT at -6f, LOOK_X at 0.7f, LOOK_Y at -0.8f, CREST at 0.58f, BROW at 0.7f, FAR at 1f), b(2_600, TILT at 2f, CREST at 0.66f, LOOK_Y at -0.5f), b(3_300)),
                arrayOf(b(0, TILT at 2f, LOOK_Y at 0.5f, LOOK_X at 0.3f, CREST at 0.7f, TURN at 0.3f, FAR at 1f), b(520, TILT at 2f, LOOK_Y at 0.3f, LOOK_X at 0.3f, CREST at 0.62f, LID at 0.95f, TURN at 0.3f, FAR at 1f), b(650, TILT at -7f, LOOK_Y at -0.9f, LOOK_X at 0.3f, CREST at 0.6f, BROW at 0.7f, FAR at 1f), b(1_400, TILT at -7f, LOOK_Y at -0.9f, LOOK_X at -0.4f, CREST at 0.6f, BROW at 0.7f), b(2_900))
            ),
            Thought.READ to listOf(
                // along one line, then the next
                arrayOf(down(0, -0.9f, 0.75f, 13f), down(280, 0f, 0.75f, 13f), down(480, 0.9f, 0.78f, 13f), down(760, -0.9f, 1f, 16f), down(1_010, 0f, 1f, 16f), down(1_230, 0.9f, 1f, 16f), b(1_560, TILT at -4f, LOOK_Y at -0.6f, CREST at 0.6f, BROW at 0.6f, FAR at 1f), b(2_700)),
                // down the column of figures, his wing a little out as if it kept the place
                arrayOf(b(0, BOW at 3f, TILT at 9f, DUCK at 3f, LOOK_X at 0.8f, LOOK_Y at 0.4f, CREST at 0.7f, TURN at -0.5f, FAR at 1f), b(420, BOW at 4f, TILT at 13f, DUCK at 5f, LOOK_X at 0.8f, LOOK_Y at 0.7f, CREST at 0.62f, TURN at -0.5f, FAR at 1f),
                    b(840, BOW at 5f, TILT at 17f, DUCK at 7f, LOOK_X at 0.8f, LOOK_Y at 1f, CREST at 0.56f, TURN at -0.5f, FAR at 1f), b(1_400, BOW at 2f, TILT at 5f, LOOK_Y at 0.5f, LOOK_X at -0.4f, CREST at 0.6f), b(2_600)),
                // over the whole page, then back to one place
                arrayOf(down(0, 0.8f, 0.6f, 11f), down(360, -0.8f, 1f, 15f), down(800, 0.1f, 0.9f, 18f), b(1_300, TILT at 8f, LOOK_X at -0.5f, LOOK_Y at -0.5f, CREST at 0.6f, TURN at 0.8f, BROW at 0.5f, FAR at 1f), b(2_500))
            ),
            Thought.ADD to listOf(
                arrayOf(sum(0, -0.9f, 1f, 0f), sum(300, 0.8f, 5f, 0f), sum(620, -0.6f, 1f, 0f), sum(900, 0.9f, 6f, 0f), b(1_280, TILT at -5f, LOOK_Y at -0.8f, CREST at 0.6f, BROW at 0.6f, FAR at 1f), b(2_500)),
                // counted off with his shoulder
                arrayOf(sum(0, 0.6f, -6f, 0.55f), sum(260, 0.6f, 2f, 0.1f), sum(520, 0f, -6f, 0.55f), sum(780, 0f, 2f, 0.1f), sum(1_040, -0.7f, -6f, 0.55f), b(1_360, TILT at 6f, LOOK_X at -0.7f, LOOK_Y at -0.4f, CREST at 0.55f, FAR at 1f), b(2_500)),
                arrayOf(b(0, LID at 0.72f, TILT at 5f, TURN at 0.6f, CREST at 0.5f, BROW at 0.6f, FAR at 1f), b(420, LID at 0.72f, TILT at 9f, TURN at 0.6f, CREST at 0.5f, BROW at 0.6f, FAR at 1f), b(640, LID at 0.5f, TILT at 2f, TURN at 0f, CREST at 0.6f, BROW at 0.7f, FAR at 1f), b(1_250, TILT at -5f, LOOK_X at 0.6f, LOOK_Y at -0.6f, CREST at 0.6f), b(2_400))
            ),
            Thought.DAY to listOf(
                arrayOf(b(0, TILT at -11f, LOOK_Y at -1f, LOOK_X at 0.7f, CREST at 0.55f, BROW at 0.8f, TURN at -0.3f), b(700, TILT at -9f, LOOK_Y at -1f, LOOK_X at 0f, CREST at 0.5f, BROW at 0.7f, FAR at 1f), b(1_900, TILT at -4f, LOOK_Y at -0.6f, LOOK_X at -0.5f, CREST at 0.6f, BROW at 0.6f), b(2_900)),
                arrayOf(b(0, TILT at 6f, LOOK_Y at -0.9f, LOOK_X at -0.8f, CREST at 0.6f, BROW at 0.6f, TURN at 0.9f, FAR at 1f), b(900, TILT at -8f, LOOK_Y at -1f, LOOK_X at 0.2f, CREST at 0.5f, BROW at 0.8f, TURN at 0.4f, FAR at 1f), b(1_500, TILT at -11f, LOOK_Y at -1f, LOOK_X at 0.6f, CREST at 0.55f, BROW at 0.8f), b(2_800)),
                arrayOf(b(0, TILT at 2f, LOOK_Y at 0.4f, LID at 0.4f, CREST at 0.6f), b(420, TILT at -10f, LOOK_Y at -1f, LOOK_X at -0.6f, CREST at 0.48f, BROW at 0.8f), b(1_100, TILT at -10f, LOOK_Y at -1f, LOOK_X at 0.5f, CREST at 0.48f, BROW at 0.8f, FAR at 1f), b(2_300, TILT at -3f, LOOK_Y at -0.4f, CREST at 0.6f), b(3_000))
            ),
            Thought.SHELF to listOf(
                arrayOf(b(0, TURN at -1f, LOOK_X at 1f, LOOK_Y at 0f, TILT at -2f, CREST at 0.7f, LEAN at 2f), b(620, TURN at -1f, LOOK_X at 1f, LOOK_Y at 0.8f, TILT at 6f, CREST at 0.62f, LEAN at 3f, FAR at 1f), b(1_800, TURN at 0.6f, TILT at 3f, LOOK_Y at -0.4f, CREST at 0.6f), b(2_700)),
                arrayOf(b(0, TURN at -1f, LOOK_X at 1f, LOOK_Y at -0.8f, TILT at -7f, DUCK at -6f, CREST at 0.66f, LEAN at 1f, BROW at 0.6f, FAR at 1f), b(900, TURN at -0.8f, LOOK_X at 0.9f, LOOK_Y at 0.3f, TILT at 1f, CREST at 0.6f, LEAN at 3f, FAR at 1f), b(1_400, TURN at -0.8f, LOOK_X at 0.9f, LOOK_Y at 0.9f, TILT at 8f, CREST at 0.55f, LEAN at 2f), b(2_600)),
                arrayOf(b(0, TILT at 7f, TURN at 0.6f, LOOK_X at -0.6f, LOOK_Y at -0.4f, CREST at 0.7f), b(500, TURN at -1f, LOOK_X at 1f, LOOK_Y at 0.1f, TILT at -3f, CREST at 0.6f, LEAN at 2f), b(1_000, TURN at -1f, LOOK_X at 1f, LOOK_Y at -0.6f, TILT at -6f, CREST at 0.6f, LEAN at 2f, FAR at 1f), b(2_200, TURN at -0.4f, LOOK_X at 0.6f, CREST at 0.65f), b(2_900))
            ),
            Thought.PONDER to listOf(
                arrayOf(b(0, CREST at 0.5f, TILT at -10f, LOOK_Y at -1f, LOOK_X at 0.55f, BROW at 0.7f, LEAN at -1.5f), b(800, CREST at 0.44f, TILT at -10f, LOOK_Y at -1f, LOOK_X at 0.2f, BROW at 0.8f, LEAN at -1.5f, FAR at 1f), b(2_100, CREST at 0.5f, TILT at 8f, LOOK_Y at -0.7f, LOOK_X at -0.6f, BROW at 0.6f, TURN at 0.8f), b(3_400)),
                arrayOf(b(0, CREST at 0.62f, TILT at 9f, LOOK_Y at -0.7f, LOOK_X at -0.8f, BROW at 0.5f, TURN at 0.9f, FAR at 1f), b(1_200, CREST at 0.5f, TILT at 9f, LOOK_Y at -0.7f, LOOK_X at -0.8f, BROW at 0.5f, TURN at 0.9f), b(1_500, CREST at 0.46f, TILT at -7f, LOOK_Y at -0.9f, LOOK_X at 0.5f, BROW at 0.8f, TURN at 0.3f), b(3_000)),
                arrayOf(b(0, CREST at 0.56f, TILT at 10f, DUCK at 3f, LOOK_Y at 0.8f, LOOK_X at 0.2f, BROW at 0.2f), b(700, CREST at 0.5f, TILT at 6f, LID at 0.95f, LOOK_Y at 0.2f), b(840, CREST at 0.5f, TILT at -8f, LOOK_Y at -1f, LOOK_X at -0.5f, BROW at 0.8f), b(1_300, CREST at 0.5f, TILT at -8f, LOOK_Y at -1f, LOOK_X at 0.4f, BROW at 0.8f, FAR at 1f), b(2_600, CREST at 0.56f, TILT at 3f, LOOK_Y at -0.4f), b(3_300))
            ),
            Thought.PUZZLED to listOf(
                arrayOf(b(0, TILT at 14f, TURN at 1f, BROW at 0.9f, CREST at 0.8f), b(500, TILT at 14f, TURN at 1f, BROW at 0.9f, CREST at 0.7f, LID at 1f, FAR at 1f), b(610, TILT at 14f, TURN at 1f, BROW at 1f, CREST at 0.66f, FAR at 1f), b(1_700, TILT at -5f, TURN at 0.6f, BROW at 0.6f, CREST at 0.7f), b(2_600)),
                arrayOf(b(0, TILT at -9f, TURN at 0.3f, BROW at -0.3f, CREST at 0.5f, LOOK_X at -0.5f, FAR at 1f), b(600, TILT at -9f, TURN at 0.3f, CREST at 0.5f, LID at 0.9f, FAR at 1f), b(720, TILT at 3f, TURN at 1f, BROW at 0.8f, CREST at 0.7f, FAR at 1f), b(1_300, TILT at 11f, TURN at 1f, BROW at 0.9f, CREST at 0.7f), b(2_500)),
                arrayOf(b(0, TILT at 4f, TURN at 1f, BROW at 0.4f, LOOK_X at 0.5f, LOOK_Y at -0.4f, CREST at 0.6f), b(450, TILT at 13f, TURN at 1f, BROW at 0.9f, LOOK_X at -0.4f, CREST at 0.55f), b(1_000, TILT at -8f, TURN at 0.7f, BROW at 0.9f, LOOK_X at 0.3f, CREST at 0.6f, FAR at 1f), b(2_200, TILT at 5f, TURN at 1f, BROW at 0.7f, CREST at 0.7f), b(2_900))
            )
        )

        /** What he is doing, from the look on the screen. */
        fun doingOf(phase: HudhudVoiceMode.Phase): Doing = when (phase) {
            HudhudVoiceMode.Phase.IDLE -> Doing.REST
            HudhudVoiceMode.Phase.LISTENING -> Doing.LISTEN
            HudhudVoiceMode.Phase.THINKING -> Doing.THINK
            HudhudVoiceMode.Phase.SPEAKING -> Doing.SPEAK
        }
    }
}
