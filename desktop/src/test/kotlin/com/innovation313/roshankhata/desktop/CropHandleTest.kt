package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-244, RK-286: a crop corner is as easy to take on a scaled screen, and moves with the keyboard too. */
class CropHandleTest {

    private val box = CropBox(100f, 100f, 300f, 200f)

    @Test
    fun `the nearest corner within reach is taken, else the box, else nothing`() {
        assertEquals(0, box.hit(52f, 55f, scale = 0.5f, reach = 24f))
        assertEquals(3, box.hit(148f, 98f, scale = 0.5f, reach = 24f))
        assertEquals(CROP_WHOLE, box.hit(100f, 75f, scale = 0.5f, reach = 24f))
        assertEquals(-1, box.hit(300f, 300f, scale = 0.5f, reach = 24f))
    }

    @Test
    fun `a move stays inside the picture and never turns the box inside out`() {
        assertEquals(CropBox(0f, 0f, 300f, 200f), box.moved(0, -500f, -500f, 400f, 300f))
        assertEquals(CropBox(300f - CROP_MIN, 200f - CROP_MIN, 300f, 200f), box.moved(0, 500f, 500f, 400f, 300f))
        assertEquals("the whole box keeps its size", CropBox(200f, 200f, 400f, 300f), box.moved(CROP_WHOLE, 900f, 900f, 400f, 300f))
        assertEquals(box, box.moved(-1, 5f, 5f, 400f, 300f))
    }

    @Test
    fun `reach and dots are in dp and the arrow keys are read`() {
        val t = DeskSource.text("ImageCrop.kt")
        assertTrue(t.contains("24.dp.toPx()") && t.contains("7.dp.toPx()"))
        assertTrue(t.contains("onKeyEvent(::onKey).focusable()") && t.contains("Key.DirectionLeft"))
    }
}
