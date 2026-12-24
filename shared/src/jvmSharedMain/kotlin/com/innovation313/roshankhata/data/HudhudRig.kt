package com.innovation313.roshankhata.data

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Where Hudhud's picture is drawn (24 Dec 2026): one mesh over the whole of him, so there is no seam anywhere. A nod bends the neck, a breath fills the chest, a lean goes
 * out from the feet, and the feet stay where they are but in a hop. Pure arithmetic on the 512 x 512 drawing, for the phone's canvas and the computer's.
 */
class HudhudRig {
    private var ox = 0f
    private var oy = 0f

    /**
     * The corners of [layer] into [out], x and y, row by row, [COLS] by [ROWS] cells over its picture. [on]: the picture it lies on, for the
     * eyes and the beak (they nod with its head).
     */
    fun corners(layer: HudhudActing.Layer, pose: HudhudActing.Pose, out: FloatArray, on: HudhudPicture = layer.picture) {
        val p = layer.picture
        val nod = if (on.free) pose.tilt else 0f
        var n = 0
        for (r in 0..ROWS) for (c in 0..COLS) {
            place(p.x + p.w * c / COLS, p.y + p.h * r / ROWS, layer, nod, pose)
            out[n++] = if (layer.mirrored) 2f * HudhudPicture.MIDDLE - ox else ox
            out[n++] = oy
        }
    }

    private fun place(x: Float, y: Float, l: HudhudActing.Layer, nod: Float, p: HudhudActing.Pose) {
        ox = x; oy = y
        val head = 1f - smooth(212f, 266f, y)
        if (head > 0f) {
            turn(ox, oy, NECK_X, NECK_Y, (l.bend + nod) * head)
            ox += l.dx * head; oy += l.dy * head
        }
        // a breath: the chest fills and the head rides on it
        oy -= 3f * p.breath * (1f - smooth(330f, 430f, y))
        val feet = 1f - smooth(395f, 480f, y)
        if (feet > 0f && p.lean != 0f) turn(ox, oy, 262f, 490f, p.lean * feet)
        // the give of the knees, and a hop
        oy = GROUND - (GROUND - oy) * (1f - p.squash * (1f - smooth(440f, 482f, y) * 0.9f))
        ox += p.aside * (0.3f + 0.7f * (1f - smooth(425f, 482f, y)))
        oy -= p.rise
    }

    private fun turn(x: Float, y: Float, cx: Float, cy: Float, degrees: Float) {
        val a = degrees * PI.toFloat() / 180f
        val c = cos(a); val s = sin(a)
        ox = cx + (x - cx) * c - (y - cy) * s
        oy = cy + (x - cx) * s + (y - cy) * c
    }

    companion object {
        /** The side of the drawing the corners are worked out on. */
        const val SIDE = 512
        const val COLS = 6
        const val ROWS = 24
        const val CORNERS = (COLS + 1) * (ROWS + 1)
        private const val GROUND = 499f
        private const val NECK_X = 255f
        private const val NECK_Y = 258f

        internal fun smooth(from: Float, to: Float, v: Float): Float {
            val t = ((v - from) / (to - from)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }
    }
}
