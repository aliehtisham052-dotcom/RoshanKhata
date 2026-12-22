package com.innovation313.roshankhata.ui

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RK-124 (22 Dec 2026): a bar of the twelve-month chart is a graphic, 3:1 on the card it stands on. At night the
 * unselected bar (the dark header fill) was 2.01:1 and looked like a missing month; by day the selected gold bar
 * (brand_gold) was 2.37:1. The same fault was fixed for the Windows chart on 31 Oct 2026.
 */
class MonthBarContrastTest {
    private fun fill(drawable: String): String =
        Regex("""<solid android:color="([^"]+)"""").find(ThemeRes.text("drawable/$drawable.xml"))!!.groupValues[1]

    @Test
    fun theUnselectedBarIsTheTextGradeGreenAndReadsOnTheCardByDayAndByNight() {
        assertTrue(fill("bg_month_bar") == "@color/section_insights_text")
        for ((mode, pal) in listOf("day" to ThemeRes.day, "night" to ThemeRes.night)) {
            val r = ThemeRes.ratio(ThemeRes.hex(fill("bg_month_bar"), pal), pal.getValue("surface"))
            assertTrue("unselected bar by $mode: %.2f:1, needs 3.0".format(r), r >= 3.0)
        }
    }

    @Test
    fun theSelectedBarIsGoldAccentAndReadsOnTheCardByDayAndByNight() {
        assertTrue(fill("bg_month_bar_selected") == "@color/gold_accent")
        for ((mode, pal) in listOf("day" to ThemeRes.day, "night" to ThemeRes.night)) {
            val r = ThemeRes.ratio(ThemeRes.hex(fill("bg_month_bar_selected"), pal), pal.getValue("surface"))
            assertTrue("selected bar by $mode: %.2f:1, needs 3.0".format(r), r >= 3.0)
        }
    }
}
