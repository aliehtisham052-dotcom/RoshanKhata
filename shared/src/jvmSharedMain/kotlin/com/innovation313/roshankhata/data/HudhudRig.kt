package com.innovation313.roshankhata.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Hudhud as a puppet (wp33, 23 Dec 2026): his own drawings cut into parts (scripts/bird/build_parts.py), each part a small mesh whose corners are
 * worked out here from what he is doing ([HudhudActing]). Pure arithmetic on the 512 x 512 drawing: the phone hands the corners to
 * Canvas.drawBitmapMesh, the computer can hand the same ones to its own canvas. His feet never move but in a hop, and feet, legs, waistcoat,
 * neck and head are one piece bent smoothly, so there is no seam at the neck.
 */
class HudhudRig {

    /** One part: its place on the sheet of parts and on the drawing, and how many cells its mesh has. In the order they are drawn. */
    enum class Part(val sx: Int, val sy: Int, val w: Int, val h: Int, val x: Int, val y: Int, val cols: Int, val rows: Int) {
        FAR(228, 404, 154, 148, 289, 218, 10, 10),
        GLAD_R(0, 404, 128, 250, 297, 90, 8, 8),
        FOLD(465, 404, 37, 104, 293, 280, 3, 8),
        CREST0(122, 728, 52, 32, 180, 149, 3, 3),
        CREST1(194, 728, 65, 29, 167, 138, 3, 3),
        CREST2(509, 655, 79, 40, 156, 111, 3, 3),
        CREST3(309, 655, 87, 55, 159, 83, 3, 3),
        CREST4(223, 655, 85, 60, 167, 69, 3, 3),
        CREST5(0, 655, 71, 72, 185, 55, 3, 3),
        CREST6(503, 404, 70, 93, 197, 33, 3, 3),
        CREST7(383, 404, 44, 111, 233, 16, 3, 3),
        CREST8(428, 404, 36, 104, 262, 28, 3, 3),
        CREST9(574, 404, 38, 92, 279, 55, 3, 3),
        WHITE1(80, 728, 41, 35, 236, 150, 3, 3),
        WHITE2(175, 728, 18, 30, 294, 152, 3, 3),
        IRIS1(289, 728, 23, 23, 246, 157, 2, 2),
        IRIS2(313, 728, 14, 20, 294, 158, 2, 2),
        UNDER1(328, 728, 28, 12, 0, 0, 10, 1),
        UNDER2(328, 728, 28, 12, 0, 0, 8, 1),
        LID1(260, 728, 28, 24, 0, 0, 12, 2),
        LID2(260, 728, 28, 24, 0, 0, 10, 2),
        BODY(0, 0, 300, 403, 62, 100, 30, 40),
        FLAT(72, 655, 150, 71, 150, 105, 8, 5),
        MOUTH(0, 728, 79, 38, 251, 182, 20, 12),
        BEAK(397, 655, 111, 42, 251, 166, 12, 5),
        GLAD_L(301, 0, 199, 257, 49, 90, 8, 8),
        NEAR(129, 404, 98, 153, 155, 267, 3, 4)
        ;
        val corners: Int get() = (cols + 1) * (rows + 1)
    }

    /** The corners of [part] for [pose] into [out] (x, y, row by row). False when it is not to be drawn now. */
    fun corners(part: Part, pose: HudhudActing.Pose, out: FloatArray): Boolean {
        p = pose
        if (!shown(part)) return false
        var n = 0
        for (r in 0..part.rows) for (c in 0..part.cols) {
            val u = c.toFloat() / part.cols
            val v = r.toFloat() / part.rows
            place(part, u, v, part.x + u * part.w, part.y + v * part.h)
            out[n++] = ox
            out[n++] = oy
        }
        return true
    }

    /**
     * How clearly [part] is drawn. The crest standing and the crest lying down, two drawings, go over into one another. His right wing is always whole: while it
     * turns over the open drawing lies whole beneath and the folded one, in the same outline, comes or goes over it (the owner, 24 Dec: changed at one
     * moment, it looked laid on from above).
     */
    fun alpha(part: Part, pose: HudhudActing.Pose): Float = when (part.ordinal) {
        Part.FLAT.ordinal -> 1f - smooth(0.14f, 0.36f, pose.crest)
        in Part.CREST0.ordinal..Part.CREST9.ordinal -> smooth(0.05f, 0.22f, pose.crest)
        Part.NEAR.ordinal -> 1f - smooth(OVER, OVER_TO, pose.right)
        Part.GLAD_L.ordinal -> smooth(UNDER, OVER, pose.right)
        else -> 1f
    }

