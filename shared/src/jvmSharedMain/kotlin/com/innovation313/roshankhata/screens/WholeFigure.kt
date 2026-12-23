package com.innovation313.roshankhata.screens

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * A figure of money is never drawn in part (23 Dec 2026, BC-2563; the phone's own layouts: WholeTextView). Where it is wider
 * than the room it has, it is drawn smaller, all of it; where it fits, nothing changes. For a Text of one line
 * (maxLines = 1, softWrap = false). It follows a window that is made wider or narrower.
 */
fun Modifier.wholeFigure(): Modifier = layout { measurable, constraints ->
    val drawn = measurable.measure(constraints.copy(maxWidth = Constraints.Infinity))
    val scale = figureScale(drawn.width, constraints.maxWidth)
    if (scale == 1f) layout(drawn.width, drawn.height) { drawn.place(0, 0) }
    else layout(floor(drawn.width * scale).toInt(), (drawn.height * scale).roundToInt()) {
        drawn.placeWithLayer(0, 0) { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, 0f) }
    }
}

/** How much smaller a figure [width] wide is drawn in [room]; 1 where it fits, and for a room without an end. */
internal fun figureScale(width: Int, room: Int): Float = if (room <= 0 || room == Constraints.Infinity || width <= room) 1f else room.toFloat() / width
