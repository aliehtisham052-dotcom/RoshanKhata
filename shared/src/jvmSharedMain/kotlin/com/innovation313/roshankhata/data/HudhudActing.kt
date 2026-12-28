package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudPicture.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * How Hudhud acts (the owner, 23 Dec 2026: he must react when he is asked, and his act must belong to what was asked; 24 Dec: with his own pictures,
 * and no wing that looks cut off). What he is doing says which [HudhudPicture] he should be; he gets there only over pictures that lie next to
 * each other ([NEXT]): a wing always opens and folds through all its steps, and one head leans over into the other. The nod, the breath, a hop
 * are springs on top ([Pose]). An answer's [Act] never holds the answer back and never repeats by itself.
 *
 * Pure, and the same each time for the same calls. [HudhudRig] says where a picture is drawn, the phone and the computer draw it.
 */
class HudhudActing(private var seed: Int = 7) {

    /** What he does with an answer. */
    enum class Act {
        /** Only the words. */ PLAIN,
        /** Somebody's ledger: he reads the page, then shows it. */ LEDGER,
        /** More than before: he shows it, and gives a little hop. */ UP,
        /** Less than before: plainly, and he is sorry with the owner. */ DOWN,
        /** A day that comes, a cheque: he looks up to remember the day, then is serious. */ DUE,
        /** Goods running out or past their date: he points once, then is serious. */ STOCK,
        /** The drawer: he counts, then shows the sum. */ CASH,
        /** Something to be written: he looks it over, then holds it out to have it confirmed. */ NOTE,
        /** How something is done: he points to it. */ SHOW,
        /** He asks back: head to one side, waiting. */ ASK,
        /** He does not know, or did not understand. */ SORRY,
        /** Very good news: both wings. */ JOY,
        WARN, SOFT, SALAAM, JOKE, BYE,
        /** The owner's finger on him: a hop, and every second time he turns about once. */ TAP,
        /** What he can be asked to show. */ FLY, DANCE, HOP,
        /** A finger held on him: both wings, then salaam. */ GREET,
        /** Two taps: he is tickled, and wriggles and laughs where he stands. */ TICKLE
    }

    /** What he is thinking about: each has its own look, in three ways, and never the same way twice running. */
    enum class Thought { ANY, READ, ADD, DAY, SHELF, PONDER, PUZZLED }

    enum class Doing { REST, LISTEN, THINK, SPEAK }

    /** One picture as it is drawn now: how clearly, its head bent so far from its own place, and turned about like a mirror or not. */
    class Layer(@JvmField var picture: HudhudPicture = STAND) {
        @JvmField var alpha = 1f
        @JvmField var bend = 0f
        @JvmField var dx = 0f
        @JvmField var dy = 0f
        @JvmField var mirrored = false
    }

    /** All that is to be drawn: [under], then [over] when a change is on its way ([changing]), and on a straight head the [lid] over his eyes and the [beak]. */
    class Pose {
        val under = Layer()
        val over = Layer()
        var changing = false; internal set
        /** 0: his eyes are open. */
        var lid = 0f; internal set
        /** 0 shut, 1 half open, 2 open. */
        var beak = 0; internal set
        var tilt = 0f; internal set
        var lean = 0f; internal set
        var rise = 0f; internal set
        var squash = 0f; internal set
        var aside = 0f; internal set
        var breath = 0f; internal set
        /** The picture he is, or is becoming. */
        val now: HudhudPicture get() = if (changing) over.picture else under.picture
    }

    val pose = Pose()

    /** Whether a picture can be drawn already; he waits as he stands until it can, and is told of each one he will need. */
    var ready: (HudhudPicture) -> Boolean = { true }

    private var doing = Doing.REST
    private var act = Act.PLAIN
    private var thought = Thought.ANY

    /** Where he is, where to, and how far on the way (0 to 1); mirrored only while he turns about. */
    private var here = STAND
    private var there: HudhudPicture? = null
    private var hereTurned = false
    private var thereTurned = false
    private var way = 0f
    private var wayMs = 1f

    private var script: List<Beat>? = null
    private var scriptT = 0f
    private var turning = -1
    private var taps = 0

    private val at = FloatArray(SPRINGS)
    private val speed = FloatArray(SPRINGS)
    private val want = FloatArray(SPRINGS)

