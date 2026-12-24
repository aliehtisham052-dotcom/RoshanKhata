package com.innovation313.roshankhata.ui

/**
 * Where Hudhud's feet are in his drawing (23 Dec 2026, BC-2954): his ground is drawn under them, so he stands on it at every size, and they
 * stay there whatever he does but in a hop. Measured in the 512 px he is drawn on (HudhudPuppetViewTest and HudhudFeetOnDeviceTest measure
 * them again); pure, in the drawing's own px.
 */
object HudhudFeet {
    /** The side of his drawing, and the row his lowest toe stands on. */
    const val DRAWING = 512f
    const val GROUND = 499f

    /** One foot: from its left edge to its right one, and its lowest row. */
    class Foot(val left: Float, val right: Float, val sole: Float) {
        val middle: Float get() = (left + right) / 2f
    }

    /** His two feet, left to right. */
    val BOTH = listOf(Foot(201f, 242f, 499f), Foot(253f, 320f, 492f))

    /** A drawing standing in the middle of a box [width] by [height] (fitCenter): one of its px, and its left and top edges, there. */
    class Fit(width: Float, height: Float) {
        val px: Float = minOf(width, height) / DRAWING
        private val left = (width - px * DRAWING) / 2f
        private val top = (height - px * DRAWING) / 2f
        fun x(at: Float): Float = left + at * px
        fun y(at: Float): Float = top + at * px
    }
}
