package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-188: Refuse and Allow now show their whole words; a cut word left the owner guessing which opens his book. */
class WarisButtonsWholeTest {

    @Test fun `two lines, no dots, and one under the other at large text`() {
        for (id in listOf("btnHeirFirst", "btnHeirSecond")) {
            val b = BatchSource.view("item_waris_heir", id)
            assertEquals("2", b.getAttribute("android:maxLines"))
            assertEquals("", b.getAttribute("android:ellipsize"))
        }
        val src = BatchSource.code("WarisActivity.kt")
        assertTrue(BatchSource.body(src, "paintOwner").contains("stackActions("))
        assertTrue(BatchSource.body(src, "stackActions").contains("LinearLayout.VERTICAL"))
    }

}
