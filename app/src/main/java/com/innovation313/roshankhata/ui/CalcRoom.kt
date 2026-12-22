package com.innovation313.roshankhata.ui

/**
 * How the Calculator screen shares its height (22 Dec 2026, RK-187). The keys were sized from the whole screen, so on a
 * short phone with a three-button bar about 70 dp were left for a display that needed 120, and it ran under its
 * neighbours. Now the display keeps [DISPLAY_MIN] first and the keys take what is left, never above a tenth of the
 * screen or their own column. All figures are dp. Plain Kotlin, so the sums are tested without a screen.
 */
object CalcRoom {

    /** The least the display may have: one line of the sum and its answer. */
    const val DISPLAY_MIN = 72f

    /** A key is never drawn under this, or it could not be hit. A phone on its side has its keys beside the display ([beside]). */
    const val KEY_MIN = 32f

    private const val ROWS = 5
    /** Above and below each key. */
    private const val KEY_GAP = 8f

    /**
     * A key's side: [column] is its share of the row's width, [screen] the whole screen's height, [room] what is left
     * for the display and the pad once the toolbar, the action buttons and every margin have theirs.
     */
    fun keySide(column: Float, screen: Float, room: Float): Float {
        val fits = (room - DISPLAY_MIN) / ROWS - KEY_GAP
        return minOf(column - KEY_GAP, screen * 0.1f, fits).coerceAtLeast(KEY_MIN)
    }

    /**
     * Whether the keys stand beside the display, not under it: a window [width] by [height] dp too short for both one
     * over the other (about 420 dp) and wide enough for two halves — a phone on its side (22 Dec 2026).
     */
    fun beside(width: Int, height: Int): Boolean = height < 440 && width >= 480

    /** A key's side when the pad has the whole [room] under the toolbar to itself, beside the display. */
    fun keySideBeside(column: Float, room: Float): Float =
        minOf(column - KEY_GAP, room / ROWS - KEY_GAP).coerceAtLeast(KEY_MIN)

    /** The five rows' height at that [side]. */
    fun padHeight(side: Float): Float = ROWS * (side + KEY_GAP)

    /** The answer's box inside a display [inner] dp high: [wanted] (one line at the owner's text size), at most 40%. */
    fun answerHeight(inner: Float, wanted: Float): Float = minOf(wanted, inner * 0.4f).coerceAtLeast(0f)

    /** How many of the last sums (0 to 3) fit above the sum being typed, which keeps [sum] dp for itself. */
    fun historyLines(inner: Float, answer: Float, sum: Float, line: Float): Int =
        if (line <= 0f) 0 else ((inner - answer - sum) / line).toInt().coerceIn(0, 3)
}
