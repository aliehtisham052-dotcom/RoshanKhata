package com.innovation313.roshankhata.data

/**
 * Hudhud's pictures (24 Dec 2026): the owner's own, each the whole bird, on one body and one pair of feet (scripts/bird/build_looks.py cuts them out and
 * measures them). No wing is cut off and laid on any more: a wing opens and folds through pictures of it half way ([HudhudActing] goes from one to the
 * next). [x], [y], [w], [h]: its place in the 512 x 512 drawing. [bend], [dx], [dy]: how the head stands against the straight one, in degrees and px, so
 * that one head can lean over into the other while they change. [free]: nothing but the head is up there, so it may nod. [straight]: the
 * head of [STAND] itself, which the shut eyes and the opening beak are drawn for. The files are assets/hudhud/bird, the phone's and the computer's.
 */
enum class HudhudPicture(
    val x: Float, val y: Float, val w: Float, val h: Float, val bend: Float = 0f, val dx: Float = 0f, val dy: Float = 0f, val free: Boolean = false, val straight: Boolean = false
) {
    STAND(80.46f, 51.20f, 276.11f, 450.74f, free = true, straight = true),
    SALAAM(80.46f, 55.77f, 275.20f, 446.17f, 15.3f, -2.9f, 4.3f, free = true),
    READ(79.54f, 73.14f, 304.46f, 428.80f, 32.2f, -1.0f, 10.3f, free = true),
    COUNT(79.54f, 56.69f, 309.03f, 445.26f, 14.8f, -11.6f, 7.8f, free = true),
    PUZZLED(80.46f, 101.49f, 246.86f, 400.46f, -39.7f, 2.9f, 10.8f, free = true),
    BYE(27.43f, 51.20f, 329.14f, 450.74f, straight = true),
    GLAD(16.46f, 51.20f, 481.83f, 450.74f),
    PONDER(80.46f, 128.91f, 282.51f, 373.03f, -16.0f, 16.3f, -17.3f, free = true),
    SHOW(80.46f, 51.20f, 395.89f, 450.74f, straight = true),
    LISTEN(79.54f, 56.69f, 285.26f, 444.34f, dx = 28f, dy = 1f),
    WARN(80.46f, 114.29f, 277.03f, 387.66f, free = true, straight = true),
    SOFT(80.46f, 126.17f, 275.20f, 375.77f, 5.9f, -1.3f, 4.5f, free = true),
    LIFT(80.46f, 51.20f, 276.11f, 450.74f, free = true, straight = true),
    LIFTED(80.46f, 51.20f, 276.11f, 450.74f, free = true, straight = true),
    TURNED(80.46f, 51.20f, 276.11f, 450.74f, free = true, straight = true),
    HALF(60.34f, 51.20f, 397.71f, 450.74f, free = true, straight = true),
    LEVEL(0.91f, 51.20f, 511.09f, 450.74f, straight = true),
    FRONT(168.23f, 52.11f, 181.03f, 448.91f),
    SIDE(25.60f, 48.46f, 373.03f, 452.57f),
    BACK(193.83f, 42.97f, 153.60f, 468.11f),
    BEHIND(66.74f, 44.80f, 297.14f, 456.23f),
    HALF_NEAR(60.34f, 51.20f, 296.23f, 450.74f, free = true, straight = true),
    LEVEL_NEAR(0.91f, 51.20f, 355.66f, 450.74f, straight = true),
    EYE(236.80f, 152.69f, 86.86f, 60.34f),
    /** The two shut eyes of [LISTEN] (scripts/bird/listen_from_white.py): he blinks while he listens too. */
    LISTEN_SHUT(273.37f, 182.86f, 66.74f, 33.83f),
    BEAK_HALF(250.51f, 199.31f, 106.06f, 51.20f),
    BEAK_OPEN(250.51f, 199.31f, 106.97f, 51.20f),
    SOFT_HALF(80.46f, 126.17f, 277.94f, 375.77f, 5.9f, -1.3f, 4.5f, free = true),
    SOFT_OPEN(80.46f, 126.17f, 278.86f, 375.77f, 5.9f, -1.3f, 4.5f, free = true),
    SALAAM_HALF(80.46f, 55.77f, 279.77f, 446.17f, 15.3f, -2.9f, 4.3f, free = true),
    SALAAM_OPEN(80.46f, 55.77f, 279.77f, 446.17f, 15.3f, -2.9f, 4.3f, free = true);

    val file: String get() = "hudhud/bird/" + name.lowercase() + ".webp"

    companion object {
        /** The middle of his body, which he turns about. */
        const val MIDDLE = 272f
    }
}

/** The pictures drawn over a picture: which shut eyes and which beak go with it now, or the whole picture that stands in for it while it speaks. */
object HudhudFace {
    /** [p] itself, or the one that has its beak open for [beak] (a bent head has its own). */
    fun speaking(p: HudhudPicture, beak: Int): HudhudPicture = when {
        beak == 0 -> p
        p == HudhudPicture.SOFT -> if (beak == 1) HudhudPicture.SOFT_HALF else HudhudPicture.SOFT_OPEN
        p == HudhudPicture.SALAAM -> if (beak == 1) HudhudPicture.SALAAM_HALF else HudhudPicture.SALAAM_OPEN
        else -> p
    }

    /** The beak laid on [p], or null: it is shut, or [p] has none of its own. */
    fun beak(p: HudhudPicture, beak: Int): HudhudPicture? = if (beak == 0 || !p.straight) null else if (beak == 1) HudhudPicture.BEAK_HALF else HudhudPicture.BEAK_OPEN

    /** The eyes shut by [lid] on [p]: only the open face of the straight head has them, not the grave one. */
    fun lids(p: HudhudPicture, lid: Float): Boolean = lid > 0f && (p == HudhudPicture.LISTEN || p.straight && p != HudhudPicture.WARN)

    /** The shut eyes that are drawn over [p]. */
    fun shut(p: HudhudPicture): HudhudPicture = if (p == HudhudPicture.LISTEN) HudhudPicture.LISTEN_SHUT else HudhudPicture.EYE

    /** The turn's own pictures: read only when it is asked for. */
    val TURN: List<HudhudPicture> = listOf(HudhudPicture.FRONT, HudhudPicture.SIDE, HudhudPicture.BACK, HudhudPicture.BEHIND)

    /** The rest, in the order he needs them: how he stands, blinks and speaks, what he does with a question, then the wings. */
    val FIRST: List<HudhudPicture> = run {
        val soon = listOf(HudhudPicture.STAND, HudhudPicture.EYE, HudhudPicture.BEAK_HALF, HudhudPicture.BEAK_OPEN, HudhudPicture.LISTEN, HudhudPicture.PONDER, HudhudPicture.READ, HudhudPicture.COUNT, HudhudPicture.PUZZLED)
        soon + HudhudPicture.entries.filter { it !in soon && it !in TURN }
    }
}
