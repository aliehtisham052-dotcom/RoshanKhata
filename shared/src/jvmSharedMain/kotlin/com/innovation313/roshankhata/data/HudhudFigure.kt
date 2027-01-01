package com.innovation313.roshankhata.data

import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hudhud's body (31 Dec 2026, the owner's approved film): one pack, assets/hudhud/bird.pack, holds every piece of him and every movement of the
 * film, made by scripts/bird/export_pack.py. The phone and the computer read the same pack and draw what [HudhudFigure] says, so he is the
 * same bird on both. A piece is a webp picture with its place in the 512 x 512 drawing; a movement is 24 poses a second.
 */
class HudhudPack private constructor(
    private val bytes: ByteArray,
    private val pieces: Map<String, Piece>,
    private val steps: Map<String, Steps>,
    /** The heads, in the order a movement numbers them; the first is the straight one. */
    val heads: List<String>,
    val turnFrames: Int, val joinFrames: Int, val stepFrames: Int,
    /** How far he has come at each frame of one round of the walk; the last is a whole round. */
    val walkX: FloatArray,
    private val tracks: Map<String, FloatArray>
) {
    class Piece internal constructor(val name: String, val x: Float, val y: Float, val w: Float, val h: Float, internal val at: Int, internal val size: Int)

    /** The steps a wing is drawn in, and how far it has turned about its shoulder at each. */
    class Steps internal constructor(internal val u: FloatArray, internal val turn: FloatArray, internal val names: Array<String>) {
        fun nearest(v: Float): Int { var best = 0; for (i in u.indices) if (abs(u[i] - v) < abs(u[best] - v)) best = i; return best }
        /** What is left between the step that is drawn and the place the wing should be, in degrees. */
        fun rest(v: Float, i: Int): Float {
            val j = if (v > u[i]) (i + 1).coerceAtMost(u.size - 1) else (i - 1).coerceAtLeast(0)
            if (j == i || u[j] == u[i]) return 0f
            return ((v - u[i]) / (u[j] - u[i]) * (turn[j] - turn[i])).coerceIn(-14f, 14f)
        }
    }

    val names: Collection<String> get() = pieces.keys
    fun piece(name: String): Piece? = pieces[name]
    fun steps(chain: String): Steps? = steps[chain]
    /** The webp of a piece. */
    fun picture(p: Piece): ByteArray = bytes.copyOfRange(p.at, p.at + p.size)
    fun frames(track: String): Int = (tracks[track]?.size ?: 0) / FIELDS

    /** The movement [track] at frame [at] (between two frames, between the two poses) into [out]. */
    fun pose(track: String, at: Float, out: HudhudFigure.Pose) {
        val t = tracks[track] ?: return
        val n = t.size / FIELDS
        val i = at.toInt().coerceIn(0, n - 1)
        val j = (i + 1).coerceAtMost(n - 1)
        val f = (at - i).coerceIn(0f, 1f)
        val a = i * FIELDS; val b = j * FIELDS
        fun mix(k: Int) = t[a + k] + (t[b + k] - t[a + k]) * f
        // a wing or a head that changes its way between two frames is the one or the other, never half of each
        val side = if (f < 0.5f) a else b
        fun part(kind: Int, k: Int) = if (t[a + kind] == t[b + kind]) mix(k) else t[side + k]
        out.nearChain = t[side].toInt(); out.near = part(0, 1)
        out.farChain = t[side + 2].toInt(); out.far = part(2, 3)
        out.head = if (t[a + 4] == 0f) t[b + 4].toInt() else t[a + 4].toInt()
        out.headWay = if (t[a + 4] == t[b + 4] || t[a + 4] == 0f || t[b + 4] == 0f) mix(5) else t[side + 5]
        out.beak = if (t[side + 6] >= 1.5f) 2 else if (t[side + 6] >= 0.5f) 1 else 0
        out.lid = mix(7); out.lean = mix(8); out.nod = mix(9); out.dip = mix(10); out.tail = mix(11); out.breath = mix(12); out.rise = mix(13); out.legs = mix(14); out.tuck = mix(15)
    }

    companion object {
        const val FILE = "hudhud/bird.pack"
        internal const val FIELDS = 16
        private val COARSE = setOf(8, 9, 10, 11, 13, 14)

        fun read(from: InputStream): HudhudPack {
            val all = from.readBytes()
            val d = DataInputStream(all.inputStream())
            val mark = ByteArray(4).also { d.readFully(it) }
            require(String(mark, Charsets.US_ASCII) == "HUDP" && d.readUnsignedShort() == 1) { "not his pack" }
            fun text(): String = ByteArray(d.readUnsignedByte()).also { d.readFully(it) }.toString(Charsets.US_ASCII)
            class Raw(val n: String, val x: Float, val y: Float, val w: Float, val h: Float, val size: Int)
            val raw = List(d.readUnsignedShort()) { Raw(text(), d.readFloat(), d.readFloat(), d.readFloat(), d.readFloat(), d.readInt()) }
            val steps = HashMap<String, Steps>()
            repeat(d.readUnsignedShort()) {
                val name = text(); val n = d.readUnsignedShort()
                val u = FloatArray(n); val a = FloatArray(n)
                for (i in 0 until n) { u[i] = d.readFloat(); a[i] = d.readFloat() }
                steps[name] = Steps(u, a, Array(n) { name + (u[it] * 1000f + 0.5f).toInt().toString().padStart(4, '0') })
            }
            val heads = List(d.readUnsignedShort()) { text() }
            val turn = d.readUnsignedShort(); val join = d.readUnsignedShort(); val step = d.readUnsignedShort()
            val x = FloatArray(d.readUnsignedShort()) { d.readFloat() }
            val tracks = HashMap<String, FloatArray>()
            repeat(d.readUnsignedShort()) {
                val name = text(); val n = d.readUnsignedShort(); val k = d.readUnsignedByte()
                require(k == FIELDS)
                tracks[name] = FloatArray(n * k) { d.readShort() / if (it % k in COARSE) 100f else 1000f }
                // the numbers of the wings and the head are whole ones
                for (i in 0 until n) for (c in intArrayOf(0, 2, 4)) tracks.getValue(name)[i * k + c] = (tracks.getValue(name)[i * k + c] + 0.5f).toInt().toFloat()
            }
            var at = all.size - d.available()
            val pieces = LinkedHashMap<String, Piece>()
            for (r in raw) { pieces[r.n] = Piece(r.n, r.x, r.y, r.w, r.h, at, r.size); at += r.size }
            require(at == all.size) { "his pack is cut short" }
            return HudhudPack(all, pieces, steps, heads, turn, join, step, x, tracks)
        }
    }
}

