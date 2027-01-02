package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.HudhudSheetSize
import com.innovation313.roshankhata.ui.HudhudSheetSize.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one height of Hudhud's sheet and what gives way around the answer (22 Dec 2026, BC-1608), for small phones, large text, landscape. */
class HudhudSheetSizeTest {

    /** The sheet's fixed parts (grabber, the top row, box) at normal text without him, and its chips, in dp. */
    private val fixed = 157f
    private val chips = 52f

    @Test
    fun oneHeightBetweenItsLimitsAndNeverPastTheWindow() {
        assertEquals(601.6f, HudhudSheetSize.height(640f), 0.1f)
        assertEquals("a tall phone", 800f, HudhudSheetSize.height(900f), 0.1f)
        assertEquals("a short one", 480f, HudhudSheetSize.height(500f), 0.1f)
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
        assertEquals("150%, an answer", Level.CALM, HudhudSheetSize.level(h, 173.5f, 52f, keyboard = false, now = Level.FULL, answer = true, scale = 1.5f))
        assertEquals("200%, an answer: he is small, and it has its room", Level.CALM, HudhudSheetSize.level(h, 200f, 54f, keyboard = false, now = Level.FULL, answer = true, scale = 2f))
        // Landscape: a window 360 dp high.
        for (answer in listOf(false, true)) assertEquals(Level.NONE, HudhudSheetSize.level(HudhudSheetSize.height(360f), fixed, chips, keyboard = false, now = Level.FULL, answer = answer, scale = 1.3f))
    }

    /** The rows to choose from (2 Jan 2027) are seen whole: he is smaller, then gone, before one of them is cut. */
    @Test
    fun heGivesWayToTheRowsToChooseFrom() {
        val h = HudhudSheetSize.height(780f)
        // No chips stand with the rows. A heading, its line, three rows and "none of these" at normal text, then at 150% and 200%.
        for ((rows, scale) in listOf(330f to 1f, 430f to 1.5f, 560f to 2f)) {
            val level = HudhudSheetSize.level(h, fixed, 0f, keyboard = false, now = Level.FULL, answer = true, scale = scale, whole = rows)
            val place = HudhudSheetSize.place(h, fixed, 0f, level, rows, 0f, keyboard = false)
            assertTrue("$rows: the rows and he fit, or he is gone", rows + place.sky <= h - fixed || place.bird == 0)
        }
        assertTrue("at normal text he stands and points", HudhudSheetSize.level(h, fixed, 0f, keyboard = false, now = Level.FULL, answer = true, whole = 330f).birdDp > 0)
        for (small in listOf(480f, 352f)) assertEquals("a short window", Level.NONE, HudhudSheetSize.level(small, fixed, 0f, keyboard = false, now = Level.FULL, answer = true, whole = 330f))
    }

    /** The top row is no part of him any more: his place is him alone, his crest and the ground under him inside it. */
    @Test
    fun hisPlaceHoldsHim() {
        for (l in Level.values()) {
            assertEquals("$l", l.birdDp > 0, l.skyDp > 0)
            if (l.birdDp > 0) assertTrue("$l", l.skyDp >= l.birdDp * 460 / 512 + l.groundDp)
        }
        assertEquals(0, HudhudSheetSize.sky(0))
        assertEquals(1, HudhudSheetSize.stateLines(1f)); assertEquals(2, HudhudSheetSize.stateLines(1.5f))
    }

    /** His film (31 Dec 2026): big with a greeting, smaller over a figure, small with a list, and never over the card. */
    @Test
    fun heIsAsBigAsTheCardLeavesRoomFor() {
        val h = HudhudSheetSize.height(780f)
        fun bird(holds: Float, level: Level = Level.FULL, keyboard: Boolean = false, width: Float = 360f) = HudhudSheetSize.bird(h, fixed, chips, level, holds, keyboard, width)
        val hello = bird(90f); val figure = bird(210f); val list = bird(600f, Level.LOW)
        assertTrue("a greeting $hello", hello >= 340)
        assertTrue("a figure $figure", figure in 240 until hello)
        assertEquals("a list", Level.LOW.birdDp, list)
        assertEquals("over the keyboard he stays small", 130, bird(40f, Level.CALM, keyboard = true))
        assertTrue("never wider than the page", bird(40f, width = 320f) <= 320)
        assertEquals("gone is gone", 0, bird(0f, Level.NONE))
        for (window in 560..900 step 20) for (holds in 0..700 step 10) for (l in Level.values()) {
            val sheet = HudhudSheetSize.height(window.toFloat())
            val b = HudhudSheetSize.bird(sheet, fixed, chips, l, holds.toFloat(), false)
            if (b > l.birdDp) assertTrue("$window $holds $l $b", sheet - fixed - (if (l.chips) chips else 0f) - HudhudSheetSize.sky(b) >= holds)
        }
    }

