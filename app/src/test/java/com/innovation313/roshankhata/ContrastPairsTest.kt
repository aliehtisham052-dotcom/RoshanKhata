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

    /** BC-2952: a filled button is seen on the page and on a card by night as by day, and its white words are read. */
    @Test fun `a filled button stands off the page`() {
        for (night in listOf(false, true)) {
            fun c(n: String) = BatchSource.colour(n, night)
            for (b in listOf("button_green", "button_gave", "button_got")) {
                assertTrue("$b words, night=$night", BatchSource.contrast(c("white"), c(b)) >= 4.5)
                for (under in listOf("page_bg", "surface")) assertTrue("$b on $under, night=$night", BatchSource.contrast(c(b), c(under)) >= 3.0)
            }
        }
        // By day nothing changed: the buttons are the brand's colours.
        for ((b, was) in mapOf("button_green" to "brand_green", "button_gave" to "red_gave", "button_got" to "green_got"))
            assertEquals(b, BatchSource.colour(was, false), BatchSource.colour(b, false))
    }
}
