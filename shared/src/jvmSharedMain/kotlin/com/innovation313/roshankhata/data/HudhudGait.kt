package com.innovation313.roshankhata.data

import kotlin.math.abs

/**
 * How Hudhud walks (28 Dec 2026, the owner: he looks where he is going and both legs take turns; 31 Dec: the approved film's walk). He turns to the
 * side, walks, and turns back; every picture is the whole bird, so while he walks nothing else of him is drawn. A foot on the ground stays
 * where it is put: the way he goes on is the film's own ([HudhudPack.walkX]). Pure arithmetic in his own 512 units.
 */
object HudhudGait {
    const val FPS = 24f
    /** The most he goes to one side. */
    const val MOST = 180f
    /** His rest at the far end. */
    const val PAUSE_MS = 500f
    /** The first frame of a round, and the frame of a round his last steps follow on. */
    private const val ROUND = 10
    private const val LEAVES = 28

    /** Him on the walk: which picture, how far from his place, which way he faces. */
    class Pose(@JvmField val picture: String, @JvmField val x: Float, @JvmField val heading: Int)

    /** One way: every picture of it and how far he has come at it. */
    class Way internal constructor(val pictures: List<String>, internal val gone: FloatArray) {
        val ms: Float get() = (pictures.size - 1) * 1000f / FPS
    }

    private fun name(kind: String, i: Int) = kind + i.toString().padStart(2, '0')

    /** The way over [reach] units (no more than [most]): as many rounds as come nearest, and the rest made good over the whole of it. */
    fun way(pack: HudhudPack, reach: Float, most: Float = MOST): Way {
        val far = minOf(abs(reach), most)
        val x = pack.walkX; val n = pack.stepFrames
        val round = x[n] - x[ROUND]
        val least = x[LEAVES] + (x[x.size - 1] - x[n])
        val rounds = ((far - least) / round + 0.5f).toInt().coerceAtLeast(0)
        val names = ArrayList<String>(); val gone = ArrayList<Float>()
        fun put(picture: String, at: Float) { names += picture; gone += at }
        for (i in 0 until pack.turnFrames) put(name("wTurn", i), 0f)
        for (i in 0 until pack.joinFrames) put(name("wJoin", i), 0f)
        var base = 0f
        for (i in 0 until ROUND) put(name("wStep", i), x[i])
        repeat(rounds) { for (i in ROUND until n) put(name("wStep", i), base + x[i]); base += round }
        for (i in ROUND until LEAVES) put(name("wStep", i), base + x[i])
        base += x[LEAVES]
        for (i in 0 until x.size - 1 - n) put(name("wEnd", i), base + x[n + 1 + i] - x[n + 1])
        val whole = gone.last().coerceAtLeast(1f)
        for (i in pack.joinFrames - 1 downTo 0) put(name("wJoin", i), whole)
        for (i in pack.turnFrames - 1 downTo 0) put(name("wTurn", i), whole)
        return Way(names, FloatArray(gone.size) { gone[it] / whole * far })
    }

    /** [ms] into [way], going right ([heading] 1) or left (-1), from [from] units off his place. */
    fun at(way: Way, ms: Float, heading: Int, from: Float = 0f): Pose {
        val f = (ms * FPS / 1000f).coerceIn(0f, way.pictures.size - 1f)
        val i = f.toInt(); val j = (i + 1).coerceAtMost(way.pictures.size - 1)
        return Pose(way.pictures[i], from + heading * (way.gone[i] + (way.gone[j] - way.gone[i]) * (f - i)), heading)
    }

    /** The pictures he needs in the next moments of a walk there and back, the one he needs now first. */
    fun soon(way: Way, ms: Float, many: Int = 8): List<String> {
        val n = way.pictures.size
        val i = ((if (ms < way.ms + PAUSE_MS) ms else ms - way.ms - PAUSE_MS) * FPS / 1000f).toInt().coerceIn(0, n - 1)
        return List(many) { k -> way.pictures[if (i + k < n) i + k else if (ms < way.ms) (i + k - n) % n else n - 1] }.distinct()
    }

    /** How long there and back takes. */
    fun whole(way: Way): Float = 2f * way.ms + PAUSE_MS

    /** There and back: a rest at the far end, and home facing the way he goes. */
    fun there(way: Way, ms: Float, heading: Int): Pose {
        val end = way.gone.last()
        return if (ms < way.ms + PAUSE_MS) at(way, ms, heading) else at(way, ms - way.ms - PAUSE_MS, -heading, heading * end)
    }
}
