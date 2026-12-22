package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-188: the filter sheet scrolls, so Apply can be reached at large text and on a phone on its side. */
class FilterSheetScrollsTest {

    @Test fun `the sheet's root scrolls and holds Apply`() {
        val root = BatchSource.layout("sheet_filter")
        assertEquals("androidx.core.widget.NestedScrollView", root.tagName)
        assertTrue(BatchSource.views(root).any { it.getAttribute("android:id") == "@+id/btnApplyFilter" })
    }

}
