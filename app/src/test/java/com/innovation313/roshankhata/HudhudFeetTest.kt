package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.HudhudFeet
import com.innovation313.roshankhata.ui.HudhudSheetSize
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-2954: he stands on his ground at every size, and no bar is left under him. */
class HudhudFeetTest {
    private val main = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }
    private fun read(p: String) = File(main, p).readText()

    @Test fun `he has two feet and one of them on the ground`() {
        val feet = HudhudFeet.BOTH
        assertEquals(2, feet.size)
        assertEquals(HudhudFeet.GROUND, feet.maxOf { it.sole }, 0f)
        assertTrue(feet[0].right < feet[1].left)
        assertTrue("the ground's middle is under him", feet.minOf { it.left } < 256f && feet.maxOf { it.right } > 256f)
    }

    @Test fun `his ground is inside the sky at every size`() {
        for (l in HudhudSheetSize.Level.values()) if (l.birdDp > 0) {
            val fit = HudhudFeet.Fit(l.birdDp.toFloat(), l.birdDp.toFloat())
            // His stage stands so far over the band's edge: the feet, and the floor's lower half under them.
            val feet = l.skyDp - l.groundDp - l.birdDp + fit.y(HudhudFeet.GROUND)
            assertTrue("$l: he is cut at the top", l.birdDp + l.groundDp <= l.skyDp)
            assertTrue("$l $feet", feet + 0.132f * 1.06f * fit.px * HudhudFeet.DRAWING <= l.skyDp)
        }
    }

    @Test fun `no bar is left, and the light moves only when it is seen and may move`() {
        val sheet = read("res/layout/sheet_hudhud.xml")
        assertFalse(sheet.contains("hudPerch") || File(main, "res/drawable/bg_hudhud_perch.xml").exists())
        assertTrue(sheet.contains("ui.HudhudGround") && sheet.contains("ui.HudhudFootShadow"))
        val ground = read("java/com/innovation313/roshankhata/ui/HudhudGround.kt")
        val seen = ground.substringAfter("private fun onScreen()").substringBefore("\n\n")
        for (w in listOf("isAttachedToWindow", "isShown", "windowVisibility == VISIBLE", "Motion.enabled(context)")) assertTrue(w, seen.contains(w))
        assertTrue(ground.substringAfter("override fun onDetachedFromWindow()").substringBefore("}").contains("stopClock()"))
        // Nothing is made anew in a frame.
        val frames = ground.split("override fun onDraw(").drop(1).map { it.substringBefore("\n    }\n") }
        assertEquals(2, frames.size)
        for (f in frames) assertFalse(f.contains("Paint(") || f.contains("Gradient("))
    }
}