    private var t = 0f
    private var since = 0f
    private var quietSince = 0f
    private var level = 0f
    private var voice = 0f
    private var beakT = 0f
    private var hush = 0f
    private var phrase = false
    private var nod = 0f
    /** The wing he talks with: open since, or -1; which one; and how long both have been at his sides. */
    private var openT = -1f
    private var near = false
    private var wingsRest = 9_000f
    private var ways: List<Beat> = THOUGHTS.getValue(Thought.ANY)[0]
    private val lastWay = IntArray(Thought.entries.size) { -1 }
    private var thinkT = 0f
    private var blinkAt = 1_500f
    private var blinkT = -1f
    private var twice = false
    private var tiltTo = 1f
    private var glanceAt = 5_000f
    private var glanceT = -1f
    private var glanceTo = 0f

    init { compose() }

    /** What he is doing changed. An act goes on while he says its answer; the microphone or a new question ends it at once. */
    fun doing(now: Doing) {
        if (now == doing) return
        if (now == Doing.LISTEN || now == Doing.THINK) { script = null; act = Act.PLAIN }
        if (now == Doing.LISTEN) tiltTo = -tiltTo
        if (now == Doing.THINK) think(Thought.ANY)
        doing = now
        since = 0f; quietSince = 0f; level = 0f; voice = 0f; hush = 0f
        phrase = now == Doing.SPEAK; openT = -1f; nod = 0f; glanceT = -1f; glanceAt = t + 4_000f
    }

    /** What he is thinking about, as soon as it is known. The way of it is not the last one. An answer that is ready never waits for it. */
    fun think(about: Thought) {
        if (doing == Doing.THINK && about == thought && thinkT < 200f) return
        thought = about
        val all = THOUGHTS.getValue(about)
        val i = about.ordinal
        lastWay[i] = if (lastWay[i] < 0) (chance() * all.size).toInt().coerceAtMost(all.size - 1) else (lastWay[i] + 1 + (chance() * (all.size - 1)).toInt().coerceAtMost(all.size - 2)) % all.size
        ways = all[lastWay[i]]
        thinkT = 0f
    }

    /** The answer is on show: what he does with it. */
    fun play(what: Act) {
        act = what
        quietSince = 0f; scriptT = 0f; openT = -1f; wingsRest = 0f
        glanceT = -1f; glanceAt = t + 5_000f
        if (blinkAt < t + 700f) blinkAt = t + 700f
        script = SCRIPTS[what]
        if (what == Act.TAP && ++taps % 2 == 0 && turning < 0) { script = null; turning = 0 }
    }

    /** How loud the owner is, 0 to 1. */
    fun hear(loud: Float) { level += (loud.coerceIn(0f, 1f) - level) * 0.3f }

    /** How loud his own voice is now, 0 to 1 (from the sound itself, or [HudhudLips] when the phone gives none). */
    fun say(loud: Float) { voice = loud.coerceIn(0f, 1f) }

    /** [ms] have passed. The answer: 0 draw the next frame; more: nothing moves for so many milliseconds; [STILL]: nothing moves until something happens. */
    fun step(ms: Float): Float {
        val dt = ms.coerceIn(0f, MAX_STEP_MS)
        t += dt; since += dt; quietSince += dt; beakT += dt
        val asleep = doing == Doing.REST && quietSince >= STILL_AFTER_MS
        if (doing == Doing.THINK) thinkT += dt
        script?.let { scriptT += dt; if (scriptT >= it.last().until) script = null }
        phrases(dt)
        aim()
        go(dt)
        var moving = there != null
        for (i in 0 until SPRINGS) if (spring(i, dt / 1000f)) moving = true
        if (blinkT < 0f && t >= blinkAt && !asleep) blinkT = 0f
        if (blinkT >= 0f) { blinkT += dt; moving = true; if (blinkT > BLINK_MS) { blinkT = -1f; blinkAt = t + if (!twice && chance() < 0.18f) { twice = true; 140f } else { twice = false; 2_200f + 4_200f * chance() } } }
        if (doing == Doing.REST && script == null && turning < 0) {
            if (glanceT < 0f && t >= glanceAt && !asleep) { glanceT = 0f; glanceTo = (if (glanceTo > 0f) -1f else 1f) * (2f + 2f * chance()) }
            if (glanceT >= 0f) { glanceT += dt; if (glanceT > GLANCE_MS) { glanceT = -1f; glanceAt = t + 6_000f + 6_000f * chance() } }
        }
        compose()
        if (doing != Doing.REST || moving || script != null || turning >= 0 || glanceT >= 0f || here != aimed()) return 0f
        if (asleep) return if (breathing()) 0f else STILL
        if (breathing()) return 0f
        return minOf(HudhudMotion.REST_EVERY_MS - quietSince % HudhudMotion.REST_EVERY_MS, blinkAt - t, glanceAt - t, graveLeft()).coerceAtLeast(1f)
    }

