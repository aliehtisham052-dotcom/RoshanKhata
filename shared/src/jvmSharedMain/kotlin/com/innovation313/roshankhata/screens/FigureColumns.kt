package com.innovation313.roshankhata.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/**
 * A column of money is read by its last digit (the owner's rule, 11 Nov 2026), on a screen as on paper (BC-2884, 23 Dec
 * 2026; the papers: BC-2833, BC-2852). A page read right to left ends its columns at the left, so there every figure BEGAN
 * at one line and 46,500 stood over 950 with their last digits apart. Inside [FigureColumns] a figure marked [lastDigit]
 * tells its column how wide it is, and each one ends where the widest ends; the widest keeps its place. A page read left to
 * right is laid out exactly as before.
 */
class FigureRooms internal constructor() {
    private val rooms = HashMap<Int, MutableState<Int>>()
    internal fun at(column: Int): MutableState<Int> = rooms.getOrPut(column) { mutableStateOf(0) }
}

private val LocalFigureRooms = staticCompositionLocalOf<FigureRooms?> { null }

/** The rows of one table or one block of sums. [key]: what makes it another table (its period, its tab), measured afresh. */
@Composable
fun FigureColumns(key: Any? = null, content: @Composable () -> Unit) {
    val rooms = remember(key) { FigureRooms() }
    CompositionLocalProvider(LocalFigureRooms provides rooms) { content() }
}

/** For a figure at its column's end: after the width or weight that gives the column its room. */
@Composable
fun Modifier.lastDigit(column: Int = 0): Modifier {
    val rooms = LocalFigureRooms.current
    if (rooms == null || LocalLayoutDirection.current != LayoutDirection.Rtl) return this
    val room = remember(rooms, column) { rooms.at(column) }
    return this.layout { measurable, constraints ->
        val figure = measurable.measure(constraints.copy(minWidth = 0))
        // Only ever wider, so it settles after the widest row is seen.
        if (figure.width > room.value) room.value = figure.width
        val (width, x) = figurePlace(figure.width, room.value, constraints.minWidth, constraints.maxWidth)
        layout(width, figure.height) { figure.place(x, 0) }
    }
}

/** A figure's own box and where it starts in it, from the left: the column's end is its left edge. */
internal fun figurePlace(own: Int, widest: Int, min: Int, max: Int): Pair<Int, Int> {
    val width = maxOf(own, widest).coerceAtMost(max).coerceAtLeast(min)
    val end = maxOf(own, widest).coerceAtMost(width)
    return width to (end - own).coerceAtLeast(0)
}
