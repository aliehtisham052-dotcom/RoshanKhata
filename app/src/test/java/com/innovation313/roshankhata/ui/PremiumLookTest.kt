package com.innovation313.roshankhata.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The screen by screen look of 23 Dec 2026 (BC-2810 and on): what was put right stays right. Reads the files, no Android. */
class PremiumLookTest {
    private val insets = File(ThemeRes.java, "com/innovation313/roshankhata/ui/ScreenInsets.kt").readText(Charsets.UTF_8)

    @Test
    fun `the clock keeps the header's colour behind it once the header has scrolled away`() {
        assertEquals("at rest nothing is drawn", 0, ScreenInsets.stripHeight(headerTop = 0, rootTop = 0, bar = 90))
        assertEquals(90, ScreenInsets.stripHeight(headerTop = -1, rootTop = 0, bar = 90))
        assertEquals("a window lower on the screen", 0, ScreenInsets.stripHeight(headerTop = 40, rootTop = 40, bar = 90))
        assertTrue(insets.contains("if (header != null && scrollsWith(header, root)) keepClockReadable(root, header)"))
    }

    @Test
    fun `the strip behind the clock is the header's own colour, and every such colour carries white icons`() {
        assertTrue(insets.contains("headerColour(header)?.let { window.statusBarColor = it }"))
        assertTrue("a MaterialToolbar's colour too", insets.contains("is MaterialShapeDrawable -> band.fillColor?.defaultColor"))
        val bands = ThemeRes.layouts().flatMap { f ->
            ThemeRes.all(ThemeRes.parse(f)).filter { ThemeRes.idOf(it) in setOf("header", "toolbar", "payToolbar") }
                .map { it.getAttributeNS(ThemeRes.ANDROID, "background") }
        }.filter { it.startsWith("@color/") }.toSet()
        assertTrue(bands.size >= 6)
        for (band in bands) for (palette in listOf(ThemeRes.day, ThemeRes.night)) {
            assertTrue("$band is dark enough for white icons", 1.05 / (ThemeRes.luminance(ThemeRes.hex(band, palette)) + 0.05) >= 4.5)
        }
    }

    private fun button(layout: String, id: String) = ThemeRes.all(ThemeRes.parse(File(ThemeRes.res, "layout/$layout.xml"))).first { ThemeRes.idOf(it) == id }

    @Test
    fun `button words are neither stretched nor shouted`() {
        val themes = ThemeRes.text("values/themes.xml")
        assertTrue(themes.contains("<item name=\"textAppearanceButton\">@style/TextAppearance.RoshanKhata.Button</item>"))
        assertTrue(themes.substringAfter("<style name=\"TextAppearance.RoshanKhata.Button\"").substringBefore("</style>").contains("letterSpacing\">0<"))
        for ((layout, id) in listOf("activity_business_switch" to "btnAddBusiness", "dialog_add_cheque" to "btnPickDueDate", "dialog_add_plan" to "btnPlanDueDate", "activity_insights" to "btnAskVoice", "activity_followup" to "btnRemindAll"))
            assertEquals("$layout/$id", "false", button(layout, id).getAttributeNS(ThemeRes.ANDROID, "textAllCaps"))
    }

    @Test
    fun `every shared screen on the phone uses the phone's lettering`() {
        val plain = File(ThemeRes.java, "com/innovation313/roshankhata").walkTopDown()
            .filter { it.extension == "kt" && it.readText(Charsets.UTF_8).contains("RoshanTheme(dark = dark)") }.map { it.name }.toList()
        assertTrue("screens on Material's stretched text: $plain", plain.isEmpty())
    }

    @Test
    fun `a chosen chip is filled green with words that read on it, by day and at night`() {
        assertTrue(ThemeRes.text("layout/item_rate_list_chip.xml").contains("@style/ChoiceChip"))
        for (palette in listOf(ThemeRes.day, ThemeRes.night)) {
            val a = ThemeRes.luminance(palette["accent_ink"] ?: ThemeRes.day.getValue("accent_ink"))
            val b = ThemeRes.luminance(palette["button_green"] ?: ThemeRes.day.getValue("button_green"))
            assertTrue((maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05) >= 4.5)
        }
    }

    @Test
    fun `a note on a page is the same rounded card everywhere`() {
        val flat = listOf("activity_cashbook", "activity_plans", "activity_expiring", "activity_duplicate_customers", "activity_zakat",
            "activity_inspector_report", "activity_report_problem", "activity_cash_flow", "activity_waris", "activity_viewer")
            .filter { ThemeRes.text("layout/$it.xml").contains("android:background=\"@color/note_bg\"") }
        assertTrue("notes drawn as a stripe from edge to edge: $flat", flat.isEmpty())
    }

