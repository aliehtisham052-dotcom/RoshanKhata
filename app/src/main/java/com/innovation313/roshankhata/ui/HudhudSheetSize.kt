package com.innovation313.roshankhata.ui

/**
 * The size of Hudhud's sheet (22 Dec 2026, BC-1608; the owner's recording: every line that came or went moved the whole sheet, him and the
 * handle with it). One height from opening to closing; only the answer in the middle scrolls. What is not the answer gives way
 * when the answer would be left with too little: first the chips go in under it, then he is smaller, then he goes. Pure, in dp:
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
     * How much stands around the answer. He stands at the start of one band (wp33, 23 Dec 2026), the three buttons, his name and the word of what he does
     * beside him, so the band is his sky and the name's row in one. [chips]: they stand in their own row over the box; without it they stand under the
     * card, inside the scroll, never gone (23 Dec 2026, BC-2746). [skyDp]: the band at normal text ([band] at any). First the chips go in, then he is
     * smaller, then he goes and the band folds to a row; the words are never made smaller for him.
     */
    enum class Level(val skyDp: Int, val birdDp: Int, val groundDp: Int, val chips: Boolean) {
        FULL(132, 116, 14, true),
        CALM(132, 116, 14, false),
        LOW(100, 84, 10, false),
        NONE(48, 0, 0, false)
    }

    /**
     * The band of [level] in text [scale] times normal: high enough for the buttons and, under them (beside them when he is gone), his name and what he
     * does. [name]: how high his name's line really is, when that is known (Urdu letters stand higher than English ones).
     */
    fun band(level: Level, scale: Float, name: Float = 0f): Float {
        val first = maxOf(NAME_SP * scale, name)
        val word = first * STATE_SHARE * stateLines(scale)
        return maxOf(
            level.skyDp.toFloat(),
            when {
                level != Level.NONE -> BUTTONS_DP + first + word + 4f
                turns(level, scale) -> maxOf(first, word)
                else -> first + word
            }
        )
    }

    /** With him gone and the text large, his name and the word of what he does take turns in one place: both would take the answer's room. */
    fun turns(level: Level, scale: Float): Boolean = level == Level.NONE && stateLines(scale) > 1

    /** Large words of what he does ("Tayyar ho raha hoon…") take a second line. */
    fun stateLines(scale: Float): Int = if (scale > 1.35f) 2 else 1

    private const val BUTTONS_DP = 48f
    /** The line of a 20 sp name, and a 14 sp word's share of it. */
    private const val NAME_SP = 27f
    private const val STATE_SHARE = 0.7f

    /** The answer's room: at least this, and at least this while the keyboard is up. */
    const val ROOM_DP = 200f
    const val ROOM_KEYBOARD_DP = 110f
    /** With an answer on the card, at normal text: the chips go under it sooner than it gets less than this. */
    const val ANSWER_DP = 240f
    /** And never less than this with his sky still up, in any window. */
    const val ANSWER_LEAST_DP = 250f
    /** The same over the keyboard. */
    const val ANSWER_KEYBOARD_DP = 160f
    /** An answer's room grows with its text (at 150% the same 200 dp held four lines), but never asks for more than this share of the sheet. */
    const val ROOM_SHARE = 0.5f
    /** More than the room needed before something comes back, so nothing flickers on the edge. */
    const val SLACK_DP = 16f
    /** With less than this left for the answer, the check row too goes under the card. */
    const val CHECK_ROOM_DP = 96f

    /**
     * The level for a sheet [height] dp high now (the keyboard may have taken some) whose fixed parts take [fixed] dp without the band and
     * the chips, the chips [chips] dp. With the [keyboard] up he is never in his full sky. [now]: the level it stands at. [answer]: an answer
     * is on the card, in text [scale] times normal; [whole]: how high its card is when it is a choice to be seen whole (0: any other); [name]: [band]'s.
     */
    fun level(
        height: Float, fixed: Float, chips: Float, keyboard: Boolean, now: Level,
        answer: Boolean = false, scale: Float = 1f, whole: Float = 0f, name: Float = 0f
    ): Level {
        val steps = Level.entries
        val room = if (answer) maxOf(ANSWER_LEAST_DP, minOf(ANSWER_DP * maxOf(1f, scale), height * ROOM_SHARE)) else ROOM_DP
        val need = maxOf(if (!keyboard) room else if (answer) ANSWER_KEYBOARD_DP else ROOM_KEYBOARD_DP, whole)
        val stands = steps.indexOf(now)
        for ((i, l) in steps.withIndex()) {
            if (keyboard && l.chips) continue
            // Coming back up takes a little more than staying.
            if (room(height, fixed, chips, l, scale, name) >= need + (if (i < stands) SLACK_DP else 0f)) return l
        }
        return Level.NONE
    }

    /**
     * The first screen (28 Dec 2026, the owner: one big Hudhud, four buttons, small once there is an answer): how big he stands in
     * the middle of a sheet [height] dp high whose fixed parts take [fixed] dp and chips [chips] dp. 0: no room for it (the
     * keyboard, a small phone, landscape, large text), and the sheet stands as ever.
     */
    fun helloBird(height: Float, fixed: Float, chips: Float, keyboard: Boolean, scale: Float = 1f): Int {
        if (keyboard || scale > HELLO_SCALE) return 0
        return HELLO_BIRDS.firstOrNull { height - fixed - chips - helloBand(it) >= HELLO_ROOM_DP * maxOf(1f, scale) } ?: 0
    }

    /** The first screen's band: the row of buttons, him under it, his ground. */
    fun helloBand(bird: Int): Float = BUTTONS_DP + bird + HELLO_GROUND_DP

    const val HELLO_GROUND_DP = 14
    /** Left under him for the greeting and its line. */
    const val HELLO_ROOM_DP = 130f
    private const val HELLO_SCALE = 1.3f
    private val HELLO_BIRDS = listOf(200, 170)

    /** What [level] leaves for the answer, in text [scale] times normal. */
    fun room(height: Float, fixed: Float, chips: Float, level: Level, scale: Float = 1f, name: Float = 0f): Float =
        height - fixed - band(level, scale, name) - (if (level.chips) chips else 0f)
}
