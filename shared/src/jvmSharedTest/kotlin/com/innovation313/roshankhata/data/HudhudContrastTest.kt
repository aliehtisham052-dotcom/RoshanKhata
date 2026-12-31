package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The colours of Hudhud's sheet read by day and by night (22 Dec 2026, LAY-15): the review computed them once by hand and left the verse
 * card's unchecked. Words need 4.5:1 and a mark or a ring 3:1 (WCAG AA). Read from the colour files, so a changed colour is measured.
 */
class HudhudContrastTest {

    private val root = listOf(File(".."), File(".")).first { File(it, "app/src/main/java").isDirectory }
    private fun colours(dir: String): Map<String, String> =
        Regex("""<color name="([^"]+)">(#[0-9A-Fa-f]{6,8})<""").findAll(File(root, "app/src/main/res/$dir/colors.xml").readText()).associate { it.groupValues[1] to it.groupValues[2] }
    private val day = colours("values")
    private val night = day + colours("values-night")

    private fun rgb(hex: String): DoubleArray = hex.takeLast(6).chunked(2).map { it.toInt(16).toDouble() }.toDoubleArray()
    private fun light(c: DoubleArray): Double {
        fun f(v: Double): Double { val x = v / 255; return if (x <= 0.04045) x / 12.92 else Math.pow((x + 0.055) / 1.055, 2.4) }
        return 0.2126 * f(c[0]) + 0.7152 * f(c[1]) + 0.0722 * f(c[2])
    }
    private fun ratio(a: DoubleArray, b: DoubleArray): Double { val (lo, hi) = listOf(light(a), light(b)).sorted(); return (hi + 0.05) / (lo + 0.05) }

    private val texts = listOf(
        "ink" to "hudhud_sheet", "ink" to "surface", "ink" to "hudhud_verse_bg", "text_muted" to "hudhud_sheet", "text_muted" to "surface",
        "gold_accent" to "surface", "brand_green_text" to "surface", "brand_green_text" to "hudhud_sheet", "brand_green_text" to "brand_green_soft",
        "brand_green_text" to "hudhud_verse_bg", "hudhud_voice_think" to "hudhud_sheet"
    )
    private val marks = listOf(
        "hudhud_verse_line" to "hudhud_verse_bg", "hudhud_tab_line" to "hudhud_sheet", "hudhud_voice_listen" to "hudhud_sheet",
        "hudhud_voice_think" to "hudhud_sheet", "hudhud_voice_speak" to "hudhud_sheet"
    )

    @Test fun `every word and mark of his sheet reads by day and by night`() {
        for ((mode, c) in listOf("day" to day, "night" to night)) {
            fun check(pairs: List<Pair<String, String>>, least: Double) = pairs.forEach { (a, b) ->
                val r = ratio(rgb(c.getValue(a)), rgb(c.getValue(b)))
                assertTrue("$mode $a on $b: %.2f".format(r), r >= least)
            }
            check(texts, 4.5)
            check(marks, 3.0)
        }
    }

    /** The words of the sheet's own files take no text colour this table does not measure. */
    @Test fun `no text colour of the sheet is left out`() {
        val known = texts.map { it.first }.toSet()
        for (f in listOf("sheet_hudhud", "item_hudhud_row", "item_hudhud_verse")) {
            val x = File(root, "app/src/main/res/layout/$f.xml").readText()
            for (m in Regex("""android:textColor(?:Hint)?="@color/([a-z_]+)"""").findAll(x)) assertTrue("$f: ${m.groupValues[1]}", m.groupValues[1] in known)
        }
    }
}
