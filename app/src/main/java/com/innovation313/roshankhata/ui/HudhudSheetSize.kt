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

    /**
     * How much stands around the answer. [chips]: they stand in their own row over the box; without it they stand under the card, inside
     * the scroll, never gone (23 Dec 2026, BC-2746). CALM and SMALL: once there is an answer on the card his sky is lower, for the answer.
     */
    enum class Level(val skyDp: Int, val birdWidthDp: Int, val birdHeightDp: Int, val chips: Boolean) {
        FULL(112, 72, 80, true),
        LOW(80, 52, 58, false),
        CALM(64, 42, 46, true),
        SMALL(64, 42, 46, false),
        NONE(0, 0, 0, false)
    }

    private val OPENING = listOf(Level.FULL, Level.LOW, Level.NONE)
    private val ANSWERING = listOf(Level.CALM, Level.SMALL, Level.NONE)

    /** The answer's room: at least this, and at least this while the keyboard is up. */
    const val ROOM_DP = 200f
    const val ROOM_KEYBOARD_DP = 110f
    /** With an answer on the card, at normal text: the chips go under it sooner than it gets less than this. */
    const val ANSWER_DP = 240f
    /** And never less than this with his sky still up, in any window. */
    const val ANSWER_LEAST_DP = 218f
    /** The same over the keyboard: his lower sky stays only where the higher one did. */
    const val ANSWER_KEYBOARD_DP = 128f
    /** An answer's room grows with its text (at 150% the same 200 dp held four lines), but never asks for more than this share of the sheet. */
    const val ROOM_SHARE = 0.5f
    /** More than the room needed before something comes back, so nothing flickers on the edge. */
    const val SLACK_DP = 16f
    /** With less than this left for the answer, the check row too goes under the card. */
    const val CHECK_ROOM_DP = 96f

    /**
     * The level for a sheet [height] dp high now (the keyboard may have taken some) whose fixed parts take [fixed] dp without the sky and
     * the chips, the chips [chips] dp. With the [keyboard] up he is never in his full sky. [now]: the level it stands at. [answer]: an answer
     * is on the card, in text [scale] times normal; [whole]: how high its card is when it is a choice to be seen whole (0: any other).
     */
    fun level(
        height: Float, fixed: Float, chips: Float, keyboard: Boolean, now: Level,
        answer: Boolean = false, scale: Float = 1f, whole: Float = 0f
    ): Level {
        val steps = if (answer) ANSWERING else OPENING
        val room = if (answer) maxOf(ANSWER_LEAST_DP, minOf(ANSWER_DP * maxOf(1f, scale), height * ROOM_SHARE)) else ROOM_DP
        val need = maxOf(if (!keyboard) room else if (answer) ANSWER_KEYBOARD_DP else ROOM_KEYBOARD_DP, whole)
        val stands = steps.indexOf(now)
        for ((i, l) in steps.withIndex()) {
            if (keyboard && l.chips) continue
            // Coming back up takes a little more than staying.
            if (room(height, fixed, chips, l) >= need + (if (i < stands) SLACK_DP else 0f)) return l
        }
        return Level.NONE
    }

    /** What [level] leaves for the answer. */
    fun room(height: Float, fixed: Float, chips: Float, level: Level): Float = height - fixed - level.skyDp - (if (level.chips) chips else 0f)
}
