package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-203: the staff buttons' edges and the Off chip read by day and by night. */
class ContrastPairsTest {

    @Test fun `the pairs in use pass`() {
        for (night in listOf(false, true)) {
            fun c(n: String) = BatchSource.colour(n, night)
            val edge = BatchSource.contrast(c("brand_green_text"), c("surface"))
            assertTrue("staff button, night=$night: $edge", edge >= 4.5)
            val chip = BatchSource.contrast(c("ink"), c("page_line"))
            assertTrue("Off chip, night=$night: $chip", chip >= 4.5)
        }
    }

    @Test fun `they are the ones drawn`() {
        for (id in listOf("btnStaffAttendance", "btnStaffAdvance", "btnStaffPay", "btnStaffSlip")) {
            val b = BatchSource.view("item_staff", id)
            assertEquals("@style/BackupOutlineButton", b.getAttribute("style"))
            assertEquals("", b.getAttribute("app:strokeColor"))
        }
        assertTrue(BatchSource.code("ui/SettingSheet.kt").contains("if (on) R.color.brand_green_text else R.color.ink))"))
    }

}