    @Test
    fun `the line that says what a page is for stands under its title`() {
        for ((layout, title, line) in listOf(Triple("activity_cashbook", "@string/cashbook\"", "@string/cashbook_subtitle"), Triple("activity_followup", "@string/followup_title", "@string/followup_subtitle"))) {
            val between = ThemeRes.text("layout/$layout.xml").substringAfter(title).substringBefore(line)
            assertEquals("$layout: only its own view starts between the two", 1, Regex("<[A-Za-z]").findAll(between).count())
        }
    }

    @Test
    fun `a register has one main button, Share, and two quiet ones beside it`() {
        for ((layout, p) in listOf("activity_inspector_report" to "Ins", "activity_register_report" to "Reg")) {
            for (quiet in listOf("Preview", "Download")) assertTrue("$layout $quiet", button(layout, "btn$p$quiet").getAttribute("style").endsWith("OutlinedButton"))
            assertEquals("@color/button_green", button(layout, "btn${p}Share").getAttributeNS(ThemeRes.APP, "backgroundTint"))
        }
    }

    @Test
    fun `the Today strip keeps the margin of the cards around it, and Insights' title the size of the other pages`() {
        assertEquals("6dp", button("activity_main", "todayStrip").getAttributeNS(ThemeRes.ANDROID, "layout_marginStart"))
        assertEquals("6dp", button("activity_main", "todayStrip").getAttributeNS(ThemeRes.ANDROID, "layout_marginEnd"))
        assertTrue(ThemeRes.text("layout/activity_insights.xml").substringAfter("@string/insights_title").substringBefore("/>").contains("20sp"))
    }

    @Test
    fun `an empty page shows its own picture over its words`() {
        val pages = mapOf("cheques" to "tvNoCheques", "plans" to "tvNoPlans", "expiring" to "tvNoExpiring",
            "followup" to "tvFollowUpEmpty", "seasons" to "tvSeasonEmpty", "recycle_bin" to "tvBinEmpty")
        for ((page, id) in pages) {
            val picture = button("activity_$page", id).getAttributeNS(ThemeRes.ANDROID, "drawableTop").removePrefix("@drawable/")
            assertTrue("$page: $picture", File(ThemeRes.res, "drawable/$picture.xml").isFile)
        }
    }

    @Test
    fun `an empty week on Cash flow is one line with its zero`() {
        val code = File(ThemeRes.java, "com/innovation313/roshankhata/CashFlowActivity.kt").readText(Charsets.UTF_8)
        val quiet = code.substringAfter("if (!Money.isPositive(w.coming) && !Money.isPositive(w.going)) {").substringBefore("weeks.addView(v)")
        assertTrue(quiet.contains("R.id.weekFigures).visibility = View.GONE"))
        assertTrue(quiet.contains("signed(\"\", net)"))
    }

    /** BC-2953: the four pages that stood furthest from the rest wear the common head, card and button. */
    @Test
    fun `the profile, the khata report, the stock register and the poster look like the other pages`() {
        val common = Regex("""<LinearLayout\s[^>]*@\+id/header"[^>]*>""")
        for (page in listOf("activity_business_settings", "activity_ledger_report", "activity_inspector_report", "activity_poster")) {
            val xml = ThemeRes.text("layout/$page.xml")
            val head = common.find(xml)!!
            // The profile keeps its green (the owner's word, 23 Dec 2026).
            assertTrue("$page: a band", head.value.contains(if (page == "activity_business_settings") "@drawable/bg_header_gradient\"" else "android:background=\"@color/section_"))
            assertTrue("$page: title 20 sp", xml.substring(head.range.last).substringBefore("/>").contains("android:textSize=\"20sp\""))
            for (m in Regex("cardCornerRadius=\"([^\"]+)\"").findAll(xml)) assertEquals(page, "14dp", m.groupValues[1])
            for (m in Regex("cardElevation=\"([^\"]+)\"").findAll(xml)) assertEquals(page, "0dp", m.groupValues[1])
        }
        for (b in listOf("btnInsPreview", "btnInsDownload", "btnInsShare")) assertEquals("12dp", button("activity_inspector_report", b).getAttributeNS(ThemeRes.APP, "cornerRadius"))
        assertEquals("12dp", button("activity_business_settings", "btnSaveProfile").getAttributeNS(ThemeRes.APP, "cornerRadius"))
    }
}
