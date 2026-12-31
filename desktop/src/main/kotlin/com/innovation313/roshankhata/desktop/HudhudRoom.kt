package com.innovation313.roshankhata.desktop

/**
 * Where everything stands in Hudhud's panel (31 Dec 2026, the film the owner approved): the words at the top, he under them on his ground, the
 * chips under him, the box to type in at the foot. The words take what they need first; he is as big as what is left allows, and is not there
 * when that is too little, so he is never over a name or a figure. Pure, so it is tested without a window (HudhudRoomTest).
 */
object HudhudRoom {

    /** His sizes, in dp: in steps, so a line more or less seldom changes him. */
    val BIRDS = listOf(300, 270, 240, 210, 180, 150, 130, 100, 84, 66)

    /** Between the words and his crest. */
    const val CLEAR_DP = 8

    /** The widest the words, the chips and the box are; a wider panel leaves the page at both sides. */
    const val WIDEST_DP = 480

    /** The most of the panel's height the chips take; more of them scroll. */
    const val CHIPS_SHARE = 0.4f

    /** His feet's row in his square, as a part of it (the drawing's own: 499 of 512). */
    const val SOLE = 499f / 512f

    /** The half of his shadow that lies before him. */
    fun ground(bird: Int): Int = if (bird <= 0) 0 else maxOf(8, bird * 12 / 100)

    /** The room he takes: his square, his ground, a breath over his crest. */
    fun takes(bird: Int): Int = if (bird <= 0) 0 else bird + ground(bird) + CLEAR_DP

    /** How big he stands in [free] dp of height on a page [wide] dp wide; 0: there is no room for him. */
    fun bird(free: Float, wide: Float): Int = BIRDS.firstOrNull { takes(it) <= free && it <= wide * 0.8f } ?: 0

    /** Whether the chips stand in their own row, in a panel [height] dp high at text [scale] times normal; else they go under the answer and scroll with it. */
    fun chipsStand(height: Float, scale: Float): Boolean = height >= 380f * maxOf(1f, scale)

    /** What is left for the words, in px. */
    fun words(high: Int, head: Int, chips: Int, foot: Int): Int = (high - head - chips - foot).coerceAtLeast(0)

    /** The panel's places, in px from its top; [side] 0: he is not there. */
    data class Places(val words: Int, val birdTop: Int, val side: Int, val chips: Int, val foot: Int) {
        /** The line his feet are on. */
        val sole: Float get() = birdTop + side * SOLE
    }

    /** The places in a panel [wide] by [high] px, [dp] px to a dp, whose parts are so many px high. */
    fun lay(wide: Int, high: Int, dp: Float, head: Int, words: Int, chips: Int, foot: Int): Places {
        val footAt = maxOf(high - foot, head)
        val chipsAt = maxOf(footAt - chips, head)
        val bird = bird((chipsAt - head - words) / dp, wide / dp)
        val side = (bird * dp).toInt()
        return Places(head, chipsAt - (ground(bird) * dp).toInt() - side, side, chipsAt, footAt)
    }
}
