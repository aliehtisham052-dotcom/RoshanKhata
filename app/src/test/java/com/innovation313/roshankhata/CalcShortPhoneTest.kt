package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.CalcRoom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-187: on a short phone the display keeps its room and the keys take what is left. */
class CalcShortPhoneTest {

    /** 360 x 640 dp, three-button bar: toolbar 56, bars 72, actions 58, the display's margin 14, the pad's padding 20. */
    private val shortRoom = 640f - 56f - 72f - 58f - 14f - 20f

    @Test fun `the display has its 72 dp on a 360 x 640 phone`() {
        val side = CalcRoom.keySide(85f, 640f, shortRoom)
        assertTrue("keys stay easy to hit: $side", side >= 48f)
        assertTrue(shortRoom - CalcRoom.padHeight(side) >= CalcRoom.DISPLAY_MIN - 0.01f)
    }

    @Test fun `a tall phone's keys are as wide as their column`() {
        val room = 800f - 56f - 48f - 58f - 34f
        assertEquals(77f, CalcRoom.keySide(85f, 800f, room), 0.01f)
    }

    @Test fun `on its side a key is never too small to draw`() {
        assertEquals(CalcRoom.KEY_MIN, CalcRoom.keySide(180f, 360f, 150f), 0.01f)
    }

    @Test fun `the last sums show only where there is room for them`() {
        assertEquals(0, CalcRoom.historyLines(56f, 22f, 54f, 24f))
        assertEquals(1, CalcRoom.historyLines(120f, 36f, 54f, 24f))
        assertEquals(3, CalcRoom.historyLines(300f, 36f, 54f, 24f))
    }

    @Test fun `the layout asks for 72 dp`() {
        assertEquals("72dp", BatchSource.view("activity_calculator", "display").getAttribute("app:layout_constraintHeight_min"))
    }

}