/**
 * Where every piece of him is drawn for a pose. Never two of him: one far wing, one head, one body, one near wing, two legs. The sleeve of the coat
 * lies over the arm, the wing's root stays at the shoulder, and a leg reaches from the thigh to the ankle however low he sits. Pure arithmetic.
 */
class HudhudFigure(val pack: HudhudPack) {

    /** All of him at a moment, in the film's own terms. A wing: which way it opens ([CHAINS]) and how far. */
    class Pose {
        @JvmField var nearChain = 0
        @JvmField var near = 0f
        @JvmField var farChain = 0
        @JvmField var far = 0f
        /** Which head he is going to, and how much of the way (0: the straight one). */
        @JvmField var head = 0
        @JvmField var headWay = 0f
        /** 0 shut, 1 half open, 2 open. */
        @JvmField var beak = 0
        @JvmField var lid = 0f
        @JvmField var lean = 0f
        @JvmField var nod = 0f
        /** How far his body is let down on bent legs. */
        @JvmField var dip = 0f
        @JvmField var tail = 0f
        @JvmField var breath = 0f
        /** How high he is in a hop. */
        @JvmField var rise = 0f
        @JvmField var legs = 0f
        /** 1: in the air, both legs held back. */
        @JvmField var tuck = 0f

        fun set(o: Pose) {
            nearChain = o.nearChain; near = o.near; farChain = o.farChain; far = o.far; head = o.head; headWay = o.headWay; beak = o.beak; lid = o.lid
            lean = o.lean; nod = o.nod; dip = o.dip; tail = o.tail; breath = o.breath; rise = o.rise; legs = o.legs; tuck = o.tuck
        }