    /** At once as he ends up, for a phone with its animations off: nothing moves, but he still looks what he means. */
    fun settle() {
        script = null; blinkT = -1f; glanceT = -1f; openT = -1f; phrase = false; turning = -1; there = null; way = 0f; hereTurned = false; thereTurned = false
        val shown = if (doing == Doing.REST || doing == Doing.SPEAK) MEANT[act] ?: STAND else aimed()
        if (ready(shown)) here = shown
        want.fill(0f); at.fill(0f); speed.fill(0f)
        voice = 0f
        compose(); pose.breath = 0f; pose.lid = 0f
    }

    // ------------------------------------------------------------------------------------------- where to

    private fun breathing(): Boolean = quietSince % HudhudMotion.REST_EVERY_MS < HudhudMotion.BREATH_MS && quietSince < STILL_AFTER_MS + HudhudMotion.BREATH_MS

    private fun beat(all: List<Beat>, ms: Float): Beat { for (b in all) if (ms < b.until) return b; return all.last() }

    /** After an answer that is grave or soft he goes on looking so while he says it, and a little longer. */
    private fun mooded(): HudhudPicture? = if (doing == Doing.SPEAK || quietSince < GRAVE_MS) STAYS[act] else null
    private fun graveLeft(): Float = if (act in STAYS && quietSince < GRAVE_MS) GRAVE_MS - quietSince else Float.MAX_VALUE

    /** The picture he should be now. */
    private fun aimed(): HudhudPicture {
        script?.let { return beat(it, scriptT).look }
        return when (doing) {
            // a wing behind his head, looking at the owner (25 Dec 2026, BC-3904, the owner: "meri taraf kaan lagaye")
            Doing.LISTEN -> LISTEN
            Doing.THINK -> beat(ways, thinkT % ways.last().until).look
            Doing.SPEAK -> mooded() ?: if (openT >= 0f) (if (near) HALF_NEAR else SHOW) else STAND
            Doing.REST -> mooded() ?: STAND
        }
    }

    /** A new phrase begins with the first sound after a silence: a small nod, and now and then one wing, the far one and the near one in turn. */
    private fun phrases(dt: Float) {
        wingsRest = if (here in CLOSED && openT < 0f) wingsRest + dt else 0f
        if (doing != Doing.SPEAK) return
        if (voice < 0.08f) hush += dt else { if (hush > PHRASE_GAP_MS) phrase = true; hush = 0f }
        if (openT >= 0f) { openT += dt; if (openT > HOLD_MS) openT = -1f }
        if (phrase && script == null) {
            phrase = false
            nod = (if (nod > 0f) -1f else 1f) * (1.2f + 1.6f * chance())
            if (openT < 0f && wingsRest >= WINGS_REST_MS && act !in STAYS && act !in QUIET_WING) { openT = 0f; near = !near }
        }
    }

    private fun aim() {
        want.fill(0f)
        val b = script?.let { beat(it, scriptT) } ?: if (doing == Doing.THINK) beat(ways, thinkT % ways.last().until) else null
        if (b != null) { want[TILT] = b.tilt; want[LEAN] = b.lean; want[RISE] = b.rise; want[SQUASH] = b.squash; want[ASIDE] = b.aside; return }
        when (doing) {
            Doing.LISTEN -> { want[LEAN] = 2f + 3f * level; want[SQUASH] = 0.015f + 0.02f * level }
            Doing.SPEAK -> want[TILT] = nod
            else -> if (glanceT >= 0f) want[TILT] = glanceTo
        }
    }

    // ------------------------------------------------------------------------------------------- from picture to picture

