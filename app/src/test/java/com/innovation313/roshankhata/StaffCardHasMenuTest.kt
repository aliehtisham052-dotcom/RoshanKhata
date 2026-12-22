package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-185: Edit and Remove have a button on the card, not a long press alone. */
class StaffCardHasMenuTest {

    @Test fun `the card has a named 48 dp button that opens the same menu`() {
        val more = BatchSource.view("item_staff", "btnStaffMore")
        assertEquals("@string/staff_more", more.getAttribute("android:contentDescription"))
        assertTrue(BatchSource.dp(more.getAttribute("android:layout_width")) >= 48f)
        assertTrue(BatchSource.dp(more.getAttribute("android:layout_height")) >= 48f)
        val render = BatchSource.body(BatchSource.code("StaffActivity.kt"), "render")
        assertTrue(render.contains("R.id.btnStaffMore).setOnClickListener { manage(person"))
        assertTrue("the long press stays", render.contains("setOnLongClickListener { manage(person"))
    }

}