    /** A wing as it is drawn now, on a body that stands still, for the tests that measure his wings: shoulder x, y, tip x, y. [right]: his right one. */
    internal fun bone(right: Boolean, pose: HudhudActing.Pose): FloatArray {
        p = pose
        val folded = if (right) NEAR else FOLD
        val open = if (right) GLAD_L else if (pose.glad) GLAD_R else FAR
        val a = folded.at / DEG
        fun at(u: Float) = wing(folded, folded, open, if (right) pose.right else pose.far, if (right || pose.glad) pose.sizeRight else 1f, if (right) 180f + pose.raiseRight else -pose.raise,
            if (right) pose.lagRight else -pose.lag, if (right) pose.liftRight else pose.lift, folded.x + u * folded.long * cos(a), folded.y + u * folded.long * sin(a))
        at(0f); val x = ox; val y = oy
        at(1f)
        return floatArrayOf(x, y, ox, oy)
    }

    /** His shoulder on the body as it stands now, x and y, for the tests that draw him. */
    internal fun shoulder(right: Boolean, pose: HudhudActing.Pose): FloatArray {
        p = pose
        val s = if (right) NEAR else FOLD
        torso(s.x, s.y)
        return floatArrayOf(ox, oy)
    }

    private var p = HudhudActing.Pose()
    private var ox = 0f
    private var oy = 0f

    private fun shown(part: Part): Boolean = when (part) {
        Part.FOLD -> p.far < SWAP_LEFT
        Part.FAR -> p.far >= SWAP_LEFT && !p.glad
        Part.GLAD_R -> p.far >= SWAP_LEFT && p.glad
        Part.NEAR -> p.right < OVER_TO
        Part.GLAD_L -> p.right > UNDER
        Part.FLAT -> p.crest < 0.36f
        Part.MOUTH -> p.beak > 0.02f
        else -> true
    }

    /**
     * A drawing of a wing: its shoulder, the way its bone points in degrees (down is more), how long it is, and its two edges at eleven places from the
     * shoulder to the tips, as shares of its length to either side of the bone. [under]: how far its root goes in under the waistcoat.
     */
    private class Shape(val x: Float, val y: Float, val at: Float, val long: Float, val low: FloatArray, val high: FloatArray, val under: Float)

    /**
     * A corner of the wing drawn as [from], where the wing is now: [fan] of the way from the outline of [folded] to that of [open]. Both drawings are fitted to
     * the same outline, so one can take the other's place unseen.
     */
    private fun wing(from: Shape, folded: Shape, open: Shape, fan: Float, size: Float, points: Float, lag: Float, lift: Float, x: Float, y: Float) {
        val a = from.at / DEG
        val dx = x - from.x
        val dy = y - from.y
        val u = (dx * cos(a) + dy * sin(a)) / from.long
        val v = (-dx * sin(a) + dy * cos(a)) / from.long
        val lo = edge(from.low, u)
        val hi = edge(from.high, u)
        val share = (v - lo) / (hi - lo)
        val long = folded.long + (open.long * size - folded.long) * fan
        val low = edge(folded.low, u) * folded.long * (1f - fan) + edge(open.low, u) * open.long * size * fan
        val high = edge(folded.high, u) * folded.long * (1f - fan) + edge(open.high, u) * open.long * size * fan
        // the round of the folded shoulder draws in under the waistcoat as the arm turns out
        val along = u * long * if (u < 0f && from === NEAR) 1f - 0.8f * smooth(0.1f, 0.62f, fan) else 1f
        // narrowed to its own middle, so that turning over does not swing it
        val across = low + (high - low) * if (folded === FOLD) share else 0.5f + (share - 0.5f) * edgeOn(fan)
        val tip = u.coerceIn(0f, 1.1f)
        val b = (points + lag * tip * tip) / DEG
        ox = folded.x + (open.x - open.under - folded.x) * fan + along * cos(b) - across * sin(b)
        // his right wing is rooted in the round of the shoulder itself: as drawn it stood below it, with the green between (the owner, 24 Dec: parted from the body)
        val root = if (folded === NEAR) ROOT * (1f - smooth(0.2f, 1.1f, u)) else 0f
        oy = folded.y + (open.y - folded.y - root) * fan + along * sin(b) + across * (1f + 0.35f * fan * root / ROOT) * cos(b) - 4f * lift
    }

    /**
     * A folding wing turns over: spread, its inner side is seen, folded its outer one, and between the two it stands edge on, as a turned page does.
     * So narrow it is where the two drawings change places ([SWAP]), and whole a little way to either side of it. (Of his left wing only an edge is seen folded; it needs none.)
     */
    private fun edgeOn(fan: Float): Float {
        val t = 1f - abs(fan - SWAP) / TURN
        return 1f - (1f - EDGE) * smooth(0f, 1f, t)
    }

