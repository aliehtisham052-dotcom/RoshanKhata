package com.innovation313.roshankhata.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Hudhud's option rows and pictures on the phone (2 Jan 2027, HudhudCards), read from the files as they are. */
class HudhudCardsTest {

    private val ui = File(ThemeRes.java, "com/innovation313/roshankhata/ui")
    private val cards = File(ui, "HudhudCards.kt").readText()
    private val sheet = File(ui, "HudhudSheet.kt").readText()

    @Test
    fun `a choice tapped is asked as a chip is and its answer opens in its row`() {
        assertTrue(sheet.contains("override fun pick(words: String, ask: Hudhud.Ask) { rowTapped = ask; chip(words, ask) }"))
        assertTrue(sheet.contains("private fun noneOfThese(words: String) = chip(words, Hudhud.Ask.Unknown)"))
        assertTrue("the question asked stays over the card", sheet.contains("if (row == null) heard(heardFirst, spoken)") && sheet.contains("if (row == null) heard(result.heard, spoken)"))
        assertTrue("seen whole before he is", sheet.contains("else if (choosing != null && !liveOn) card.bottom / density"))
    }

    @Test
    fun `a picture is read small off the main thread, let go with its card, and not at all while the balance is hidden`() {
        assertTrue(cards.contains("withContext(Dispatchers.IO) { BillPhoto.small(path, edge) }"))
        assertTrue(cards.contains("view.setImageDrawable(null); bitmap.recycle()"))
        assertTrue(sheet.substringAfter("fun close() {").substringBefore("// ----").contains("cards.letGo()"))
        assertTrue(cards.contains("BalancePrivacy.isHidden(host)"))
        assertEquals("every read asks first", Regex("""if \(hidden\) hide\(none, note\)\s+else read\(""").findAll(cards).count(), Regex("""\bread\(p\.path""").findAll(cards).count())
        assertTrue(cards.contains("KeptPhoto.show(") && cards.contains("R.string.photo_missing"))
    }

    /** A card with neither choices nor pictures is as it was: nothing of either stands in the layout until it is drawn. */
    @Test
    fun `the parts are gone until they are drawn`() {
        val all = ThemeRes.all(ThemeRes.parse(File(ThemeRes.res, "layout/sheet_hudhud.xml"))).associateBy { ThemeRes.idOf(it) }
        for (id in listOf("hudOpened", "hudOptions", "hudPictures")) assertEquals(id, "gone", ThemeRes.android(all.getValue(id), "visibility"))
        val answer = all.getValue("hudAnswer")
        for (a in listOf("background", "padding", "layout_marginTop")) assertEquals(a, null, ThemeRes.android(answer, a))
    }

    @Test
    fun `its words are read on its rows by day and by night`() {
        for (colours in listOf(ThemeRes.day, ThemeRes.night)) {
            val row = colours.getValue("hudhud_option")
            for (words in listOf("ink", "ink_soft", "text_muted", "figure_text", "brand_green_text")) {
                val r = ThemeRes.ratio(colours.getValue(words), row)
                assertTrue("$words on a row: $r", r >= 4.5)
            }
            assertTrue(ThemeRes.ratio(colours.getValue("accent_ink"), colours.getValue("button_green")) >= 4.5)
        }
    }

    @Test
    fun `its words are in all nine languages and the figure is never in the chosen green`() {
        val files = ThemeRes.res.listFiles { f -> f.name.startsWith("values") && File(f, "strings.xml").isFile }!!
        assertEquals(9, files.size)
        val key = Regex("""name="(hudhud_card_\w+)"""")
        val all = files.associate { f -> f.name to key.findAll(File(f, "strings.xml").readText()).map { it.groupValues[1] }.toSet() }
        for ((name, keys) in all) assertEquals(name, all.getValue("values"), keys)
        for (l in listOf("item_hudhud_option", "item_hudhud_picture", "item_hudhud_person", "item_hudhud_head")) {
            val text = ThemeRes.text("layout/$l.xml")
            assertFalse(l, text.contains("""textColor="@color/button_green"""") || text.contains("""textColor="@color/accent_edge""""))
        }
    }
}
