package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-200: an answer or a "learn more" says whether it is open, shows it, and keeps it. */
class FoldStateTest {

    @Test fun `help questions turn a chevron, speak and are kept`() {
        val src = BatchSource.code("HelpActivity.kt")
        assertTrue(BatchSource.body(src, "buildFaqList").contains("FoldState.show(row, open, chevron)"))
        assertTrue(BatchSource.body(src, "onSaveInstanceState").contains("STATE_OPEN"))
        val open = BatchSource.body(src, "onCreate")
        assertTrue(open.indexOf("STATE_OPEN") in 0 until open.indexOf("buildFaqList()"))
        assertEquals("no", BatchSource.view("item_faq", "ivFaqChevron").getAttribute("android:importantForAccessibility"))
    }

    @Test fun `the setting sheet's learn more speaks both ways`() {
        val src = BatchSource.code("ui/SettingSheet.kt")
        assertTrue(src.contains("FoldState.show(learn, false)") && src.contains("FoldState.show(learn, open)"))
    }

}
