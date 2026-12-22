package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Test

/** RK-179: the settled accounts' tile does not wear the word for "remove". */
class FilterSheetWordsTest {

    @Test fun `the settled tile says settled`() {
        assertEquals("@string/settled", BatchSource.view("sheet_filter", "optAccClear").getAttribute("android:text"))
    }

}
