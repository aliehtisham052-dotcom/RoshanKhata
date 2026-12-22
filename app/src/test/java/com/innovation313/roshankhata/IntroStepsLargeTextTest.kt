package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-188, RK-289: at large text the three steps stand as rows, and the number's disc grows with it. */
class IntroStepsLargeTextTest {

    @Test fun `rows from 130 percent up`() {
        val src = BatchSource.code("ui/FeatureIntro.kt")
        assertTrue(src.contains("ROWS_SCALE = 1.3f"))
        assertTrue(BatchSource.body(src, "show").contains("if (large) layAsRow("))
        assertTrue(BatchSource.body(src, "layAsRow").contains("LinearLayout.HORIZONTAL"))
    }

    @Test fun `the disc is at least 28 dp, not exactly`() {
        val n = BatchSource.view("item_intro_step", "tvIntroNumber")
        assertEquals("wrap_content", n.getAttribute("android:layout_height"))
        assertEquals("28dp", n.getAttribute("android:minHeight"))
        assertEquals("28dp", n.getAttribute("android:minWidth"))
    }

}
