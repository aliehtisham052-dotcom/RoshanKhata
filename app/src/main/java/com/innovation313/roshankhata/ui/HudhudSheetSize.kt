package com.innovation313.roshankhata.ui

/**
 * The size of Hudhud's sheet (22 Dec 2026, BC-1608; the owner's recording: every line that came or went moved the whole sheet, him and the
 * handle with it). One height from opening to closing; only the answer scrolls. What is not the answer gives way when the answer would be
 * left with too little: first the chips go in under it, then he is smaller, then he goes. Since 31 Dec 2026 he stands under the answer in the
 * middle, as in his film, and is as big as the card leaves room for ([bird]). Pure, in dp: HudhudSheetSizeTest holds it for small phones,
 * large text and landscape. The phone's alone (the computer has a window of its own).
 */
object HudhudSheetSize {

    const val SHARE = 0.94f
    const val MIN_DP = 480f
    const val MAX_DP = 800f
    /** Left above the sheet where the window is shorter than [MIN_DP] (landscape, split screen). */
    const val TOP_GAP_DP = 8f

    /** The sheet's height in a window [window] dp high. */
    fun height(window: Float): Float = (window * SHARE).coerceIn(MIN_DP, MAX_DP).coerceAtMost((window - TOP_GAP_DP).coerceAtLeast(0f))

    /**
     * The least that stands around the answer. [birdDp]: the smallest he is there (0: he is gone). [chips]: they stand in their own row over
     * the box; without it they stand under the card, inside the scroll, never gone (23 Dec 2026, BC-2746). First the chips go in, then he is
     * smaller, then he goes; the words are never made smaller for him.
     */
    enum class Level(val birdDp: Int, val chips: Boolean) {
        FULL(116, true),
        CALM(80, false),
        LOW(66, false),
        NONE(0, false);

        val groundDp: Int get() = ground(birdDp)
        val skyDp: Int get() = sky(birdDp)
    }

    /** What stands under his square: the half of his shadow that is before him. */
    fun ground(bird: Int): Int = if (bird <= 0) 0 else maxOf(8, (bird * 12 + 99) / 100)

    /** The room he takes: his square without the empty air over his crest, and the ground under it. */
    fun sky(bird: Int): Int = if (bird <= 0) 0 else (bird * CREST + 99) / 100 + ground(bird)

    /** Of his square, in hundredths: from its foot to over his crest as he stands (50 of 512 are empty over it). */
    private const val CREST = 92

    /** From this text size on, words have the room before balance has. */
    const val LARGE = 1.6f

    /** Large words of what he does ("Tayyar ho raha hoon…") take a second line. */
    fun stateLines(scale: Float): Int = if (scale > 1.35f) 2 else 1

    /** The answer's room: at least this, and at least this while the keyboard is up. */
    const val ROOM_DP = 200f
    const val ROOM_KEYBOARD_DP = 110f
    /** With an answer on the card, at normal text: the chips go under it sooner than it gets less than this. */
    const val ANSWER_DP = 240f
    /** And never less than this with him still there, in any window. */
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
     * The level for a sheet [height] dp high now (the keyboard may have taken some) whose fixed parts take [fixed] dp without him and the
     * chips, the chips [chips] dp. With the [keyboard] up the chips have no row. [now]: the level it stands at. [answer]: an answer is on the
     * card, in text [scale] times normal; [whole]: how high its card is when it is a choice to be seen whole (0: any other).
     */
    fun level(
        height: Float, fixed: Float, chips: Float, keyboard: Boolean, now: Level,
        answer: Boolean = false, scale: Float = 1f, whole: Float = 0f
    ): Level {
        val steps = Level.entries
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
    fun room(height: Float, fixed: Float, chips: Float, level: Level): Float =
        height - fixed - level.skyDp - (if (level.chips) chips else 0f)

    /**
     * How big he stands: never less than [level]'s own, and bigger where the card, [holds] dp high, leaves the room; so a greeting has him
     * big, a figure smaller, a long list smallest. In steps, so a line more or less seldom changes him. Over the [keyboard] he stays small,
     * and he is never wider than the page, [width] dp.
     */
    fun bird(height: Float, fixed: Float, chips: Float, level: Level, holds: Float, keyboard: Boolean, width: Float = 360f): Int {
        if (level.birdDp == 0) return 0
        val most = if (keyboard) KEYBOARD_BIRD_DP else BIRDS.first()
        val free = height - fixed - (if (level.chips) chips else 0f) - holds - CLEAR_DP
        return BIRDS.firstOrNull { it in (level.birdDp + 1)..most && it <= width && sky(it) <= free } ?: level.birdDp
    }

    /**
     * Whether the first screen, with its four buttons in two [rows] dp high, has room for him at [least] dp over a greeting [card] dp high. It
     * asks nothing of what stands there now: on 31 Dec 2026 the answer hung on the height of the buttons and the buttons on the answer, so
     * with "Stop" among them the whole page went to and fro between the two until he had said his greeting (BC-3947).
     */
    fun first(height: Float, fixed: Float, rows: Float, card: Float, keyboard: Boolean, width: Float, least: Int): Boolean =
        !keyboard && level(height, fixed, rows, false, Level.FULL).let { it.chips && place(height, fixed, rows, it, card, 0f, false, width).bird >= least }

    /** How big he stands, and how high his place is, in dp. */
    class Place(val bird: Int, val sky: Float)

    /**
     * What stands first is the words (31 Dec 2026, BC-3920, the first real pictures: chips and a second "Saleem" cut in half over his head):
     * the [card] and, where they stand under it ([under] dp; 0: they are not there), the chips are whole, and he has the rest. Where that is
     * too little for him with the chips, they wait whole below the edge, a scroll away, never half in sight. Where the card is whole only
     * without him he goes. A card longer than the whole room scrolls over him, small.
     */
    fun place(height: Float, fixed: Float, chips: Float, level: Level, card: Float, under: Float, keyboard: Boolean, width: Float = 360f): Place {
        val free = height - fixed - (if (level.chips) chips else 0f)
        // Without him the chips under a card that fits are cut by nothing but the edge, as on any page that scrolls.
        if (level.birdDp == 0) return Place(0, 0f)
        /** The size [level] gives him over so high a page, or the least of all where only that leaves it whole. */
        fun over(high: Float) = bird(height, fixed, chips, level, high, keyboard, width).let { if (high + sky(it) <= free) it else Level.LOW.birdDp }
        val both = over(card + under)
        if (card + under + sky(both) <= free) return Place(both, sky(both).toFloat())
        val alone = over(card)
        return when {
            card + sky(alone) <= free -> Place(alone, if (under > 0f) maxOf(sky(alone).toFloat(), free - card) else sky(alone).toFloat())
            card <= free -> Place(0, 0f)
            else -> Place(level.birdDp, level.skyDp.toFloat())
        }
    }

    private val BIRDS = listOf(360, 340, 320, 300, 270, 240, 225, 210, 195, 180, 165, 150, 140, 130, 120, 110, 100)
    private const val KEYBOARD_BIRD_DP = 130
    /** Between the card and his crest. */
    private const val CLEAR_DP = 12f
}
