package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.DateWords
import com.innovation313.roshankhata.data.StringsFiles
import com.innovation313.roshankhata.data.UnitWords
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.text.Bidi
import java.util.Calendar
import java.util.Locale

/**
 * Lines written right to left keep the order they are read in (BC-2760), a sheet's dates follow its words (BC-2761), and
 * the hour and the unit say what they mean (BC-2766). The order is worked out with Java's own bidi rules, as a screen does.
 */
class RightToLeftLineTest {

    private lateinit var before: Locale

    @Before fun keep() { before = Locale.getDefault() }
    @After fun back() { Locale.setDefault(before) }

    private fun at(day: Int, month: Int, year: Int, hour: Int = 12): Long = Calendar.getInstance().run {
        clear(); set(year, month, day, hour, 0); timeInMillis
    }

    /** What the eye meets from right to left, in pieces; the unseen marks dropped. */
    private fun fromTheRight(text: String, flags: Int = Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT): List<String> {
        val b = Bidi(text, flags)
        val n = b.runCount
        val order = (0 until n).toList().toTypedArray<Any>()
        Bidi.reorderVisually(ByteArray(n) { b.getRunLevel(it).toByte() }, 0, order, 0, n)
        return order.map { it as Int }.reversed()
            .map { i -> text.substring(b.getRunStart(i), b.getRunLimit(i)).filterNot { it in MARKS }.trim() }
            .filter { it.isNotEmpty() }
    }

    @Test
    fun `an Urdu date stays in one piece after a Latin name`() {
        Locale.setDefault(Locale("ur"))
        val line = "\u200FTest Supplier \u00B7 " + Format.dateOnly(at(22, Calendar.NOVEMBER, 2026)) + " \u2013 " + Format.dateOnly(at(21, Calendar.JANUARY, 2027))
        val seen = fromTheRight(line)
        assertEquals(listOf("Test Supplier", "\u00B7", "22", "\u0646\u0648\u0645\u0628\u0631", "2026", "\u2013", "21", "\u062C\u0646\u0648\u0631\u06CC", "2027"), seen)
        // The fault itself, so the rule above cannot pass by chance: without the mark the day joins the supplier's name.
        val old = fromTheRight(line.replace("\u200F22", "22"))
        assertEquals("Test Supplier \u00B7 22", old.first())
    }

    @Test
    fun `nothing is added where the app reads left to right`() {
        for (tag in listOf("en", "ur-Latn", "hi", "bn", "id")) {
            Locale.setDefault(Locale.forLanguageTag(tag))
            val moment = at(4, Calendar.OCTOBER, 2026)
            assertTrue(tag, (Format.dateOnly(moment) + Format.dateTime(moment) + Format.dateIn("d MMM", moment)).none { it in MARKS })
        }
    }

    @Test
    fun `a sheet's dates and units are in the language of its words`() {
        Locale.setDefault(Locale("ur"))
        val moment = at(1, Calendar.JANUARY, 2027)
        assertEquals("1 Jan 2027", DateWords.inLanguageOf(Locale.ENGLISH) { Format.dateOnly(moment) })
        assertEquals("5 bags", DateWords.inLanguageOf(Locale.ENGLISH) { Format.qty(5.0, "bag") })
        assertTrue("the app's own language comes back", Format.dateOnly(moment).contains("\u062C\u0646\u0648\u0631\u06CC"))
        runCatching { DateWords.inLanguageOf(Locale.ENGLISH) { error("a page that could not be drawn") } }
        assertTrue("and after a failure too", Format.dateOnly(moment).contains("\u062C\u0646\u0648\u0631\u06CC"))
    }

    @Test
    fun `an Urdu sentence that begins with a Latin name is still an Urdu line`() {
        for (l in listOf("ur", "sd", "fa", "ar")) {
            val text = File(StringsFiles.root, "app/src/main/res/values-$l/strings.xml").readText()
            fun said(name: String) = Regex("name=\"$name\">([^<]*)<").find(text)!!.groupValues[1]
                .replace(Regex("\\\\u([0-9a-fA-F]{4})")) { it.groupValues[1].toInt(16).toChar().toString() }
            for (name in listOf("entry_header_gave", "entry_preview_title")) {
                val line = said(name).replace("%1\$s", "Test Wholesale").replace("%2\$s", "Rs 500")
                val b = Bidi(line, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT)
                assertFalse("$l $name: $line", b.baseIsLeftToRight())
            }
            val season = said("season_rabi").replace("%1\$d", "2026").replace("%2\$02d", "27")
            assertTrue("$l: ${fromTheRight(season)}", fromTheRight(season).contains("2026-27"))
        }
    }

    @Test
    fun `eleven at night is night, in the four languages that say so`() {
        val night = at(4, Calendar.OCTOBER, 2026, 23)
        assertEquals("11:00 \u0631\u0627\u062A", DateWords.format("h:mm a", night, Locale("ur")))
        assertEquals("11:00 \u0631\u0627\u062A", DateWords.format("h:mm a", night, Locale("sd")))
        assertEquals("11:00 \u0930\u093E\u0924", DateWords.format("h:mm a", night, Locale("hi")))
        assertEquals("11:00 \u09B0\u09BE\u09A4", DateWords.format("h:mm a", night, Locale("bn")))
        assertEquals("11:00 PM", DateWords.format("h:mm a", night, Locale.ENGLISH))
        // One formatter is used again and again: each hour gets its own word.
        assertEquals("9:00 \u0635\u0628\u062D", DateWords.format("h:mm a", at(4, Calendar.OCTOBER, 2026, 9), Locale("ur")))
        assertEquals("1:00 \u0631\u0627\u062A", DateWords.format("h:mm a", at(4, Calendar.OCTOBER, 2026, 1), Locale("ur")))
    }

    @Test
    fun `English counts its units and nothing else does`() {
        assertEquals("bottle", UnitWords.counted("bottle", 1.0, Locale.ENGLISH))
        assertEquals("bottles", UnitWords.counted("bottle", 24.0, Locale.ENGLISH))
        assertEquals("boxes", UnitWords.counted("box", 0.0, Locale.ENGLISH))
        assertEquals("kg", UnitWords.counted("kg", 5.0, Locale.ENGLISH))
        assertEquals("roll", UnitWords.counted("roll", 5.0, Locale.ENGLISH))
        assertEquals(UnitWords.label("bottle", Locale("ur")), UnitWords.counted("bottle", 24.0, Locale("ur")))
    }

    @Test
    fun `Insights says that its figures are sales and khata entries`() {
        val text = File(StringsFiles.root, "app/src/main/res/values/strings.xml").readText()
        assertTrue(text.contains("name=\"insights_today_given\">Sold<"))
        assertTrue(text.substringAfter("<plurals name=\"entries_today\">").substringBefore("</plurals>").contains("%d khata entries today"))
    }

    private companion object { const val MARKS = "\u200E\u200F\u202A\u202B\u202C\u2066\u2067\u2068\u2069" }
}
