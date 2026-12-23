package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.HudhudSheetSize
import com.innovation313.roshankhata.ui.HudhudSheetSize.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one height of Hudhud's sheet and what gives way around the answer (22 Dec 2026, BC-1608), for small phones, large text, landscape. */
class HudhudSheetSizeTest {

    /** The sheet's fixed parts (grabber, name row, word line, box) at normal text, and its chips, in dp. */
    private val fixed = 180f
    private val chips = 52f

    @Test
    fun oneHeightBetweenItsLimitsAndNeverPastTheWindow() {
        assertEquals(563.2f, HudhudSheetSize.height(640f), 0.1f)
        assertEquals("a tall phone", 720f, HudhudSheetSize.height(900f), 0.1f)
        assertEquals("a short one", 480f, HudhudSheetSize.height(520f), 0.1f)
        for (w in 200..1000 step 10) assertTrue("$w", HudhudSheetSize.height(w.toFloat()) < w)
    }

    @Test
    fun aSmallPhoneStandsWithHisFullSkyAndTheKeyboardLowersIt() {
        val h = HudhudSheetSize.height(640f)
        assertEquals(Level.FULL, HudhudSheetSize.level(h, fixed, chips, keyboard = false, now = Level.FULL))
        assertEquals(Level.LOW, HudhudSheetSize.level(400f, fixed, chips, keyboard = true, now = Level.FULL))
        assertEquals("never the full sky over a keyboard", Level.LOW, HudhudSheetSize.level(700f, fixed, chips, keyboard = true, now = Level.FULL))
    }

    @Test
    fun largeTextAndLandscapeKeepRoomForTheAnswer() {
        // Text at 200%: the fixed parts and the chips grow; the sky and the chips give way to the answer.
        assertEquals(Level.LOW, HudhudSheetSize.level(HudhudSheetSize.height(640f), 270f, 84f, keyboard = false, now = Level.FULL))
        // Landscape: a window 360 dp high.
        assertEquals(Level.NONE, HudhudSheetSize.level(HudhudSheetSize.height(360f), fixed, chips, keyboard = false, now = Level.FULL))
    }

    @Test
    fun nothingFlickersOnTheEdge() {
        // Just enough to stay full; one level down it needs a little more to come back.
        val edge = fixed + Level.FULL.skyDp + chips + HudhudSheetSize.ROOM_DP
        assertEquals(Level.FULL, HudhudSheetSize.level(edge, fixed, chips, false, Level.FULL))
        assertEquals(Level.LOW, HudhudSheetSize.level(edge, fixed, chips, false, Level.LOW))
        assertEquals(Level.FULL, HudhudSheetSize.level(edge + HudhudSheetSize.SLACK_DP, fixed, chips, false, Level.LOW))
    }

    /** BC-2746: with an answer on the card the room is the answer's: a lower sky, and room that grows with the text. */
    @Test
    fun anAnswerHasMoreRoomAndMoreStillInLargeText() {
        fun room(h: Float, f: Float, c: Float, l: Level) = HudhudSheetSize.room(h, f, c, l)
        val h = HudhudSheetSize.height(720f)
        val now = HudhudSheetSize.level(h, fixed, chips, false, Level.FULL, answer = true)
        assertEquals(Level.CALM, now)
        assertEquals(48f, room(h, fixed, chips, now) - room(h, fixed, chips, Level.FULL), 0.01f)
        // 150%: the fixed parts and the chips are higher; before, the answer kept 200 dp and four lines.
        val large = HudhudSheetSize.level(h, 215f, 60f, false, Level.CALM, answer = true, scale = 1.5f)
        assertEquals(Level.SMALL, large)
        assertTrue("${room(h, 215f, 60f, large)}", room(h, 215f, 60f, large) >= 300f)
        // The opening card stands as it always did.
        assertEquals(Level.FULL, HudhudSheetSize.level(h, fixed, chips, false, Level.FULL, answer = false, scale = 1.5f))
    }

    @Test
    fun everyPhoneAndTextSizeGivesTheAnswerAThirdOfTheSheetOrTheSkyIsGone() {
        for (window in 560..900 step 20) for (scale in listOf(0.85f, 1f, 1.5f, 2f)) for (check in listOf(0f, 56f)) {
            val h = HudhudSheetSize.height(window.toFloat())
            val f = 128f + 52f * scale + check
            val l = HudhudSheetSize.level(h, f, 52f * scale, false, Level.CALM, answer = true, scale = scale)
            assertTrue("$window $scale $check $l", l == Level.NONE || HudhudSheetSize.room(h, f, 52f * scale, l) * 3 >= h)
        }
    }

    @Test
    fun aChoiceIsShownWholeAndNothingFlickersWithAnAnswerEither() {
        val h = HudhudSheetSize.height(720f)
        assertEquals("a high card of choices takes the sky's room", Level.NONE, HudhudSheetSize.level(h, fixed, chips, false, Level.CALM, answer = true, whole = 390f))
        for (f in 100..500 step 5) for (scale in listOf(1f, 1.5f, 2f)) for (from in Level.values()) {
            val once = HudhudSheetSize.level(h, f.toFloat(), chips, false, from, answer = true, scale = scale)
            assertEquals("$f $scale $from", once, HudhudSheetSize.level(h, f.toFloat(), chips, false, once, answer = true, scale = scale))
        }
    }

    /** No phone gives an answer less room than before the look of 23 Dec, but where it has a full 240 dp and the chips it used to lose. */
    @Test
    fun noPhoneGivesAnAnswerLessThanBefore() {
        for (window in 300..900 step 4) for (scale in listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f, 2f)) for (check in listOf(0f, 56f)) for (keyboard in listOf(false, true)) {
            val h = HudhudSheetSize.height(window.toFloat())
            val f = 128f + 52f * scale + check
            val c = 4f + maxOf(48f, 12f + 19f * scale)
            val before = HudhudSheetSize.room(h, f, c, HudhudSheetSize.level(h, f, c, keyboard, Level.FULL))
            val level = HudhudSheetSize.level(h, f, c, keyboard, Level.CALM, answer = true, scale = scale)
            val now = HudhudSheetSize.room(h, f, c, level)
            assertTrue("$window dp, text $scale, check $check, keyboard $keyboard: $before -> $now", now >= before || (level.chips && now >= HudhudSheetSize.ANSWER_DP))
        }
    }
}