    private fun go(dt: Float) {
        var left = dt
        while (true) {
            if (there == null) next()
            val to = there ?: return
            way += left / wayMs
            if (way < 1f) return
            // what is over of this step's time goes into the next one, so a slow phone is as quick as a fast one
            left = (way - 1f) * wayMs
            here = to; hereTurned = thereTurned; there = null; way = 0f
            if (left <= 0f) return
        }
    }

    private fun next() {
        if (turning >= 0) {
            // the turn begins and ends as he stands
            if (here != STAND && turning == 0) { towards(STAND); return }
            if (turning >= TURN.size) { turning = -1; return }
            val (p, m) = TURN[turning]
            // its pictures are read only now; if they do not come he lets it be
            if (!TURN.all { ready(it.first) }) { if (quietSince > TURN_WAITS_MS) turning = -1; return }
            there = p; thereTurned = m; wayMs = TURN_MS; way = 0f; turning++
            return
        }
        val to = aimed()
        if (here != to) towards(to)
    }

    private fun towards(to: HudhudPicture) {
        val first = PATHS[here.ordinal][to.ordinal] ?: return
        if (!ready(first) or !ready(to)) return
        there = first; thereTurned = false; way = 0f
        val folding = first in CLOSED || steps(first) < steps(here)
        wayMs = when {
            here in WINGS && first in WINGS -> if (folding) FOLD_MS else OPEN_MS
            else -> HEAD_MS
        } * if (act == Act.SOFT) 1.4f else 1f
        // the body gives a little with the head: a change of look is a movement of all of him
        if (first !in WINGS || here !in WINGS) speed[SQUASH] += 0.22f
    }

    private fun compose() {
        val o = pose
        val to = there
        o.under.picture = here; o.under.mirrored = hereTurned
        o.changing = to != null
        o.under.alpha = 1f; o.under.bend = 0f; o.under.dx = 0f; o.under.dy = 0f
        if (to != null) {
            // turning about, the two are apart from each other: a quick change, no lingering of both
            val p = if (turning >= 0) HudhudRig.smooth(0.34f, 0.66f, way) else HudhudRig.smooth(0f, 1f, way)
            // Never two of him at once (25 Dec 2026, BC-3903, the owner's recording: "2-2, 3-3 sar"): one picture gives way to the next in one
            // step, half way, when both heads lean alike (the bend below), so the step is at its smallest there.
            o.under.alpha = if (p < 0.5f) 1f else 0f
            o.over.picture = to; o.over.mirrored = thereTurned
            o.over.alpha = 1f - o.under.alpha
            val d = to.bend - here.bend; val x = to.dx - here.dx; val y = to.dy - here.dy
            o.under.bend = p * d; o.under.dx = p * x; o.under.dy = p * y
            o.over.bend = (p - 1f) * d; o.over.dx = (p - 1f) * x; o.over.dy = (p - 1f) * y
        }
        o.tilt = at[TILT]; o.lean = at[LEAN]; o.rise = at[RISE].coerceIn(0f, MAX_RISE); o.squash = at[SQUASH]; o.aside = at[ASIDE]
        val every = if (doing == Doing.SPEAK) HudhudMotion.SPEAK_EVERY_MS else HudhudMotion.REST_EVERY_MS
        o.breath = if (quietSince < STILL_AFTER_MS + HudhudMotion.BREATH_MS) HudhudMotion.breath(quietSince.toLong(), every) else 0f
        o.lid = if (blinkT < 0f) 0f else if (blinkT < 50f) blinkT / 50f else if (blinkT < 110f) 1f else (1f - (blinkT - 110f) / (BLINK_MS - 110f)).coerceIn(0f, 1f)
        // three beaks, one at a time; never quicker than an eye can follow
        val open = if (voice > (if (o.beak == 2) 0.42f else 0.52f)) 2 else if (voice > (if (o.beak >= 1) 0.08f else 0.14f)) 1 else 0
        if (open != o.beak && (beakT >= BEAK_MS || voice == 0f)) { o.beak = if (abs(open - o.beak) > 1) 1 else open; beakT = 0f }
    }

