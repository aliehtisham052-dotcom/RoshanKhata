package com.innovation313.roshankhata.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RK-111 (22 Dec 2026): the resources nothing referred to are gone (X1-09: 30 drawables, 6 colours, 4 styles,
 * Motion.delta with its layout), and nothing the app uses was taken with them: every @drawable, @color, @style,
 * @layout and @anim named in res, and every R.drawable / R.color / R.layout / R.anim in the Kotlin, still exists.
 */
class ThemeCleanupTest {
    private val frameworkPrefix = listOf("Widget.", "Theme.", "TextAppearance", "ThemeOverlay", "Base.", "Platform.", "Animation.", "simple_", "list_selector")

    @Test
    fun theDeadFilesColoursAndStylesAreGone() {
        val dead = ("bg_amount_underline bg_business_open_chip bg_business_logo bg_calc_key bg_calc_key_equals bg_calc_key_muted bg_calc_key_op " +
            "bg_drawer_business bg_home_logo_tile bg_home_summary bg_ledger_store bg_preview_band_top bg_save_tick bg_signin_confirm bg_summary_give " +
            "bg_summary_settled ic_bank_building ic_feature_calc ic_feature_card ic_feature_followup ic_feature_lock ic_feature_products ic_feature_season " +
            "ic_feature_zakat ic_fingerprint ic_menu_lines ic_nav_cashbook ic_nav_cheques ic_nav_plans ic_profile_card bg_delta_chip").split(" ")
        for (n in dead) assertFalse("drawable/$n.xml is back", File(ThemeRes.res, "drawable/$n.xml").exists())
        assertFalse(File(ThemeRes.res, "layout/view_delta_chip.xml").exists())
        for (c in listOf("gold_bright", "brand_gold_soft", "home_header_start", "home_header_mid", "home_header_end", "home_header_sweep"))
            assertFalse("colour $c is back", ThemeRes.day.containsKey(c))
        for (s in listOf("CalcCell", "CalcCellTall", "LangKey", "ProfileTile", "ProfileTileTitle")) assertFalse("style $s is back", ThemeRes.styles.containsKey(s))
        assertFalse(File(ThemeRes.java, "com/innovation313/roshankhata/ui/Motion.kt").readText(Charsets.UTF_8).contains("fun delta("))
    }

    @Test
    fun everyResourceTheAppNamesStillExists() {
        val have = HashMap<String, MutableSet<String>>().apply { for (k in listOf("drawable", "color", "style", "layout", "anim")) put(k, HashSet()) }
        File(ThemeRes.res.path).listFiles()!!.filter { it.isDirectory }.forEach { d ->
            val kind = d.name.substringBefore('-')
            if (kind in setOf("drawable", "mipmap")) d.listFiles()!!.forEach { have.getValue("drawable") += it.name.substringBeforeLast('.') }
            if (kind in setOf("layout", "anim", "color")) d.listFiles()!!.forEach { have.getValue(kind) += it.name.substringBeforeLast('.') }
            if (kind == "values") d.listFiles()!!.filter { it.extension == "xml" }.forEach { f ->
                val t = f.readText(Charsets.UTF_8)
                Regex("""<color name="([^"]+)"""").findAll(t).forEach { have.getValue("color") += it.groupValues[1] }
                Regex("""<style name="([^"]+)"""").findAll(t).forEach { have.getValue("style") += it.groupValues[1] }
            }
        }
        val missing = ArrayList<String>()
        fun check(file: String, kind: String, name: String) {
            if (name !in have.getValue(kind) && frameworkPrefix.none { name.startsWith(it) }) missing += "$file $kind/$name"
        }
        ThemeRes.res.walkTopDown().filter { it.isFile && it.extension == "xml" }.forEach { f ->
            Regex("""@(drawable|color|style|layout|anim)/([\w.]+)""").findAll(f.readText(Charsets.UTF_8)).forEach { check(f.name, it.groupValues[1], it.groupValues[2]) }
        }
        ThemeRes.java.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { f ->
            Regex("""(?<!appcompat\.)\bR\.(drawable|color|layout|anim)\.(\w+)""").findAll(f.readText(Charsets.UTF_8)).forEach { check(f.name, it.groupValues[1], it.groupValues[2]) }
        }
        assertTrue("names with no file: $missing", missing.isEmpty())
    }
}
