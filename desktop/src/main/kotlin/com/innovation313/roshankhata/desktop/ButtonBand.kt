package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/*
 * What grows on the computer when the words do (22 Dec 2026, the layout audit). At the normal text size everything here
 * measures exactly as the plain Row, height and width it replaced; it differs only once the text is larger or the
 * buttons do not fit.
 */

/** The sums of [ButtonBand], in pixels and plain Kotlin, so they are tested without a window. */
internal object BandMath {

    /** [widths] shared into lines of [room], in their order, [gap] apart; one wider than the room has a line of its own. */
    fun lines(widths: List<Int>, gap: Int, room: Int): List<IntRange> {
        val out = ArrayList<IntRange>()
        var from = 0
        var used = 0
        widths.forEachIndexed { i, w ->
            if (i > from && used + gap + w > room) {
                out.add(from until i)
                from = i
                used = w
            } else used += if (i == from) w else gap + w
        }
        if (from < widths.size) out.add(from..widths.lastIndex)
        return out
    }

    /**
     * The least the start side is left beside the buttons. At the normal size a title or a message is shortened or
     * wrapped as it always was, unless next to nothing is left; with larger text it gets a line of its own sooner.
     */
    fun startNeeds(shortest: Int, whole: Int, room: Int, large: Boolean): Int =
        if (large) minOf(whole, (room * 0.35f).toInt()) else minOf(shortest, (room * 0.15f).toInt())
}

/**
 * A row of buttons at the end side with something at the start: a dialog's foot, the PDF preview's bar. It was a plain
 * Row, whose buttons never wrap: at large text the last one, Save or Delete, was measured with no room left and was not
 * there. When they fit it is that Row; when they do not, [start] takes a line of its own and the buttons as many as they need.
 */
@Composable
internal fun ButtonBand(
    modifier: Modifier = Modifier,
    gap: Dp = 8.dp,
    start: (@Composable () -> Unit)? = null,
    /** The start is buttons too: never shortened at any text size, it takes its own line as soon as it does not fit. */
    startWhole: Boolean = false,
    end: @Composable () -> Unit
) {
    val large = LocalDensity.current.fontScale > 1f
    val first: @Composable () -> Unit = { if (start != null) Box { start() } }
    Layout(contents = listOf(first, end), modifier = modifier) { (starts, ends), constraints ->
        val between = gap.roundToPx()
        val lineGap = 8.dp.roundToPx()
        val room = constraints.maxWidth
        val free = Constraints(maxWidth = room, maxHeight = constraints.maxHeight)
        val buttons = ends.map { it.measure(free) }
        val taken = buttons.sumOf { it.width + between }
        val left = (room - taken).coerceAtLeast(0)
        val side = starts.firstOrNull()
        val needs = side?.let {
            val whole = it.maxIntrinsicWidth(Constraints.Infinity)
            if (startWhole) whole else BandMath.startNeeds(it.minIntrinsicWidth(Constraints.Infinity), whole, room, large)
        } ?: 0
        val middle = Alignment.CenterVertically
        if (taken - between <= room && left >= needs) {
            val said = side?.measure(Constraints(minWidth = left, maxWidth = left, maxHeight = constraints.maxHeight))
            val tall = maxOf(said?.height ?: 0, buttons.maxOfOrNull { it.height } ?: 0, constraints.minHeight)
            layout(room, tall) {
                said?.placeRelative(0, middle.align(said.height, tall))
                var x = room - (taken - between)
                buttons.forEach {
                    it.placeRelative(x, middle.align(it.height, tall))
                    x += it.width + between
                }
            }
        } else {
            val said = side?.measure(free)?.takeIf { it.width > 0 && it.height > 0 }
            val lines = BandMath.lines(buttons.map { it.width }, between, room)
            val heights = lines.map { line -> line.maxOf { buttons[it].height } }
            val gaps = (lines.size + (if (said != null) 1 else 0) - 1).coerceAtLeast(0) * lineGap
            val tall = ((said?.height ?: 0) + heights.sum() + gaps).coerceAtLeast(constraints.minHeight)
            layout(room, tall) {
                var y = 0
                if (said != null) {
                    said.placeRelative(0, 0)
                    y = said.height + lineGap
                }
                lines.forEachIndexed { n, line ->
                    var x = (room - line.sumOf { buttons[it].width } - between * (line.last - line.first)).coerceAtLeast(0)
                    line.forEach { i ->
                        buttons[i].placeRelative(x, y + middle.align(buttons[i].height, heights[n]))
                        x += buttons[i].width + between
                    }
                    y += heights[n] + lineGap
                }
            }
        }
    }
}

/**
 * Buttons or pills beside each other from the start side, on as many lines as they need (22 Dec 2026's D01, for a row in a
 * card and not a foot): a plain Row left the last one no room at large text or in a small window. On one line it is that Row.
 */
@Composable
internal fun WrapRow(modifier: Modifier = Modifier, gap: Dp = 8.dp, lineGap: Dp = 6.dp, content: @Composable () -> Unit) =
    Layout(content, modifier) { items, constraints ->
        val between = gap.roundToPx()
        val under = lineGap.roundToPx()
        val placed = items.map { it.measure(Constraints(maxWidth = constraints.maxWidth)) }
        val lines = BandMath.lines(placed.map { it.width }, between, constraints.maxWidth)
        val heights = lines.map { line -> line.maxOf { placed[it].height } }
        val wide = lines.maxOfOrNull { line -> line.sumOf { placed[it].width } + between * (line.last - line.first) } ?: 0
        layout(wide.coerceIn(constraints.minWidth, constraints.maxWidth), heights.sum() + under * (lines.size - 1).coerceAtLeast(0)) {
            var y = 0
            lines.forEachIndexed { n, line ->
                var x = 0
                line.forEach { i ->
                    placed[i].placeRelative(x, y + Alignment.CenterVertically.align(placed[i].height, heights[n]))
                    x += placed[i].width + between
                }
                y += heights[n] + under
            }
        }
    }

/** A size that stops growing with the text at [most] times: letters inside a disc or a badge that does not grow. */
@Composable
internal fun heldSp(size: Float, most: Float): androidx.compose.ui.unit.TextUnit =
    LocalDensity.current.fontScale.let { f -> (if (f > most) size * most / f else size).sp }

/** A control [h] tall at the normal text size; with larger text at least that, so its words are not cut top and foot. */
@Composable
internal fun Modifier.atLeastTall(h: Dp): Modifier = if (LocalDensity.current.fontScale > 1f) heightIn(min = h) else height(h)

/** A table column [w] dp wide at the normal text size, wider with larger text, never past [most] times (the names keep their room). */
@Composable
internal fun textWide(w: Int, most: Float = 1.3f): Int = (w * LocalDensity.current.fontScale.coerceIn(1f, most)).roundToInt()

/**
 * The rail's width in px: [normal] up to the app's Large text, then wider with the text, to 1.4 times at the most and
 * never past 24% of the window, so the page beside it keeps its room.
 */
internal fun railWidth(normal: Int, fontScale: Float, window: Int): Int =
    (normal * (fontScale / 1.15f).coerceIn(1f, 1.4f)).roundToInt().coerceAtMost(maxOf(normal, (window * 0.24f).toInt()))