    private fun edge(e: FloatArray, u: Float): Float {
        val at = u.coerceIn(0f, 1f) * (e.size - 1)
        val i = at.toInt().coerceAtMost(e.size - 2)
        return e[i] + (e[i + 1] - e[i]) * (at - i)
    }

    private fun leftWing(from: Shape, x: Float, y: Float) {
        wing(from, FOLD, if (p.glad) GLAD_R else FAR, p.far, if (p.glad) p.sizeRight else 1f, -p.raise + 0.5f * p.follow * (1f - p.far), -p.lag, p.lift, x, y)
        torso(ox, oy)
    }

    private fun rightWing(from: Shape, x: Float, y: Float) {
        wing(from, NEAR, GLAD_L, p.right, p.sizeRight, 180f + p.raiseRight + (1.25f * p.follow + 7f * p.shrug) * (1f - p.right), p.lagRight, p.liftRight, x, y)
        torso(ox, oy - 1.1f * p.breath)
    }

    private fun place(part: Part, u: Float, v: Float, x: Float, y: Float) {
        when (part) {
            Part.FAR -> leftWing(FAR, x, y)
            Part.GLAD_R -> leftWing(GLAD_R, x, y)
            Part.FOLD -> leftWing(FOLD, x, y)
            Part.NEAR -> rightWing(NEAR, x, y)
            Part.GLAD_L -> rightWing(GLAD_L, x, y)
            Part.FLAT -> { turn(x, y, 252f, 138f, 46f * p.crest, 1f); headTurn(ox, oy); torso(ox, oy) }
            Part.WHITE1, Part.WHITE2 -> whole(x, y)
            Part.IRIS1 -> whole(x + 4.8f * p.lookX, y + 4.6f * p.lookY)
            Part.IRIS2 -> whole(x + 2.9f * p.lookX, y + 4.4f * p.lookY)
            Part.LID1 -> lid(256f, 167f, 17f, 12.6f, u, v, p.lid)
            Part.LID2 -> lid(302.4f, 166.5f, 6.4f, 11.6f, u, v, p.lid)
            Part.UNDER1 -> under(256f, 167f, 17f, 11.6f, u, v)
            Part.UNDER2 -> under(302.4f, 166.5f, 6.4f, 10.6f, u, v)
            Part.BODY -> whole(x, y)
            Part.MOUTH -> { mouth(x, y); whole(ox, oy) }
            Part.BEAK -> { turn(x, y, 262f, 186f, -2.5f * p.beak, 1f); whole(ox, oy) }
            else -> feather(part.ordinal - Part.CREST0.ordinal, x, y)
        }
    }

    // ---- the parts

    /** One feather of the crest: turned about the crown from where it lies folded to where it stands; the front ones shorter when they lie. */
    private fun feather(i: Int, x: Float, y: Float) {
        val open = p.crest + (p.crest - p.crestLate) * -0.09f * i
        val away = (1f - open).coerceAtLeast(0f) * (STANDS[i] - (211f - 5.2f * i))
        val size = 1f - 0.17f * (1f - open).coerceIn(0f, 1f) * (i / 9f) + 1.1f * (open - 1f).coerceIn(0f, 0.1f)
        turn(x, y, CROWN_X, CROWN_Y, away, size)
        headTurn(ox, oy)
        torso(ox, oy)
    }

    /** The lower half of his beak, about its corner: shut, it lies under the upper one; open, as he was drawn speaking. */
    private fun mouth(x: Float, y: Float) {
        val dx = x - 255.3f
        val dy = y - 187f
        val far = hypot(dx, dy)
        val at = atan2(dy, dx) * DEG
        val low = table(far, FAR_AT, OPEN_LOW)
        val lip = low - 8f
        val shut = table(far, FAR_AT, SHUT_LOW)
        val o = p.beak
        val lipNow = lip * o
        val lowNow = shut + (low - shut) * o
        val now = when {
            at <= 0f -> at
            at < lip -> at * o
            else -> lipNow + (at - lip) / (low - lip) * (lowNow - lipNow)
        } / DEG
        ox = 255.3f + far * cos(now)
        oy = 187f + far * sin(now)
    }

    /** The upper lid from the brow side of the eye to as far down as [shut] says. */
    private fun lid(cx: Float, cy: Float, rx: Float, ry: Float, u: Float, v: Float, shut: Float) {
        val k = 2f * u - 1f
        val arc = sqrt((1f - k * k).coerceAtLeast(0f))
        val top = cy - ry * arc - 3f
        val edge = top + (cy + 0.5f * ry * arc + 1f - top) * shut
        whole(cx + rx * k, top - 4f + (edge - top + 4f) * v)
    }

