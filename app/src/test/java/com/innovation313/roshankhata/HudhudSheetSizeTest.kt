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
}
