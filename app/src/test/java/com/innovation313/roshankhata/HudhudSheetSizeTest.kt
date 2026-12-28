package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.HudhudSheetSize
import com.innovation313.roshankhata.ui.HudhudSheetSize.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one height of Hudhud's sheet and what gives way around the answer (22 Dec 2026, BC-1608), for small phones, large text, landscape. */
class HudhudSheetSizeTest {

    /** The sheet's fixed parts (grabber, box) at normal text without his band, and its chips, in dp. */
    private val fixed = 109f
    private val chips = 52f

    @Test
    fun oneHeightBetweenItsLimitsAndNeverPastTheWindow() {
        assertEquals(563.2f, HudhudSheetSize.height(640f), 0.1f)
        assertEquals("a tall phone", 720f, HudhudSheetSize.height(900f), 0.1f)
        assertEquals("a short one", 480f, HudhudSheetSize.height(520f), 0.1f)
        for (w in 200..1000 step 10) assertTrue("$w", HudhudSheetSize.height(w.toFloat()) < w)
    }

    @Test
    fun aSmallPhoneStandsWithHisFullBandAndTheKeyboardTakesTheChips() {
        val h = HudhudSheetSize.height(640f)
        assertEquals(Level.FULL, HudhudSheetSize.level(h, fixed, chips, keyboard = false, now = Level.FULL))
        assertEquals("with an answer too", Level.FULL, HudhudSheetSize.level(h, fixed, chips, keyboard = false, now = Level.FULL, answer = true))
        assertEquals("never the chips' row over a keyboard", Level.CALM, HudhudSheetSize.level(700f, fixed, chips, keyboard = true, now = Level.FULL))
        assertEquals("he is smaller first", Level.LOW, HudhudSheetSize.level(340f, fixed, chips, keyboard = true, now = Level.FULL))
        assertEquals("then the answer has it all", Level.NONE, HudhudSheetSize.level(340f, fixed, chips, keyboard = true, now = Level.FULL, answer = true))
    }

    @Test
    fun largeTextAndLandscapeKeepRoomForTheAnswer() {
        val h = HudhudSheetSize.height(640f)
        assertEquals("150%, an answer", Level.CALM, HudhudSheetSize.level(h, 125.5f, 52f, keyboard = false, now = Level.FULL, answer = true, scale = 1.5f))
        assertEquals("200%, an answer", Level.NONE, HudhudSheetSize.level(h, 136f, 54f, keyboard = false, now = Level.FULL, answer = true, scale = 2f))
        // Landscape: a window 360 dp high.
        for (answer in listOf(false, true)) assertEquals(Level.NONE, HudhudSheetSize.level(HudhudSheetSize.height(360f), fixed, chips, keyboard = false, now = Level.FULL, answer = answer, scale = 1.3f))
    }

    /** Beside him the three buttons, his name and what he does have their room at every text size and in every letter; with him gone they fold to a row. */
    @Test
    fun theBandHoldsItsWords() {
        for (l in Level.values()) for (scale in listOf(0.85f, 1f, 1.3f, 1.5f, 2f)) for (name in listOf(0f, 34f * scale)) {
            val first = maxOf(27f * scale, name)
            val word = first * 0.7f * HudhudSheetSize.stateLines(scale)
            val b = HudhudSheetSize.band(l, scale, name)
            assertTrue("$l $scale $name", b >= l.skyDp && b >= 48f && b >= maxOf(first, word))
            if (l != Level.NONE) assertTrue("$l $scale $name: $b", b >= 48f + first + word)
            else assertTrue("$scale $name: both, or in turns", HudhudSheetSize.turns(l, scale) || b >= first + word)
        }
        assertFalse(HudhudSheetSize.turns(Level.NONE, 1f) || HudhudSheetSize.turns(Level.CALM, 2f))
    }

    @Test
    fun theFirstScreenStandsBigOnlyWithRoom() {
        assertEquals("a tall phone", 200, HudhudSheetSize.helloBird(720f, fixed, 110f, keyboard = false))
        assertEquals("a small one, smaller or as ever", 0, HudhudSheetSize.helloBird(480f, fixed, 110f, keyboard = false))
        assertEquals("over a keyboard", 0, HudhudSheetSize.helloBird(720f, fixed, 110f, keyboard = true))
        assertEquals("large text", 0, HudhudSheetSize.helloBird(720f, fixed, 110f, keyboard = false, scale = 1.5f))
        for (h in 480..720 step 10) {
            val b = HudhudSheetSize.helloBird(h.toFloat(), fixed, 110f, keyboard = false)
            if (b > 0) assertTrue("$h $b", h - fixed - 110f - HudhudSheetSize.helloBand(b) >= HudhudSheetSize.HELLO_ROOM_DP)
        }
    }