    /** The lower lid: it rises when he smiles. */
    private fun under(cx: Float, cy: Float, rx: Float, ry: Float, u: Float, v: Float) {
        val k = 2f * u - 1f
        val arc = sqrt((1f - k * k).coerceAtLeast(0f))
        val low = cy + ry * arc + 3f
        val edge = low - (1.5f + 0.62f * ry * arc) * maxOf(p.smile, 1.1f * p.lid * p.lid)
        whole(cx + rx * k, edge + (low + 3f - edge) * v)
    }

    // ---- the whole of him

    private fun whole(x: Float, y: Float) {
        face(x, y)
        headTurn(ox, oy)
        torso(ox, oy)
    }

    /** What moves in his face: the brows, the turn towards the listener, the little feathers of the crown when the crest lies down. */
    private fun face(x: Float, y: Float) {
        if (y > 262f) { ox = x; oy = y; return }
        var nx = x
        var ny = y
        val b1 = bump(x - 252f, 20f, y - 144f, 8f)
        val b2 = bump(x - 300f, 12f, y - 144f, 8f)
        ny -= (5f * p.brow) * (b1 + b2)
        ny -= p.sad * 5.5f * (b1 * ((x - 250f) / 16f).coerceIn(-1f, 1f) - b2 * ((x - 299f) / 9f).coerceIn(-1f, 1f))
        // the corner of the beak: down when he is sorry or grave, up a little when he smiles
        ny += (if (p.sad > 0f) 3.6f * p.sad else -2f * p.sad) * bump(x - 257f, 13f, y - 188f, 8f) - 1.4f * p.smile * bump(x - 257f, 13f, y - 188f, 8f)
        val inHead = 1f - smooth(205f, 245f, y)
        nx -= 7f * p.turn * bump(x - 284f, 44f, y - 168f, 42f)
        if (x > 286f) nx -= (x - 286f) * 0.15f * p.turn * inHead
        val top = 1f - smooth(106f, 136f, y)
        val low = (1f - p.crest).coerceAtLeast(0f)
        nx -= 11f * low * top
        ny += 14f * low * top
        ox = nx
        oy = ny
    }

    /** The head on the neck: the bend is shared out along the neck. */
    private fun headTurn(x: Float, y: Float) {
        val w = 1f - smooth(208f, 268f, y)
        if (w <= 0f) { ox = x; oy = y; return }
        turn(x, y, 268f, 246f, p.tilt * w, 1f)
        oy += p.duck * w
    }

    private fun torso(x: Float, y: Float) {
        var nx = x
        var ny = y
        // the tail, more towards its tips
        if (y > 380f && y < 480f && x < 205f) { val w = 1f - smooth(80f, 205f, x); ny -= 20f * p.tail * w * w * (1f - smooth(458f, 480f, y)) }
        // a breath: the chest fills and the head rides on it
        val chest = 1f - smooth(330f, 430f, y)
        ny -= 3.2f * p.breath * chest
        nx += (x - 268f) * 0.022f * p.breath * bump(0f, 1f, y - 325f, 55f)
        // the shoulders
        ny -= 6f * p.shrug * bump(0f, 1f, y - 292f, 34f)
        // a bow from the hips, a lean from the feet
        val hips = 1f - smooth(325f, 425f, y)
        if (hips > 0f && p.bow != 0f) { turn(nx, ny, 246f, 400f, p.bow * hips, 1f); nx = ox; ny = oy }
        val feet = 1f - smooth(395f, 480f, y)
        if (feet > 0f && p.lean != 0f) { turn(nx, ny, 256f, 490f, p.lean * feet, 1f); nx = ox; ny = oy }
        // a hop, and the give of the knees before and after it
        ny = GROUND - (GROUND - ny) * (1f - p.squash * (1f - smooth(440f, 482f, y) * 0.9f))
        nx = 256f + (nx - 256f) * (1f + 0.5f * p.squash * (1f - smooth(420f, 478f, y)))
        ox = nx + (p.weight + p.aside) * (1f - smooth(425f, 482f, y)) + 0.3f * p.aside
        oy = ny - p.rise
    }

    private fun turn(x: Float, y: Float, cx: Float, cy: Float, degrees: Float, size: Float) {
        val a = degrees / DEG
        val c = cos(a) * size
        val s = sin(a) * size
        val dx = x - cx
        val dy = y - cy
        ox = cx + dx * c - dy * s
        oy = cy + dx * s + dy * c
    }

