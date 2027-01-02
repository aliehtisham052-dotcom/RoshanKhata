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
            for (b in listOf("button_gave", "button_got")) {
                assertTrue("$b words, night=$night", BatchSource.contrast(c("white"), c(b)) >= 4.5)
                for (under in listOf("page_bg", "surface")) assertTrue("$b on $under, night=$night", BatchSource.contrast(c(b), c(under)) >= 3.0)
            }
        }
        // By day nothing changed: the two money buttons are the money colours.
        for ((b, was) in mapOf("button_gave" to "red_gave", "button_got" to "green_got"))
            assertEquals(b, BatchSource.colour(was, false), BatchSource.colour(b, false))
    }

    /**
     * BC-3960 (2 Jan 2027, the owner's chosen green): a light fill. Its words are dark, its shape is held by an edge on the pale
     * page, and it is never a figure of money: money keeps its own red and green.
     */
    @Test fun `the chosen green is a fill with dark words and an edge`() {
        for (night in listOf(false, true)) {
            fun c(n: String) = BatchSource.colour(n, night)
            for (fill in listOf("button_green", "accent_foot")) assertTrue("words on $fill, night=$night", BatchSource.contrast(c("accent_ink"), c(fill)) >= 7.0)
            for (ground in listOf("page_bg", "surface", "note_bg", "hudhud_sheet")) assertTrue("edge on $ground, night=$night", BatchSource.contrast(c("accent_edge"), c(ground)) >= 3.0)
            for (money in listOf("bal_i_owe", "bal_owed_to_me", "green_got_text", "red_gave_text", "button_got", "button_gave"))
                assertTrue("$money is the chosen green, night=$night", c(money) != c("button_green"))
        }
    }

    /** BC-3960: one family of tiles by day, every glyph read on its tile; the page's own words read on the new page. */
    @Test fun `the day's tiles are one family and read`() {
        fun c(n: String) = BatchSource.colour(n, false)
        for (t in listOf("stock", "calc", "insights", "card", "backup", "settings", "bin", "invoice", "followup"))
            assertTrue(t, BatchSource.contrast(c("tile_${t}_fg"), c("tile_${t}_bg")) >= 4.5)
        for (ink in listOf("ink", "ink_soft", "text_muted", "gold_accent", "brand_green_text", "bal_i_owe", "bal_owed_to_me"))
            for (ground in listOf("page_bg", "surface", "panel_bg")) assertTrue("$ink on $ground", BatchSource.contrast(c(ink), c(ground)) >= 4.5)
        for (band in listOf("khata", "cashbook", "cheques", "plans", "bills", "tools", "insights", "followup"))
            for (words in listOf("white", "gold_on_dark", "red_gave_on_dark", "green_got_on_dark")) assertTrue("$words on $band", BatchSource.contrast(c(words), c("section_$band")) >= 4.5)
    }
}