    @Test
    fun nothingFlickersOnTheEdge() {
        // Just enough to stay full; one level down it needs a little more to come back.
        val edge = fixed + Level.FULL.skyDp + chips + HudhudSheetSize.ROOM_DP
        assertEquals(Level.FULL, HudhudSheetSize.level(edge, fixed, chips, false, Level.FULL))
        assertEquals(Level.CALM, HudhudSheetSize.level(edge, fixed, chips, false, Level.CALM))
        assertEquals(Level.FULL, HudhudSheetSize.level(edge + HudhudSheetSize.SLACK_DP, fixed, chips, false, Level.CALM))
    }

    /** The parts that do not change with his band, in text [scale], the check row [check] dp: as the sheet of 23 Dec had them, and now. */
    private fun fixedThen(scale: Float, check: Float) = 128f + 52f * scale + check
    // His name's row and the word's line are in the band now; 4 dp stand over the chips.
    private fun fixedNow(scale: Float, check: Float) = fixedThen(scale, check) - (4f + maxOf(48f, 27f * scale)) - (4f + 19f * scale) + 4f
    private fun chipsOf(scale: Float) = 4f + maxOf(48f, 12f + 19f * scale)

    @Test
    fun everyPhoneAndTextSizeGivesTheAnswerAThirdOfTheSheetOrHeIsGone() {
        for (window in 560..900 step 20) for (scale in listOf(0.85f, 1f, 1.5f, 2f)) for (check in listOf(0f, 56f)) {
            val h = HudhudSheetSize.height(window.toFloat())
            val f = fixedNow(scale, check)
            val l = HudhudSheetSize.level(h, f, chipsOf(scale), false, Level.CALM, answer = true, scale = scale)
            assertTrue("$window $scale $check $l", l == Level.NONE || HudhudSheetSize.room(h, f, chipsOf(scale), l, scale) * 3 >= h)
        }
    }

    @Test
    fun aChoiceIsShownWholeAndNothingFlickersWithAnAnswerEither() {
        val h = HudhudSheetSize.height(720f)
        assertEquals("a high card of choices takes his room", Level.NONE, HudhudSheetSize.level(h, fixed, chips, false, Level.CALM, answer = true, whole = 450f))
        for (f in 40..500 step 5) for (scale in listOf(1f, 1.5f, 2f)) for (from in Level.values()) {
            val once = HudhudSheetSize.level(h, f.toFloat(), chips, false, from, answer = true, scale = scale)
            assertEquals("$f $scale $from", once, HudhudSheetSize.level(h, f.toFloat(), chips, false, once, answer = true, scale = scale))
        }
    }

    /** The look before 23 Dec, its sums as they were: a sky of 112 dp with the chips' row, 80 dp without it, or none; 200 dp for the answer, 110 over the keyboard. */
    private fun roomThen(h: Float, f: Float, c: Float, keyboard: Boolean): Float {
        val need = if (keyboard) 110f else 200f
        if (!keyboard && h - f - 112f - c >= need) return h - f - 112f - c
        return if (h - f - 80f >= need) h - f - 80f else h - f
    }

    /**
     * No phone gives an answer less room than before, but where it has a full 240 dp and the chips it used to lose. At 200% text his larger words may take
     * 6 dp of it, a seventh of one line there.
     */
    @Test
    fun noPhoneGivesAnAnswerLessThanBefore() {
        for (window in 300..900 step 4) for (scale in listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f, 2f)) for (check in listOf(0f, 56f)) for (keyboard in listOf(false, true)) {
            val h = HudhudSheetSize.height(window.toFloat())
            val c = chipsOf(scale)
            val before = roomThen(h, fixedThen(scale, check), c, keyboard)
            val level = HudhudSheetSize.level(h, fixedNow(scale, check), c, keyboard, Level.CALM, answer = true, scale = scale)
            val now = HudhudSheetSize.room(h, fixedNow(scale, check), c, level, scale)
            val spare = if (scale >= 2f) 6.1f else 0.1f
            assertTrue("$window dp, text $scale, check $check, keyboard $keyboard: $before -> $now", now >= before - spare || (level.chips && now >= HudhudSheetSize.ANSWER_DP))
        }
    }
}