    companion object {
        /** The side of the drawing the corners are worked out on. */
        const val SIDE = 512
        /** Fanned out so far, the folded drawing gives way to the open one. */
        internal const val SWAP = 0.5f
        /** How far to either side of the change a wing is turning over (less than a thinking wing's share of its reach), and how narrow it is edge on. */
        private const val TURN = 0.165f
        private const val EDGE = 0.78f
        /** The open drawing is whole beneath from [OVER]; the folded one over it is gone at [OVER_TO]. */
        /** So far the root of the open right wing is lifted into the shoulder. */
        private const val ROOT = 18f
        private const val UNDER = 0.36f
        internal const val OVER = 0.42f
        internal const val OVER_TO = 0.6f
        /** Of his left wing only a brown edge is drawn folded: the feathers take over while it still hangs. */
        internal const val SWAP_LEFT = 0.1f
        private fun shape(x: Float, y: Float, at: Float, long: Float, low: String, high: String, under: Float = 0f) =
            Shape(x, y, at, long, low.split(' ').map { it.toFloat() }.toFloatArray(), high.split(' ').map { it.toFloat() }.toFloatArray(), under)
        // measured from the parts themselves (scripts/bird/wing_shapes.py)
        private val NEAR = shape(231f, 291f, 119.0f, 137.5f, "-0.178 -0.201 -0.227 -0.243 -0.248 -0.243 -0.223 -0.193 -0.158 -0.12 -0.088",
            "0.17 0.181 0.188 0.184 0.172 0.156 0.137 0.117 0.098 0.077 0.059")
        private val GLAD_L = shape(240f, 308f, 222.7f, 250.5f, "-0.234 -0.27 -0.303 -0.316 -0.314 -0.305 -0.284 -0.237 -0.176 -0.109 -0.034",
            "0.078 0.089 0.084 0.078 0.092 0.108 0.119 0.141 0.176 0.212 0.234")
        private val FOLD = shape(311f, 284f, 92.5f, 93.7f, "-0.102 -0.129 -0.157 -0.172 -0.178 -0.176 -0.166 -0.149 -0.122 -0.079 -0.036",
            "0.11 0.108 0.105 0.1 0.096 0.095 0.098 0.104 0.11 0.109 0.098")
        private val FAR = shape(313f, 303f, 343.7f, 131.1f, "-0.117 -0.111 -0.139 -0.187 -0.23 -0.278 -0.344 -0.394 -0.341 -0.21 -0.142",
            "0.468 0.471 0.469 0.451 0.428 0.402 0.374 0.327 0.256 0.154 0.023")
        private val GLAD_R = shape(313f, 300f, 300.1f, 211.5f, "-0.089 -0.097 -0.101 -0.101 -0.104 -0.106 -0.105 -0.11 -0.129 -0.157 -0.178",
            "0.208 0.222 0.235 0.24 0.236 0.223 0.199 0.165 0.118 0.055 0.009", 9f)
        private const val GROUND = 492f
        private const val DEG = (180.0 / PI).toFloat()
        private const val CROWN_X = 266f
        private const val CROWN_Y = 145f
        /** Where each feather of the crest points when it stands, in degrees from his front, up. */
        private val STANDS = floatArrayOf(200f, 187.5f, 171.5f, 157f, 143f, 132f, 120f, 101.5f, 85f, 66.5f)
        private val FAR_AT = floatArrayOf(0f, 18f, 27f, 36f, 50f, 65f, 82f)
        private val OPEN_LOW = floatArrayOf(48f, 45f, 41f, 36f, 29f, 24.5f, 23f)
        private val SHUT_LOW = floatArrayOf(36f, 34f, 29f, 24.4f, 11f, 5.5f, 6f)

        internal fun smooth(from: Float, to: Float, v: Float): Float {
            val t = ((v - from) / (to - from)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }

        /** 1 at the middle, nothing past twice the size. */
        private fun bump(dx: Float, wx: Float, dy: Float, wy: Float): Float {
            val d = 1f - ((dx / wx) * (dx / wx) + (dy / wy) * (dy / wy)) / 4f
            return if (d <= 0f) 0f else d * d * d
        }

        private fun table(at: Float, xs: FloatArray, ys: FloatArray): Float {
            var i = 1
            while (i < xs.size - 1 && at > xs[i]) i++
            val t = ((at - xs[i - 1]) / (xs[i] - xs[i - 1])).coerceIn(0f, 1f)
            return ys[i - 1] + (ys[i] - ys[i - 1]) * t
        }
    }
}
