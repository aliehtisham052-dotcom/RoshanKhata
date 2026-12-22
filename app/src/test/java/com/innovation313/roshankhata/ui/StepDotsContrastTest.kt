package com.innovation313.roshankhata.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RK-106 (22 Dec 2026): small text and badges must reach 4.5:1, measured from the colour files themselves.
 * Each pair here failed before the change (the audit's own ratios are in the comments); taking a colour back out
 * of values/colors.xml or a drawable fails the matching test. Also the setup dots at night (X1-07): a waiting dot
 * was the brightest dot on the night page.
 */
class StepDotsContrastTest {
    private val white = "#FFFFFF"

    private fun atLeast(min: Double, what: String, a: String, b: String) {
        val r = ThemeRes.ratio(a, b)
        assertTrue("$what: %.2f:1 ($a on $b), needs %.1f".format(r, min), r >= min)
    }

    private fun gradient(drawable: String): Pair<String, String> {
        val t = ThemeRes.text("drawable/$drawable.xml")
        return Regex("""startColor="(#\w+)"""").find(t)!!.groupValues[1] to Regex("""endColor="(#\w+)"""").find(t)!!.groupValues[1]
    }

    @Test
    fun whiteWordsOnEveryHomeBannerReadAcrossTheWholeGradient() {
        // Gold ended at 2.41:1, blue 3.83, violet 4.22, green 4.29 (white, 12.5sp).
        for (d in listOf("bg_banner_gold", "bg_banner_blue", "bg_banner_green", "bg_banner_violet")) {
            val (start, end) = gradient(d)
            for (i in 0..20) atLeast(4.5, "$d at step $i of 20", white, ThemeRes.mix(start, end, i / 20.0))
        }
    }

    @Test
    fun theRedBadgeTagAndDotUseTheOneAlertRedAndWhiteWordsReadOnIt() {
        // White on #E24B4A was 3.93:1 at 10-11sp.
        for (d in listOf("bg_badge_red", "bg_alert_tag", "bg_backup_dot")) {
            val t = ThemeRes.text("drawable/$d.xml")
            assertTrue("$d uses @color/alert_red", t.contains("@color/alert_red"))
            assertFalse("$d still has the old red", t.contains("#E24B4A", ignoreCase = true))
        }
        atLeast(4.5, "white on alert_red", white, ThemeRes.day.getValue("alert_red"))
        assertFalse("alert_red has no night value (the words are white by night too)", ThemeRes.colours("values-night/colors.xml").containsKey("alert_red"))
    }

    @Test
    fun theGreysReadOnWhiteAndOnThePageByDayAndByNight() {
        // text_grey #777777 was 4.48 on white and 4.14 on the page; text_faint #767676 was 4.20 / 3.98 at the page's top.
        for (c in listOf("text_grey", "text_faint")) {
            for (ground in listOf("page_bg", "page_grad_top")) atLeast(4.5, "$c on $ground by day", ThemeRes.day.getValue(c), ThemeRes.day.getValue(ground))
            atLeast(4.5, "$c on white by day", ThemeRes.day.getValue(c), white)
            atLeast(4.5, "$c on page_bg by night", ThemeRes.night.getValue(c), ThemeRes.night.getValue("page_bg"))
        }
    }

    @Test
    fun goldAndLeafLabelsReachTheFloor() {
        // gold_accent #8A6A15 was 4.37 on the mint header; section_followup_soft #BCD3AF was 4.46; bal_owed_to_me_on_dark was 4.22.
        val d = ThemeRes.day
        atLeast(4.5, "gold_accent on the mint header", d.getValue("gold_accent"), d.getValue("header_light_top"))
        atLeast(4.5, "gold_accent on white", d.getValue("gold_accent"), white)
        atLeast(4.5, "gold_accent on the page", d.getValue("gold_accent"), d.getValue("page_bg"))
        atLeast(4.5, "section_followup_soft on section_followup", d.getValue("section_followup_soft"), d.getValue("section_followup"))
        atLeast(4.5, "bal_owed_to_me_on_dark on section_khata", d.getValue("bal_owed_to_me_on_dark"), d.getValue("section_khata"))
    }

    @Test
    fun theWaitingSetupDotsAreNeverBrighterThanTheCurrentOneAtNight() {
        val src = File(ThemeRes.java, "com/innovation313/roshankhata/ui/StepDots.kt").readText(Charsets.UTF_8)
        assertTrue("StepDots paints the waiting dots with R.color.step_dot_idle", src.contains("R.color.step_dot_idle"))
        assertFalse("no fixed #C9D8CE left in StepDots", src.contains("0xFFC9D8CE", ignoreCase = true))
        assertEquals("#C9D8CE", ThemeRes.day.getValue("step_dot_idle").uppercase())
        val nightPage = ThemeRes.night.getValue("page_bg")
        val idle = ThemeRes.ratio(ThemeRes.night.getValue("step_dot_idle"), nightPage)
        val current = ThemeRes.ratio(ThemeRes.night.getValue("brand_green_text"), nightPage)
        assertTrue("night: a waiting dot (%.2f:1) must be dimmer than the current one (%.2f:1)".format(idle, current), idle < current)
        // By day the waiting dot stays the pale one: the current dot is the darker.
        val dayPage = ThemeRes.day.getValue("page_bg")
        assertTrue(ThemeRes.ratio(ThemeRes.day.getValue("step_dot_idle"), dayPage) < ThemeRes.ratio(ThemeRes.day.getValue("brand_green_text"), dayPage))
    }
}
