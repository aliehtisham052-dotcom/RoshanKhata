package com.innovation313.roshankhata.ui

/**
 * The size of Hudhud's sheet (22 Dec 2026, BC-1608; the owner's recording: every line that came or went moved the whole sheet, him and the
 * handle with it). One height from opening to closing; only the answer in the middle scrolls. What is not the answer gives way
 * when the answer would be left with too little: first his sky is lowered and the chips go, then the sky goes. Pure, in dp:
 * HudhudSheetSizeTest holds it for small phones, large text and landscape. The phone's alone (the computer has a window of its own).
 */
object HudhudSheetSize {

    const val SHARE = 0.88f
    const val MIN_DP = 480f
    const val MAX_DP = 720f
    /** Left above the sheet where the window is shorter than [MIN_DP] (landscape, split screen). */
    const val TOP_GAP_DP = 8f

    /** The sheet's height in a window [window] dp high. */
    fun height(window: Float): Float = (window * SHARE).coerceIn(MIN_DP, MAX_DP).coerceAtMost((window - TOP_GAP_DP).coerceAtLeast(0f))

    /** How much stands around the answer. */
    enum class Level(val skyDp: Int, val birdWidthDp: Int, val birdHeightDp: Int, val chips: Boolean) {
        FULL(112, 72, 80, true),
        LOW(80, 52, 58, false),
        NONE(0, 0, 0, false)
    }

    /** The answer's room: at least this, and at least this while the keyboard is up. */
    const val ROOM_DP = 200f
    const val ROOM_KEYBOARD_DP = 110f
    /** More than the room needed before something comes back, so nothing flickers on the edge. */
    const val SLACK_DP = 16f

    /**
     * The level for a sheet [height] dp high now (the keyboard may have taken some) whose fixed parts take [fixed] dp without the sky and
     * the chips, the chips [chips] dp. With the [keyboard] up he is never in his full sky. [now]: the level it stands at.
     */
    fun level(height: Float, fixed: Float, chips: Float, keyboard: Boolean, now: Level): Level {
        val need = if (keyboard) ROOM_KEYBOARD_DP else ROOM_DP
        for (l in Level.values()) {
            if (keyboard && l == Level.FULL) continue
            val room = height - fixed - l.skyDp - (if (l.chips) chips else 0f)
            // Coming back up takes a little more than staying.
            if (room >= need + (if (l.ordinal < now.ordinal) SLACK_DP else 0f)) return l
        }
        return Level.NONE
    }
}
