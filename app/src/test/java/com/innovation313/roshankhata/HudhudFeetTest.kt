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

    /** BC-3923: what keeps his name in the middle gives way to the name at a very large text. */
    @Test fun `his name has its room before the balance of the row`() {
        assertTrue(read("res/layout/sheet_hudhud.xml").substringAfter("<Space").substringBefore("/>").contains("hudEven"))
        assertTrue(read("java/com/innovation313/roshankhata/ui/HudhudSheet.kt").contains("fontScale >= HudhudSheetSize.LARGE) view.findViewById<View>(R.id.hudEven).visibility = View.GONE"))
    }

    @Test fun `his ground is inside his place at every size`() {
        for (bird in listOf(66, 80, 100, 116, 180, 240, 300, 360)) {
            val fit = HudhudFeet.Fit(bird.toFloat(), bird.toFloat())
            val feet = HudhudSheetSize.sky(bird) - HudhudSheetSize.ground(bird) - bird + fit.y(HudhudFeet.GROUND)
            assertTrue("$bird: his crest is cut", HudhudSheetSize.sky(bird) - HudhudSheetSize.ground(bird) - bird + fit.y(50f) >= 0f)
            assertTrue("$bird: no ground under him", feet + bird * 0.05f <= HudhudSheetSize.sky(bird))
        }
    }

    /** The owner, 31 Dec 2026: the screen never sticks. The light and his shadow move only while they are seen, and give way on a weak phone. */
    @Test fun `no bar is left, and the light moves only when it is seen and may move`() {
        val sheet = read("res/layout/sheet_hudhud.xml")
        assertFalse(sheet.contains("hudPerch") || File(main, "res/drawable/bg_hudhud_perch.xml").exists())
        assertTrue(sheet.contains("ui.HudhudGround") && sheet.contains("ui.HudhudFootShadow"))
        val ground = read("java/com/innovation313/roshankhata/ui/HudhudGround.kt")
        for (w in listOf("isAttachedToWindow", "isShown", "windowVisibility == VISIBLE")) assertTrue(w, ground.substringAfter("private fun seen()").substringBefore("\n").contains(w))
        val go = ground.substringAfter("private fun go() {").substringBefore("\n    }\n")
        assertTrue(go.contains("!Motion.enabled(context)") && go.contains("!on.light.moving"))
        assertTrue(ground.substringAfter("override fun onDetachedFromWindow()").substringBefore("}").let { it.contains("halt()") && it.contains("removeCallbacks(late)") })
        assertTrue("a phone with little memory", ground.contains("if (weak) null else") && ground.contains("light?.loops = !weak"))
        assertTrue("a phone where it costs too much", ground.contains("if (small == null || dear || !seen()) return"))
        // Nothing is made anew in a frame.
        val frames = ground.split("override fun onDraw(").drop(1).map { it.substringBefore("\n    }\n") }
        assertEquals(2, frames.size)
        val page = read("java/com/innovation313/roshankhata/ui/HudhudSceneDrawable.kt").substringAfter("override fun draw(").substringBefore("\n    }\n")
        for (f in frames + page) assertFalse(f.contains("Paint(") || f.contains("Gradient(") || f.contains("createBitmap"))
    }
}
