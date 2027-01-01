package com.innovation313.roshankhata.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * How Hudhud acts (the owner, 23 Dec 2026: he must react when he is asked, and his act must belong to what was asked; 31 Dec: exactly as in the film
 * he approved). What he is doing says which movements of the film he goes through ([Take]); between two of them he always comes back to
 * standing, so nothing of him ever jumps. The breath, a glance, a nod while he talks and the voice's beak lie on top. An answer's [Act] never
 * holds the answer back and never repeats by itself.
 *
 * Pure, and the same each time for the same calls. [HudhudFigure] says where his pieces are drawn, the phone and the computer draw them.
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
        /** What he can be asked to show; CROSS: his flight to the other side; ARRIVE: he comes flying and lands. */ FLY, CROSS, ARRIVE, DANCE, HOP,
        /** A finger held on him: both wings, then salaam. */ GREET,
        /** Two taps: he is tickled, and wriggles and laughs where he stands. */ TICKLE,
        /** He sits down and stays ([SIT] again, or anything else, and he is up). */ SIT,
        /** Something was done well: he nods. */ NOD
    }

    /** What he is thinking about: each has its own look, in three ways, and never the same way twice running. */
    enum class Thought { ANY, READ, ADD, DAY, SHELF, PONDER, PUZZLED }

    enum class Doing { REST, LISTEN, THINK, SPEAK }

    /** He as he is to be drawn now. */
    val pose = HudhudFigure.Pose()

    /** His movements; until they are read he stands. */
    var pack: HudhudPack? = null
    /** Whether the pieces of a movement can be drawn already; he waits as he stands until they can, and is asked for the one after it too. */
    var ready: (String) -> Boolean = { true }

    /** A movement of the film from one frame to another; [loops]: it goes on between [turnFrom] and [to] until he does something else. */
    internal class Take(val track: String, val from: Int = 0, val to: Int = LAST, val loops: Boolean = false, val turnFrom: Int = 0, val quick: Float = 1f)

    private var doing = Doing.REST
    private var act = Act.PLAIN
    private var thought = Thought.ANY

    private var takes: List<Take> = emptyList()
    private var take = 0
    private var at = 0f
    /** What he is doing for: the wings and heads of a doing (listening, thinking), or of an act. */
    private var line = Line.NONE
    private enum class Line { NONE, ACT, THINK, LISTEN, TALK }

    /** Coming back to standing: from where, and for how long already. */
    private val left = HudhudFigure.Pose()
    private var leaving = -1f
    private var leaveMs = LEAVE_MS
    private var next: (() -> Unit)? = null
    private val film = HudhudFigure.Pose()
    /** How long he has waited for pieces that do not come. */
    private var waited = 0f

    private val pos = FloatArray(SPRINGS)
    private val speed = FloatArray(SPRINGS)
    private val want = FloatArray(SPRINGS)

    private var t = 0f
    private var quietSince = 0f
    private var level = 0f
    private var voice = 0f
    private var beakT = 0f
    private var beak = 0
    private var hush = 0f
    private var phrase = false
    private var nod = 0f
    private var wingsRest = 9_000f
    private val lastWay = IntArray(Thought.entries.size) { -1 }
    private var thinkT = 0f
    private var blinkAt = 1_500f
    private var blinkT = -1f
    private var twice = false
    private var glanceAt = 5_000f
    private var glanceT = -1f
    private var glanceTo = 0f

    /** What he is doing changed. An act goes on while he says its answer; the microphone or a new question ends it at once. */
    fun doing(now: Doing) {
        if (now == doing) return
        val was = doing
        doing = now
        quietSince = 0f; level = 0f; voice = 0f; hush = 0f
        phrase = now == Doing.SPEAK; nod = 0f; glanceT = -1f; glanceAt = t + 4_000f
        when (now) {
            Doing.LISTEN -> { act = Act.PLAIN; go(Line.LISTEN, LISTENING) }
            Doing.THINK -> { act = Act.PLAIN; think(Thought.ANY) }
            else -> if (was == Doing.LISTEN || was == Doing.THINK) { if (line == Line.LISTEN || line == Line.THINK) go(Line.NONE, emptyList()) }
        }
    }

    /** What he is thinking about, as soon as it is known. The way of it is not the last one. An answer that is ready never waits for it. */
    fun think(about: Thought) {
        if (doing == Doing.THINK && about == thought && thinkT < 200f && line == Line.THINK) return
        thought = about
        val all = THOUGHTS.getValue(about)
        val i = about.ordinal
        lastWay[i] = if (lastWay[i] < 0) (chance() * all.size).toInt().coerceAtMost(all.size - 1) else (lastWay[i] + 1 + (chance() * (all.size - 1)).toInt().coerceAtMost(all.size - 2)) % all.size
        thinkT = 0f
        val way = all[lastWay[i]]
        // the same movement goes on: he does not begin it again
        if (line == Line.THINK && leaving < 0f && takes.isNotEmpty() && takes[take].track == way[0].track) return
        go(Line.THINK, way)
    }

    /** The answer is on show: what he does with it. */
    fun play(what: Act) {
        val sat = act == Act.SIT && what == Act.SIT
        act = if (sat) Act.PLAIN else what
        quietSince = 0f; wingsRest = 0f
        glanceT = -1f; glanceAt = t + 5_000f
        if (blinkAt < t + 700f) blinkAt = t + 700f
        go(if (SCRIPTS[act].isNullOrEmpty()) Line.NONE else Line.ACT, SCRIPTS[act].orEmpty())
    }

    /** How loud the owner is, 0 to 1. */
    fun hear(loud: Float) { level += (loud.coerceIn(0f, 1f) - level) * 0.3f }

    /** How loud his own voice is now, 0 to 1 (from the sound itself, or [HudhudLips] when the phone gives none). */
    fun say(loud: Float) { voice = loud.coerceIn(0f, 1f) }

    /** What he is going through now, for a test: the movement's name, or "" while he stands. */
    val track: String get() = if (leaving < 0f && takes.isNotEmpty()) takes[take].track else ""

    /**
     * His flight's own time: 0 until his feet leave the ground, 1 from when they touch it again, -1 while he does not fly. Whoever moves him over
     * the page asks this and keeps no clock of its own: a phone that is slow, or still reads his pieces, holds both back together (BC-3950).
     */
    val flight: Float get() {
        if (line != Line.ACT || act !in FLIGHTS || takes.isEmpty() && leaving < 0f) return -1f
        if (takes.isEmpty()) return 0f
        var past = 0f; var leaves = 0f; var lands = 0f; var all = 0f
        for ((i, x) in takes.withIndex()) {
            if (x.track == "takeoff") leaves = all + (LEAVES_AT - x.from) / x.quick
            if (x.track == "land") lands = all + LANDS_AT / x.quick
            if (i < take) past += (end(x) - x.from) / x.quick else if (i == take) past += (at - x.from) / x.quick
            all += (end(x) - x.from) / x.quick
        }
        return ((past - leaves) / (lands - leaves).coerceAtLeast(1f)).coerceIn(0f, 1f)
    }

    // ------------------------------------------------------------------------------------------- from one movement to another

    private fun go(to: Line, what: List<Take>) {
        what.firstOrNull()?.let { ready(it.track) }
        val start = { line = to; takes = what; take = 0; at = what.firstOrNull()?.from?.toFloat() ?: 0f }
        if (pose.straight || takes.isEmpty() && leaving < 0f) { leaving = -1f; next = null; start(); return }
        // he comes back to standing first, from wherever he is, the further the longer
        left.set(pose); leaving = 0f; takes = emptyList(); line = to; next = start
        leaveMs = (LEAVE_MS * (0.75f + 0.12f * maxOf(left.near, left.far))) * if (act == Act.SOFT) 1.3f else 1f
    }

    private fun end(x: Take): Int = if (x.to == LAST) (pack?.frames(x.track) ?: 1) - 1 else x.to

    /** One step of the film; true while it moves. */
    private fun roll(dt: Float): Boolean {
        if (leaving >= 0f) {
            leaving += dt
            if (leaving < leaveMs) { film.fade(left, 1f - HudhudFigure.smooth(leaving / leaveMs)); return true }
            leaving = -1f; film.set(NOTHING)
            next?.let { next = null; it() }
        }
        val p = pack
        if (takes.isEmpty() || p == null) { film.set(NOTHING); return false }
        val x = takes[take]
        if (take + 1 < takes.size) ready(takes[take + 1].track)
        if (!ready(x.track)) {
            film.set(NOTHING)
            waited += dt
            // the phone could not read them: he lets it be
            if (waited > GIVES_UP_MS) { waited = 0f; takes = emptyList(); line = Line.NONE }
            return true
        }
        waited = 0f
        at += dt * FPS / 1000f * x.quick
        val last = end(x)
        if (at >= last) {
            if (x.loops) { val round = (last - x.turnFrom).coerceAtLeast(1); at = x.turnFrom + (at - x.turnFrom) % round }
            else if (take < takes.size - 1) { at = takes[++take].from + (at - last).coerceAtMost(1f) }
            else { takes = emptyList(); line = Line.NONE; film.set(NOTHING); return true }
        }
        p.pose(takes[take].track, at, film)
        return true
    }

    /** [ms] have passed. The answer: 0 draw the next frame; more: nothing moves for so many milliseconds; [STILL]: nothing moves until something happens. */
    fun step(ms: Float): Float {
        val dt = ms.coerceIn(0f, MAX_STEP_MS)
        t += dt; quietSince += dt; beakT += dt
        val asleep = doing == Doing.REST && quietSince >= STILL_AFTER_MS
        if (doing == Doing.THINK) thinkT += dt
        val was = film.head; val wasWay = film.headWay
        val lean = film.lean; val turned = film.nod; val dip = film.dip; val tail = film.tail
        var moving = roll(dt)
        val air = flight
        if (air >= 0f) {
            // before he leaves and as he lands he bends his knees, he does not sit down on his feet (1 Jan 2027, the owner, BC-3958)
            if (film.dip > 0f) film.dip *= CROUCH
            HudhudFlight.hold(film, air, act != Act.ARRIVE)
        }
        // a head that has no open beak (reading, counting, wondering) comes up before he speaks: the words come out of a beak that moves (BC-3951)
        if (doing == Doing.SPEAK && film.headWay > 0f && !speaks(film.head)) film.headWay = 0f
        // the crest rises and falls, it never snaps: between two movements too
        if (film.headWay > 0f && (film.head == was || wasWay < 0.02f)) film.headWay = film.headWay.coerceIn(wasWay - HEAD_PER_MS * dt, wasWay + HEAD_PER_MS * dt).coerceIn(0f, 1f)
        else if (film.headWay == 0f && wasWay > HEAD_PER_MS * dt) { film.head = was; film.headWay = wasWay - HEAD_PER_MS * dt; moving = true }
        // where one movement follows another the body goes over, it does not start
        film.lean = near(film.lean, lean, 0.12f * dt); film.nod = near(film.nod, turned, 0.12f * dt); film.dip = near(film.dip, dip, 0.45f * dt); film.tail = near(film.tail, tail, 0.2f * dt)
        phrases(dt)
        want.fill(0f)
        when (doing) {
            Doing.LISTEN -> want[LEAN] = 2f * level
            Doing.SPEAK -> want[NOD] = nod
            else -> if (glanceT >= 0f) want[NOD] = glanceTo
        }
        if (act == Act.NOD && line == Line.ACT) want[NOD] += 5f * abs(sin(PI.toFloat() * at / 14f))
        for (i in 0 until SPRINGS) if (spring(i, dt / 1000f)) moving = true
        if (blinkT < 0f && t >= blinkAt && !asleep) blinkT = 0f
        if (blinkT >= 0f) { blinkT += dt; moving = true; if (blinkT > BLINK_MS) { blinkT = -1f; blinkAt = t + if (!twice && chance() < 0.18f) { twice = true; 140f } else { twice = false; 2_200f + 4_200f * chance() } } }
        if (doing == Doing.REST && takes.isEmpty() && leaving < 0f) {
            if (glanceT < 0f && t >= glanceAt && !asleep) { glanceT = 0f; glanceTo = (if (glanceTo > 0f) -1f else 1f) * (2f + 2f * chance()) }
            if (glanceT >= 0f) { glanceT += dt; if (glanceT > GLANCE_MS) { glanceT = -1f; glanceAt = t + 6_000f + 6_000f * chance() } }
        }
        compose()
        if (doing != Doing.REST || moving || glanceT >= 0f) return 0f
        if (asleep) return if (breathing()) 0f else STILL
        if (breathing()) return 0f
        return minOf(HudhudMotion.REST_EVERY_MS - quietSince % HudhudMotion.REST_EVERY_MS, blinkAt - t, glanceAt - t).coerceAtLeast(1f)
    }

    /** At once as he ends up, for a phone with its animations off: nothing moves, but he still looks what he means. */
    fun settle() {
        blinkT = -1f; glanceT = -1f; phrase = false; leaving = -1f; next = null
        want.fill(0f); pos.fill(0f); speed.fill(0f); voice = 0f; beak = 0
        takes = emptyList(); line = Line.NONE
        val meant = when (doing) { Doing.LISTEN -> LOOK_LISTEN; Doing.THINK -> LOOKS.getValue(THOUGHTS.getValue(thought)[0][0].track); else -> MEANT[act] }
        film.set(NOTHING)
        if (meant != null && ready(meant.first)) pack?.pose(meant.first, meant.second.toFloat(), film)
        compose(); pose.breath = 0f; pose.lid = 0f; pose.beak = 0; pose.rise = 0f
    }

    private fun speaks(head: Int): Boolean { val p = pack ?: return true; return head == 0 || p.piece("h" + p.heads[head.coerceIn(0, p.heads.size - 1)] + "1000_2") != null }

    private fun near(to: Float, from: Float, most: Float) = to.coerceIn(from - most, from + most)

    private fun breathing(): Boolean = quietSince % HudhudMotion.REST_EVERY_MS < HudhudMotion.BREATH_MS && quietSince < STILL_AFTER_MS + HudhudMotion.BREATH_MS

    /** A new phrase begins with the first sound after a silence: a small nod, and now and then the wing held out. */
    private fun phrases(dt: Float) {
        wingsRest = if (takes.isEmpty() && leaving < 0f) wingsRest + dt else 0f
        if (doing != Doing.SPEAK) return
        if (voice < 0.08f) hush += dt else { if (hush > PHRASE_GAP_MS) phrase = true; hush = 0f }
        if (phrase && takes.isEmpty() && leaving < 0f) {
            phrase = false
            nod = (if (nod > 0f) -1f else 1f) * (1.2f + 1.6f * chance())
            if (wingsRest >= WINGS_REST_MS && act !in QUIET_WING) go(Line.TALK, TALKING)
        }
    }

    private fun compose() {
        val o = pose
        o.set(film)
        o.nod += pos[NOD]; o.lean += pos[LEAN]
        val every = if (doing == Doing.SPEAK) HudhudMotion.SPEAK_EVERY_MS else HudhudMotion.REST_EVERY_MS
        if (takes.isEmpty()) o.breath += if (quietSince < STILL_AFTER_MS + HudhudMotion.BREATH_MS) 3f * HudhudMotion.breath(quietSince.toLong(), every) else 0f
        val shut = if (blinkT < 0f) 0f else if (blinkT < 50f) blinkT / 50f else if (blinkT < 110f) 1f else (1f - (blinkT - 110f) / (BLINK_MS - 110f)).coerceIn(0f, 1f)
        o.lid = maxOf(o.lid, shut)
        // three beaks, one at a time; never quicker than an eye can follow
        val open = if (voice > (if (beak == 2) 0.42f else 0.52f)) 2 else if (voice > (if (beak >= 1) 0.08f else 0.14f)) 1 else 0
        if (open != beak && (beakT >= BEAK_MS || voice == 0f)) { beak = if (abs(open - beak) > 1) 1 else open; beakT = 0f }
        // the film's own talk is not his voice: only his laugh keeps its open beak
        o.beak = if (beak > 0) beak else if (film.beak > 0 && track == "glad") film.beak else 0
    }

    /** A damped spring worked out exactly, so a slow phone's long step is as safe as a short one. True while it still moves. */
    private fun spring(i: Int, dt: Float): Boolean {
        val w = 2f * PI.toFloat() * QUICK[i]
        val z = DAMP[i]
        val x0 = pos[i] - want[i]
        val v0 = speed[i]
        if (abs(x0) < 0.04f && abs(v0) < 0.16f) { pos[i] = want[i]; speed[i] = 0f; return false }
        val e = exp(-z * w * dt)
        val wd = w * sqrt(1f - z * z)
        val c = (v0 + z * w * x0) / wd
        val co = cos(wd * dt); val si = sin(wd * dt)
        pos[i] = want[i] + e * (x0 * co + c * si)
        speed[i] = e * ((c * wd - z * w * x0) * co - (x0 * wd + z * w * c) * si)
        return true
    }

    private fun chance(): Float { seed = seed * 1_103_515_245 + 12_345; return ((seed ushr 16) and 0x7fff) / 32_768f }

    companion object {
        const val STILL = -1f
        const val STILL_AFTER_MS = HudhudMotion.STILL_AFTER_MS.toFloat()
        const val MAX_STEP_MS = 100f
        /** The highest he leaves his ground in a movement of his own, in the drawing's px. */
        const val MAX_RISE = 60f
        const val BLINK_MS = 190f
        const val GLANCE_MS = 1_500f
        const val PHRASE_GAP_MS = 150f
        const val BEAK_MS = 55f
        const val FPS = 24f
        private const val HEAD_PER_MS = 0.009f
        private const val GIVES_UP_MS = 4_000f
        /** Back to standing from a small movement. */
        const val LEAVE_MS = 320f
        /** Both wings at his sides at least so long between two gestures. */
        const val WINGS_REST_MS = 2_600f
        private const val LAST = -1

        private const val NOD = 0; private const val LEAN = 1
        private const val SPRINGS = 2
        private val QUICK = floatArrayOf(2.2f, 1.8f)
        private val DAMP = floatArrayOf(0.8f, 0.9f)
        private val NOTHING = HudhudFigure.Pose()

        private val FLIGHTS = setOf(Act.FLY, Act.CROSS, Act.ARRIVE)
        /** The frame of "takeoff" in which his feet leave the ground, and of "land" in which they are on it. */
        private const val LEAVES_AT = 19f
        private const val LANDS_AT = 2f
        /** So much of the film's crouch he takes in a flight. */
        private const val CROUCH = 0.5f

        private val QUIET_WING = setOf(Act.ASK, Act.NOTE, Act.SORRY, Act.SOFT, Act.WARN, Act.DUE, Act.DOWN, Act.SALAAM)

        private fun held(track: String, from: Int, to: Int) = listOf(Take(track, 0, to, loops = true, turnFrom = from))
        private fun all(vararg t: Take) = listOf(*t)

        /** Wing at the ear, looking at the owner, for as long as he listens. */
        internal val LISTENING = held("listen", 30, 58)
        internal val TALKING = all(Take("tell"))
        private val LOOK_LISTEN = "listen" to 45

        /** The film's movements for each act. */
        internal val SCRIPTS: Map<Act, List<Take>> = mapOf(
            Act.LEDGER to all(Take("read", quick = 1.6f), Take("tell")),
            Act.UP to all(Take("tell")),
            Act.DOWN to all(Take("soft")),
            Act.DUE to all(Take("think", quick = 1.4f), Take("warn")),
            Act.STOCK to all(Take("warn"), Take("tell")),
            Act.CASH to all(Take("count"), Take("tell")),
            Act.NOTE to all(Take("read", quick = 1.4f), Take("tell")),
            Act.SHOW to all(Take("tell")),
            Act.ASK to all(Take("puzzled")),
            Act.SORRY to all(Take("puzzled"), Take("soft")),
            Act.JOY to all(Take("glad")),
            Act.WARN to all(Take("warn")),
            Act.SOFT to all(Take("soft")),
            Act.SALAAM to all(Take("salaam")),
            Act.JOKE to all(Take("glad")),
            Act.BYE to all(Take("bye")),
            Act.TAP to all(Take("tell", quick = 1.3f)),
            // 22 frames up, 72 beating, 22 down; where he is meanwhile follows from [flight]
            Act.FLY to all(Take("takeoff"), Take("fly"), Take("fly", 0, 21), Take("land")),
            Act.CROSS to all(Take("takeoff", 2, 21, quick = 1.7f), Take("fly", 0, 42, quick = 1.25f), Take("land", quick = 1.2f)),
            Act.ARRIVE to all(Take("fly", 0, 42, quick = 1.25f), Take("land", quick = 1.2f)),
            Act.GREET to all(Take("glad"), Take("salaam")),
            Act.TICKLE to all(Take("glad", quick = 1.25f)),
            Act.DANCE to all(Take("glad"), Take("bye")),
            Act.HOP to all(Take("glad", quick = 1.15f)),
            Act.SIT to held("sit", 34, 62),
            Act.NOD to all(Take("stand", 0, 42))
        )
        /** What he looks like for each act with the animations off: a movement and the frame of it. */
        internal val MEANT: Map<Act, Pair<String, Int>> = mapOf(
            Act.LEDGER to ("tell" to 30), Act.UP to ("tell" to 30), Act.DOWN to ("soft" to 40), Act.DUE to ("warn" to 30), Act.STOCK to ("warn" to 30), Act.CASH to ("tell" to 30), Act.NOTE to ("tell" to 30),
            Act.SHOW to ("tell" to 30), Act.ASK to ("puzzled" to 30), Act.SORRY to ("puzzled" to 30), Act.JOY to ("glad" to 36), Act.WARN to ("warn" to 30), Act.SOFT to ("soft" to 40),
            Act.SALAAM to ("salaam" to 34), Act.GREET to ("salaam" to 34), Act.JOKE to ("glad" to 36), Act.BYE to ("bye" to 30), Act.SIT to ("sit" to 45)
        )
        private val LOOKS: Map<String, Pair<String, Int>> = mapOf("think" to ("think" to 30), "read" to ("read" to 30), "count" to ("count" to 40), "puzzled" to ("puzzled" to 30), "warn" to ("warn" to 30), "tell" to ("tell" to 30), "stand" to ("stand" to 0))

        private val THINKS = held("think", 16, 56)
        private val READS = held("read", 15, 55)
        private val COUNTS = held("count", 18, 64)
        private val WONDERS = held("puzzled", 14, 48)
        /** Each kind of thought, and the ways of it. */
        internal val THOUGHTS: Map<Thought, List<List<Take>>> = mapOf(
            Thought.ANY to listOf(THINKS, READS),
            Thought.READ to listOf(READS, listOf(Take("count", quick = 1.2f)) + READS),
            Thought.ADD to listOf(COUNTS, listOf(Take("read", quick = 1.6f)) + COUNTS),
            Thought.DAY to listOf(THINKS, listOf(Take("count", quick = 1.2f)) + THINKS),
            Thought.SHELF to listOf(READS, listOf(Take("read", quick = 1.4f)) + COUNTS),
            Thought.PONDER to listOf(THINKS, listOf(Take("think", quick = 1.2f)) + WONDERS),
            Thought.PUZZLED to listOf(WONDERS, listOf(Take("puzzled", quick = 1.2f)) + THINKS)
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