        /** [from], [left] of it still there (1 all, 0 standing straight). */
        fun fade(from: Pose, left: Float) {
            set(from)
            near = from.near * left; far = from.far * left; headWay = from.headWay * left; beak = 0; lid = from.lid * left; lean = from.lean * left; nod = from.nod * left
            dip = from.dip * left; tail = from.tail * left; breath = from.breath * left; rise = from.rise * left; legs = from.legs * left; tuck = from.tuck * left
        }

        val straight: Boolean get() = near < 0.02f && far < 0.02f && headWay < 0.02f && abs(dip) < 0.4f && abs(lean) < 0.4f && abs(rise) < 0.4f && tuck < 0.02f
    }

    /** One piece to be drawn: its picture, how clearly, and the corners of its mesh ([COLS] by [ROWS] cells), x and y, row by row. */
    class Part { @JvmField var name = ""; @JvmField var alpha = 1f; @JvmField val corners = FloatArray(CORNERS * 2) }

    private val parts = Array(9) { Part() }
    private var used = 0
    private var ox = 0f
    private var oy = 0f

    val count: Int get() = used
    operator fun get(i: Int): Part = parts[i]

    /** Works out the parts of [p], from the back to the front. */
    fun lay(p: Pose) {
        used = 0
        legs(p)
        wing(p, false)
        val head = head(p)
        put(head) { x, y -> body(x, y, p, HEAD) }
        val up = p.nearChain <= LISTENS && p.near >= SLEEVE
        put(if (up) "bodyUp" else "body") { x, y -> body(x, y, p, COAT) }
        // the beak hangs in front of the collar
        if (pack.piece("$head+") != null) put("$head+") { x, y -> body(x, y, p, HEAD) }
        if (p.lid > 0.02f && p.headWay < 0.06f) { put("eye") { x, y -> body(x, y, p, HEAD) }; parts[used - 1].alpha = p.lid.coerceAtMost(1f) }
        wing(p, true)
        when {
            p.nearChain == BOWS || p.nearChain == COUNTS -> Unit
            !up -> put("edge") { x, y -> body(x, y, p, COAT) }
            p.near < OPEN -> put("strap") { x, y -> body(x, y, p, COAT) }
            else -> put("hole") { x, y -> body(x, y, p, COAT) }
        }
    }

    private fun head(p: Pose): String {
        val eighth = (p.headWay * 8f + 0.5f).toInt().coerceIn(0, 8)
        if (eighth == 0 || p.head == 0) return SPEAKS[p.beak.coerceIn(0, 2)]
        val name = "h" + pack.heads[p.head.coerceIn(0, pack.heads.size - 1)] + (eighth * 125).toString().padStart(4, '0')
        if (eighth == 8 && p.beak > 0) { val open = name + "_" + p.beak; if (pack.piece(open) != null) return open }
        return name
    }

    private fun wing(p: Pose, near: Boolean) {
        val side = if (near) 'n' else 'f'
        var chain = CHAINS[(if (near) p.nearChain else p.farChain).coerceIn(0, CHAINS.length - 1)]
        val u = if (near) p.near else p.far
        // both begin as the plain way of opening does; a small part of a bow is drawn as standing
        if (chain == 'L' && u < 3.1f || chain == 'W' && u < 2.1f || (chain == 'S' || chain == 'C') && u < 0.0625f) chain = 'O'
        val steps = pack.steps("$side$chain") ?: return
        val v = if (chain == 'O' && (p.nearChain == BOWS || p.nearChain == COUNTS) && near) 0f else u
        val i = steps.nearest(v)
        val rest = if (chain == 'S' || chain == 'C') 0f else steps.rest(v, i)
        val sx = if (near) NEAR_X else FAR_X
        // in the air the wings stay level though his body leans
        val level = if (p.tuck > 0f) -p.lean * p.tuck else 0f
        // at his ear it is folded nearer to him: whole, it stood as high as his crest and looked like a salaam (31 Dec 2026, the owner, BC-3949)
        val s = if (chain == 'L') 1f - EAR_FOLD * smooth((v - 3.2f) / 1.4f) else 1f
        put(steps.names[i]) { x, y -> turn(sx + (x - sx) * s, SHOULDER_Y + (y - SHOULDER_Y) * s, sx, SHOULDER_Y, rest + level); body(ox, oy, p, WING) }
    }