    /** A damped spring worked out exactly, so a slow phone's long step is as safe as a short one. True while it still moves. */
    private fun spring(i: Int, dt: Float): Boolean {
        val w = 2f * PI.toFloat() * QUICK[i]
        val z = DAMP[i]
        val x0 = at[i] - want[i]
        val v0 = speed[i]
        if (abs(x0) < THERE[i] && abs(v0) < THERE[i] * 4f) { at[i] = want[i]; speed[i] = 0f; return false }
        val e = exp(-z * w * dt)
        val wd = w * sqrt(1f - z * z)
        val c = (v0 + z * w * x0) / wd
        val co = cos(wd * dt); val si = sin(wd * dt)
        at[i] = want[i] + e * (x0 * co + c * si)
        speed[i] = e * ((c * wd - z * w * x0) * co - (x0 * wd + z * w * c) * si)
        return true
    }

    private fun chance(): Float { seed = seed * 1_103_515_245 + 12_345; return ((seed ushr 16) and 0x7fff) / 32_768f }

    /** Until so many milliseconds of a script he is to be [look], his head and body so. */
    internal class Beat(val until: Float, val look: HudhudPicture, val tilt: Float, val lean: Float, val rise: Float, val squash: Float, val aside: Float)

    companion object {
        const val STILL = -1f
        const val STILL_AFTER_MS = HudhudMotion.STILL_AFTER_MS.toFloat()
        const val MAX_STEP_MS = 100f
        const val BLINK_MS = 190f
        const val GLANCE_MS = 1_500f
        const val HOLD_MS = 1_500f
        const val PHRASE_GAP_MS = 150f
        const val GRAVE_MS = 4_000f
        const val BEAK_MS = 55f
        /** A wing's step open, a wing's step shut, a head's change, a step of the turn. */
        const val OPEN_MS = 70f
        const val FOLD_MS = 90f
        const val HEAD_MS = 210f
        const val TURN_MS = 130f
        private const val TURN_WAITS_MS = 1_500f
        /** Both wings at his sides at least so long between two gestures. */
        const val WINGS_REST_MS = 2_600f
        /** A hop's height on the 512 drawing. */
        const val MAX_RISE = 60f

        private const val TILT = 0; private const val LEAN = 1; private const val RISE = 2; private const val SQUASH = 3; private const val ASIDE = 4
        private const val SPRINGS = 5
        /** How quick each is (swings a second), how firmly it stops, and when it is there. */
        private val QUICK = floatArrayOf(2.2f, 1.8f, 3.4f, 4.2f, 2.4f)
        private val DAMP = floatArrayOf(0.8f, 0.9f, 0.95f, 0.62f, 0.85f)
        private val THERE = floatArrayOf(0.04f, 0.04f, 0.1f, 0.0008f, 0.1f)

        private val QUIET_WING = setOf(Act.ASK, Act.NOTE, Act.SORRY)
        private val STAYS = mapOf(Act.SOFT to SOFT, Act.WARN to WARN, Act.DUE to WARN)
        /** What he looks like for each act with the animations off. */
        internal val MEANT = mapOf(
            Act.LEDGER to SHOW, Act.UP to SHOW, Act.DOWN to SOFT, Act.DUE to WARN, Act.STOCK to WARN, Act.CASH to SHOW, Act.NOTE to SHOW, Act.SHOW to SHOW, Act.ASK to PUZZLED, Act.SORRY to PUZZLED,
            Act.JOY to GLAD, Act.WARN to WARN, Act.SOFT to SOFT, Act.SALAAM to SALAAM, Act.GREET to SALAAM, Act.JOKE to GLAD, Act.BYE to BYE
        )
        /** Pictures with an open wing, each with how far, and the ones with both at his sides. */
        private val WINGS = mapOf(STAND to 0, LIFT to 1, LIFTED to 2, TURNED to 3, HALF to 4, SHOW to 4, LEVEL to 5, GLAD to 6, HALF_NEAR to 1, LEVEL_NEAR to 2, BYE to 3)
        private val CLOSED = setOf(STAND, SALAAM, READ, COUNT, PUZZLED, PONDER, LISTEN, WARN, SOFT)
        private fun steps(p: HudhudPicture) = WINGS[p] ?: 0

        /** The pictures that lie next to each other: he goes from one to the other only so. */
        internal val NEXT: List<Pair<HudhudPicture, HudhudPicture>> = listOf(
            STAND to LIFT, LIFT to LIFTED, LIFTED to TURNED, TURNED to HALF, HALF to LEVEL, LEVEL to GLAD, TURNED to SHOW,
            STAND to HALF_NEAR, HALF_NEAR to LEVEL_NEAR, LEVEL_NEAR to BYE,
            STAND to SALAAM, STAND to READ, STAND to COUNT, STAND to PUZZLED, STAND to PONDER, STAND to LISTEN, STAND to WARN, STAND to SOFT, READ to COUNT, WARN to SOFT
        )

        /** For each picture and where he wants to go, the next one on the shortest way. */
        internal val PATHS: Array<Array<HudhudPicture?>> = run {
            val all = HudhudPicture.entries
            Array(all.size) { from ->
                val first = arrayOfNulls<HudhudPicture>(all.size)
                val seen = BooleanArray(all.size); seen[from] = true
                val line = ArrayDeque(listOf(all[from]))
                while (line.isNotEmpty()) {
                    val p = line.removeFirst()
                    for ((a, b) in NEXT) {
                        val q = if (a == p) b else if (b == p) a else continue
                        if (seen[q.ordinal]) continue
                        seen[q.ordinal] = true
                        first[q.ordinal] = if (p.ordinal == from) q else first[p.ordinal]
                        line.addLast(q)
                    }
                }
                first
            }
        }

        /** Once about, the way a bird turns round: from the side, from behind, and round the other side. */
        internal val TURN: List<Pair<HudhudPicture, Boolean>> = listOf(
            SIDE to false, BEHIND to false, BACK to false, BEHIND to true, SIDE to true, STAND to true, FRONT to false, STAND to false
        )

        private fun b(ms: Int, look: HudhudPicture, tilt: Float = 0f, lean: Float = 0f, rise: Float = 0f, squash: Float = 0f, aside: Float = 0f) = Beat(ms.toFloat(), look, tilt, lean, rise, squash, aside)

        /** Lengths, one after the other, made into the moments they end at. */
        private fun all(vararg beats: Beat): List<Beat> { var t = 0f; return beats.map { t += it.until; Beat(t, it.look, it.tilt, it.lean, it.rise, it.squash, it.aside) } }

        internal val SCRIPTS: Map<Act, List<Beat>> = mapOf(
            Act.LEDGER to all(b(360, READ, -2f), b(420, READ, 2f), b(1_300, SHOW)),
            Act.UP to all(b(420, SHOW), b(150, SHOW, rise = 20f), b(900, SHOW)),
            Act.DOWN to all(b(1_700, SOFT)),
            Act.DUE to all(b(750, PONDER, -2f), b(1_200, WARN, 1f)),
            Act.STOCK to all(b(1_150, SHOW, lean = 1.5f), b(1_100, WARN)),
            Act.CASH to all(b(320, COUNT, 2f), b(320, COUNT, -2f), b(320, COUNT, 2f), b(1_200, SHOW)),
            Act.NOTE to all(b(400, READ, 2f), b(400, READ, -1f), b(1_200, SHOW)),
            Act.SHOW to all(b(1_900, SHOW, lean = 1.5f)),
            Act.ASK to all(b(1_800, PUZZLED)),
            Act.SORRY to all(b(900, PUZZLED), b(900, SOFT)),
            Act.JOY to all(b(230, LEVEL, squash = 0.05f), b(200, GLAD, rise = 34f), b(300, GLAD), b(180, GLAD, rise = 18f), b(900, GLAD)),
            Act.WARN to all(b(1_600, WARN, lean = 1.5f)),
            Act.SOFT to all(b(1_600, SOFT, 1.5f)),
            Act.SALAAM to all(b(500, SALAAM, 3f), b(1_300, SALAAM)),
            Act.JOKE to all(b(500, GLAD), b(150, GLAD, rise = 14f), b(600, GLAD)),
            // he waves: up, a little down, up
            Act.BYE to all(b(560, BYE), b(130, LEVEL_NEAR), b(330, BYE), b(130, LEVEL_NEAR), b(330, BYE), b(130, LEVEL_NEAR), b(500, BYE)),
            Act.TAP to all(b(90, STAND, squash = 0.05f), b(150, LIFTED, rise = 26f), b(460, STAND, squash = 0.02f)),
            // the wings beat for as long as his flight about the screen lasts ([HudhudFlight.LOOP_MS])
            Act.FLY to all(
                b(230, HALF, squash = 0.07f), b(260, GLAD, rise = 30f), b(230, HALF, rise = 36f), b(260, GLAD, rise = 30f), b(230, HALF, rise = 36f), b(260, GLAD, rise = 30f),
                b(230, HALF, rise = 36f), b(260, GLAD, rise = 30f), b(230, HALF, rise = 36f), b(260, GLAD, rise = 30f), b(230, HALF, rise = 36f), b(260, GLAD, rise = 30f),
                b(230, HALF, rise = 36f), b(260, GLAD, rise = 30f), b(230, HALF, rise = 36f), b(260, GLAD, rise = 30f),
                b(230, HALF, rise = 30f), b(260, GLAD, rise = 20f), b(200, LEVEL), b(200, HALF, squash = 0.03f)
            ),
            Act.GREET to all(b(800, GLAD), b(1_600, SALAAM)),
            Act.TICKLE to all(
                b(130, LIFTED, 3f), b(130, LIFTED, -3f), b(130, TURNED, 3f), b(130, TURNED, -3f), b(130, TURNED, 3f), b(130, TURNED, -3f),
                b(300, GLAD, 2f), b(130, GLAD, -2f), b(130, GLAD, 2f), b(350, GLAD)
            ),
            Act.DANCE to all(b(420, HALF, 5f, -3f, aside = -14f), b(420, LEVEL, -5f, 3f, aside = 14f), b(420, HALF, 5f, -3f, aside = -14f), b(420, LEVEL, -5f, 3f, aside = 14f), b(300, HALF)),
            Act.HOP to all(b(110, STAND, squash = 0.06f), b(170, LIFTED, rise = 44f), b(130, LIFT, squash = 0.04f), b(160, LIFTED, rise = 34f), b(130, LIFT, squash = 0.03f), b(150, LIFTED, rise = 24f), b(420, STAND))
        )

        /** Each kind of thought, three ways of it; a way goes round after its last beat, for a book that takes long. */
        internal val THOUGHTS: Map<Thought, List<List<Beat>>> = mapOf(
            // not known yet what about: he only takes it in
            Thought.ANY to listOf(
                all(b(1_300, READ, -1.5f), b(1_100, READ, 3f)),
                all(b(900, READ, 2f), b(1_200, READ, 1f)),
                all(b(700, READ, -1f), b(1_500, READ, 1.5f))
            ),
            Thought.READ to listOf(
                all(b(420, READ, -3f), b(420, READ, 0f), b(420, READ, 3f), b(700, READ, -3f), b(900, STAND)),
                all(b(700, READ, 2f), b(1_100, COUNT, -1f), b(700, READ, -2f)),
                all(b(600, COUNT, 1f), b(420, READ, -3f), b(420, READ, 1f), b(800, READ, 3f))
            ),
            Thought.ADD to listOf(
                all(b(330, COUNT, 2f), b(330, COUNT, -2f), b(330, COUNT, 2f), b(330, COUNT, -2f), b(1_000, STAND)),
                all(b(800, STAND, -1f), b(330, COUNT, 2f), b(330, COUNT, -2f), b(700, COUNT, 1f)),
                all(b(600, READ, 1f), b(330, COUNT, -2f), b(330, COUNT, 2f), b(900, COUNT))
            ),
            Thought.DAY to listOf(
                all(b(1_200, READ, -2f), b(1_200, READ, 3f)),
                all(b(900, READ, 2f), b(330, COUNT, 2f), b(330, COUNT, -2f), b(700, COUNT)),
                all(b(600, READ, 1f), b(1_600, READ, -1f))
            ),
            Thought.SHELF to listOf(
                all(b(900, SHOW), b(1_100, READ, 1f)),
                all(b(700, STAND, 2f), b(1_100, SHOW)),
                all(b(700, READ, -2f), b(500, READ, 2f), b(1_000, SHOW))
            ),
            Thought.PONDER to listOf(
                all(b(1_300, PONDER), b(1_300, PONDER, 4f)),
                all(b(1_000, PONDER, 2f), b(1_100, PUZZLED)),
                all(b(700, WARN, 2f), b(1_500, PONDER, -1f))
            ),
            Thought.PUZZLED to listOf(
                all(b(1_200, PUZZLED), b(1_000, PUZZLED, 4f)),
                all(b(900, PUZZLED), b(1_100, PONDER, 1f)),
                all(b(700, PONDER, -1f), b(1_300, PUZZLED, 2f))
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