    /** BC-3920: at every phone and card the words are whole where they can be, and chips are never cut by him. */
    @Test
    fun theWordsStandWholeAndHeHasTheRest() {
        for (window in 480..900 step 20) for (card in 40..520 step 10) for (under in listOf(0f, 56f, 104f)) for (l in Level.values()) {
            val h = HudhudSheetSize.height(window.toFloat())
            val free = h - fixed - (if (l.chips) chips else 0f)
            val p = HudhudSheetSize.place(h, fixed, chips, l, card.toFloat(), under, false)
            val at = "$window $card $under $l: ${p.bird} ${p.sky}"
            assertTrue("$at: he is out of his place", p.sky >= HudhudSheetSize.sky(p.bird))
            if (card <= free) assertTrue("$at: the card is cut", card + p.sky <= free + 0.01f)
            // Whole with the card, or wholly under the edge (he, or nobody, is there); a chip half over his crest is what this is for.
            val seen = free - p.sky - card
            if (p.bird > 0 && card <= free && under > 0f) assertTrue("$at: chips cut at $seen", seen >= under - 0.01f || seen <= 0.01f)
        }
        // The owner's own cases on a 360 x 640 phone with three buttons under it: a greeting with its four questions, "which Saleem?" with its choices.
        val h = HudhudSheetSize.height(568f)
        assertTrue(HudhudSheetSize.place(h, fixed, chips, Level.CALM, 120f, 104f, false).bird >= 100)
        assertTrue(HudhudSheetSize.place(h, fixed, chips, Level.CALM, 300f, 0f, false).let { it.bird > 0 && 300f + it.sky <= h - fixed })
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
    // The word of what he does stands in the buttons' own row; 4 dp stand over the chips.
    private fun fixedNow(scale: Float, check: Float) = fixedThen(scale, check) - (4f + maxOf(48f, 27f * scale)) - (4f + 19f * scale) + maxOf(48f, 19f * scale * HudhudSheetSize.stateLines(scale)) + 4f
    private fun chipsOf(scale: Float) = 4f + maxOf(48f, 12f + 19f * scale)

    @Test
    fun everyPhoneAndTextSizeGivesTheAnswerAThirdOfTheSheetOrHeIsGone() {
        for (window in 560..900 step 20) for (scale in listOf(0.85f, 1f, 1.5f, 2f)) for (check in listOf(0f, 56f)) {
            val h = HudhudSheetSize.height(window.toFloat())
            val f = fixedNow(scale, check)
            val l = HudhudSheetSize.level(h, f, chipsOf(scale), false, Level.CALM, answer = true, scale = scale)
            assertTrue("$window $scale $check $l", l == Level.NONE || HudhudSheetSize.room(h, f, chipsOf(scale), l) * 3 >= h)
        }
    }

    @Test
    fun aChoiceIsShownWholeAndNothingFlickersWithAnAnswerEither() {
        val h = HudhudSheetSize.height(720f)
        assertEquals("a high card of choices takes his room", Level.NONE, HudhudSheetSize.level(h, fixed, chips, false, Level.CALM, answer = true, whole = 500f))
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
            val now = HudhudSheetSize.room(h, fixedNow(scale, check), c, level)
            val spare = if (scale >= 2f) 6.1f else 0.1f
            assertTrue("$window dp, text $scale, check $check, keyboard $keyboard: $before -> $now", now >= before - spare || (level.chips && now >= HudhudSheetSize.ANSWER_DP))
        }
    }

    /**
     * The owner's phone, 31 Dec 2026 (BC-3947): the page shook for as long as he said his greeting. The page is worked out again and again as the
     * sheet does it, the buttons following the answer; it must come to rest in every window, with "Stop" among them or not.
     */
    @Test fun `while he speaks his greeting the page comes to rest, in every window`() {
        fun rests(high: Float, fixed: Float, card: Float, asOnTheOwnersPhone: Boolean): Boolean {
            var first = true; val seen = ArrayList<Pair<Boolean, Int>>()
            repeat(12) {
                // three lines on the first screen with "Stop", two on any other
                val now = 4f + 48f * (if (first && asOnTheOwnersPhone) 3 else 2)
                val rows = if (asOnTheOwnersPhone) now else 100f
                val bird = HudhudSheetSize.place(high, fixed, rows, HudhudSheetSize.Level.FULL, card, 0f, false).bird
                first = if (asOnTheOwnersPhone) bird >= 150 else HudhudSheetSize.first(high, fixed, 100f, card, false, 360f, 150)
                seen += first to bird
            }
            return seen.takeLast(4).toSet().size == 1
        }
        var shook = 0
        for (high in 480..800 step 8) for (card in 120..420 step 6) for (fixed in listOf(150f, 170f, 190f)) {
            if (!rests(high.toFloat(), fixed, card.toFloat(), true)) shook++
            assertTrue("$high $fixed $card", rests(high.toFloat(), fixed, card.toFloat(), false))
        }
        assertTrue("the old rule did shake: $shook", shook > 0)
    }

    @Test fun `on the first screen Stop takes the place of More, and the page keeps still while the owner speaks`() {
        val sheet = listOf("src/main/java/com/innovation313/roshankhata/ui/HudhudSheet.kt", "app/src/main/java/com/innovation313/roshankhata/ui/HudhudSheet.kt").map { java.io.File(it) }.first { it.isFile }.readText()
        assertTrue(sheet.substringAfter("private fun drawFirstChips(").substringBefore("private fun moreQuestions()").contains("(stopChip ?: chipView("))
        assertTrue(sheet.substringAfter("private fun fit() {").substringBefore("private fun grows(").contains("if (liveOn && banded && birdNow > 0 && live.height <= answerFrame.height) return"))
        for (act in listOf("private fun fly()", "private fun cross(", "private fun stroll("))
            assertTrue(act, sheet.substringAfter(act).substringBefore("ValueAnimator").contains("reverent()"))
        assertTrue(sheet.substringAfter("private fun tapped()").substringBefore("private fun held()").let { it.indexOf("reverent()") in 1 until it.indexOf("else cross()") })
    }
}