    private inline fun put(name: String, place: (Float, Float) -> Unit) {
        val piece = pack.piece(name) ?: return
        val out = parts[used++]
        out.name = name; out.alpha = 1f
        var n = 0
        for (r in 0..ROWS) for (c in 0..COLS) {
            place(piece.x + piece.w * c / COLS, piece.y + piece.h * r / ROWS)
            out.corners[n++] = ox; out.corners[n++] = oy
        }
    }

    /** A point of the body, a wing or the head ([what]): the nod, the tail, the knee of the far leg, the breath, the lean, the dip and the hop. */
    private fun body(x: Float, y: Float, p: Pose, what: Int) {
        ox = x; oy = y
        if (what == HEAD && p.nod != 0f) turn(ox, oy, 292f * K, 292f * K, p.nod * smooth((296f * K - y) / (62f * K)))
        if (what == COAT) {
            if (p.tail != 0f && y > 405f * K) turn(ox, oy, 236f * K, 446f * K, p.tail * ((236f * K - x) / (60f * K)).coerceIn(0f, 1f))
            val knee = knee(p)
            if (knee > 0.05f) ox += knee * ((y - 442f * K) / (38f * K)).coerceIn(0f, 1f) * ((x - 262f * K) / (14f * K)).coerceIn(0f, 1f)
        }
        oy -= 0.9f * K * p.breath * ((440f * K - y) / (160f * K)).coerceIn(0f, 1f)
        if (p.lean != 0f) turn(ox, oy, 268f * K, 470f * K, p.lean)
        oy += p.dip - p.rise
    }

    private fun knee(p: Pose): Float = if (p.tuck > 0f) 0f else (p.dip.coerceAtLeast(0f) / (40f * K)).coerceAtMost(1f) * KNEE

    private fun legs(p: Pose) {
        if (p.tuck > 0.01f) {
            val e = smooth(p.tuck * 1.15f)
            // both hang side by side and trail by the same angle
            put("legAir" + ((e * 6f + 0.5f).toInt() * 2).toString().padStart(2, '0')) { x, y -> hang(x, y, 289f * K, p) }
            put("legNearAir") { x, y -> hang(x, y, 250f * K, p) }
        } else {
            put("legFar") { x, y -> bend(x, y, 289f * K, 481f * K, 301f * K, 521f * K, 288f * K, true, p) }
            put("legNear") { x, y -> bend(x, y, 250f * K, 481f * K, 249f * K, 519f * K, 250f * K, false, p) }
        }
    }

    private fun hang(x: Float, y: Float, hip: Float, p: Pose) {
        val k = minOf(1f, p.tuck * 2f)
        turn(hip, 480f * K, 268f * K, 470f * K, p.lean)
        // it begins inside the thigh, as far back as it leans: a light gap stood between the two in the air (BC-3958)
        val hx = hip + (ox - hip) * k; val hy = 480f * K
        val z = 1f - 0.1f * p.tuck
        turn(hx + (x - hip) * z, hy + (y - 480f * K) * z - IN_THIGH * k, hx, hy, p.legs)
        oy += p.dip - p.rise
    }

    /** From the thigh ([tx], [ty]), wherever it has gone, to the ankle ([ax], [ay]); the foot itself does not stir on the ground. */
    private fun bend(x: Float, y: Float, tx: Float, ty: Float, ax: Float, ay: Float, hip: Float, far: Boolean, p: Pose) {
        val air = (abs(p.legs) / 5f).coerceAtMost(1f)
        val dip = p.dip * (1f - air)
        turn(tx, ty, 268f * K, 470f * K, p.lean)
        // stretched, the leg still begins inside the thigh: a light line stood between the two (BC-3958)
        val hx = ox + (if (far) knee(p) else 0f); val hy = oy + dip - (abs(p.lean) * 1.2f - dip).coerceIn(0f, 5f * K)
        val long = (ay - hy).coerceAtLeast(3f * K)
        val t = (y - ty) / (ay - ty)
        val nx: Float; val ny: Float
        if (t >= 1f) { nx = x; ny = y }
        else {
            // above the thigh's end there is nothing to see of it
            val s = t.coerceAtLeast(-0.12f)
            nx = x + (hx - tx) * (1f - s.coerceAtLeast(0f)); ny = ay - long + s * long
        }
        if (p.legs != 0f) turn(nx, ny, hip, 480f * K, p.legs) else { ox = nx; oy = ny }
        oy += p.dip * air - p.rise
    }

