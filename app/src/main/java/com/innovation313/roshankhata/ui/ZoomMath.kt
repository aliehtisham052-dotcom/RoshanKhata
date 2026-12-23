package com.innovation313.roshankhata.ui

/** A picture enlarged under the fingers (RK-172): how far it may be moved, and what stays still while it grows. */
object ZoomMath {
    const val MOST = 5f
    /** A double tap's first step: a statement's small print read without a second one. */
    const val STEP = 2.5f

    fun zoom(now: Float, factor: Float): Float = (now * factor).coerceIn(1f, MOST)

    /** The picture's edge in a view [room] long, the picture [length] long: in the middle while it is smaller, never past its own ends. */
    fun edge(at: Float, length: Float, room: Float): Float = if (length <= room) (room - length) / 2f else at.coerceIn(room - length, 0f)

    /** Where the edge goes when all is made [factor] times larger round [focus]: the point under the fingers stays there. */
    fun round(at: Float, focus: Float, factor: Float): Float = focus - (focus - at) * factor
}