    private fun turn(x: Float, y: Float, cx: Float, cy: Float, degrees: Float) {
        if (degrees == 0f) { ox = x; oy = y; return }
        val a = degrees * PI.toFloat() / 180f
        val c = cos(a); val s = sin(a)
        ox = cx + (x - cx) * c - (y - cy) * s
        oy = cy + (x - cx) * s + (y - cy) * c
    }

    companion object {
        const val SIDE = 512
        const val COLS = 5
        const val ROWS = 12
        const val CORNERS = (COLS + 1) * (ROWS + 1)
        /** The ways a wing opens: out and up, to the ear, over the chest, counting, held out to show. */
        const val CHAINS = "OLSCW"
        private const val COAT = 0
        private const val WING = 1
        private const val HEAD = 2
        internal const val LISTENS = 1
        internal const val BOWS = 2
        internal const val COUNTS = 3
        /** The film was made on a drawing of 560. */
        internal const val K = 512f / 560f
        private const val KNEE = 12f * K
        private const val IN_THIGH = 9f * K
        private const val NEAR_X = 250f * K
        private const val FAR_X = 341f * K
        private const val SHOULDER_Y = 336f * K
        private const val SLEEVE = 0.14f
        /** How much smaller his wing is at his ear than held out. */
        private const val EAR_FOLD = 0.15f
        private const val OPEN = 1.45f
        private val SPEAKS = arrayOf("hSTAND0000", "hSTAND0000_1", "hSTAND0000_2")
        /** Where his feet stand in the drawing: the middle of them, and the ground. */
        const val FEET_X = 282f * K
        const val GROUND = 534f * K

        /** The pieces he stands with: these are read first, and he is there. */
        val FIRST: List<String> = listOf("legFar", "legNear", "fO0000", "hSTAND0000", "hSTAND0000+", "body", "nO0000", "edge", "eye", "hSTAND0000_1", "hSTAND0000_1+", "hSTAND0000_2", "hSTAND0000_2+")

        /** Every piece the movement [track] can need, on its way out to it and back to standing too. */
        fun needs(pack: HudhudPack, track: String): Set<String> {
            val all = LinkedHashSet(FIRST)
            val p = Pose()
            val near = FloatArray(CHAINS.length) { -1f }; val far = FloatArray(CHAINS.length) { -1f }
            var air = false
            for (i in 0 until pack.frames(track)) {
                pack.pose(track, i.toFloat(), p)
                near[p.nearChain] = maxOf(near[p.nearChain], p.near); far[p.farChain] = maxOf(far[p.farChain], p.far)
                air = air || p.tuck > 0f
                if (p.head > 0 && p.headWay > 0f) for (e in 1..8) {
                    val name = "h" + pack.heads[p.head] + (e * 125).toString().padStart(4, '0')
                    for (more in listOf("", "_1", "_2")) { all += name + more; all += "$name$more+" }
                }
            }
            fun wing(side: Char, chain: Int, most: Float) {
                if (most <= 0f) return
                for (c in if (CHAINS[chain] in "LW") listOf('O', CHAINS[chain]) else listOf(CHAINS[chain])) {
                    val steps = pack.steps("$side$c") ?: continue
                    val to = steps.nearest(most)
                    for (i in 0..minOf(to + 1, steps.u.size - 1)) if (c != 'O' || CHAINS[chain] == 'O' || steps.u[i] <= 3.21f) all += steps.names[i]
                }
            }
            for (c in CHAINS.indices) { wing('n', c, near[c]); wing('f', c, far[c]) }
            if (near.any { it > 0f }) all += listOf("bodyUp", "strap", "hole")
            if (air) { all += "legNearAir"; for (i in 0..12 step 2) all += "legAir" + i.toString().padStart(2, '0') }
            return all.filterTo(LinkedHashSet()) { pack.piece(it) != null }
        }

        internal fun smooth(v: Float): Float { val t = v.coerceIn(0f, 1f); return t * t * (3f - 2f * t) }
    }
}
