package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * A printed hour is the device's own, also after its time zone changed with the app open (BC-2930, 23 Dec 2026). The kept
 * formatters held the zone they were made in: RightToLeftLineTest read 6:00 for 11:00 PM in a long run, once a test with UTC had
 * printed a time on the same thread, though that test had put the zone back.
 */
class ZoneFollowedTest {

    private val at = 1_795_000_000_000L // 18 Nov 2026, 11:06:40 UTC

    @Test fun `the hour follows the zone, in every calendar and language`() {
        val zone = TimeZone.getDefault(); val kind = ShopCalendar.current
        fun said(locale: String) = DateWords.formatter("d MMM, HH:mm", Locale.forLanguageTag(locale)).format(Date(at)).takeLast(5)
        try {
            for (k in listOf(ShopCalendar.Kind.GREGORIAN, ShopCalendar.Kind.JALALI)) for (l in listOf("en", "ur", "hi")) {
                ShopCalendar.current = k
                for ((id, hour) in listOf("UTC" to "11:06", "Asia/Karachi" to "16:06", "Asia/Riyadh" to "14:06", "UTC" to "11:06")) {
                    TimeZone.setDefault(TimeZone.getTimeZone(id)); assertEquals("$k $l $id", hour, said(l))
                }
            }
        } finally { TimeZone.setDefault(zone); ShopCalendar.current = kind }
    }

    /** A test that changes the clock's zone puts it back: in a finally, or after each test. */
    @Test fun `no test leaves the zone changed`() {
        val left = listOf("shared/src", "desktop/src/test", "app/src/test").flatMap { dir ->
            File(StringsFiles.root, dir).walkTopDown().filter { it.extension == "kt" }.filter { f ->
                val text = f.readText(); "TimeZone.setDefault(" in text && !Regex("(finally\\s*\\{|@After\\b)[^@]*TimeZone\\.setDefault\\(").containsMatchIn(text)
            }.map { it.name }
        }
        assertEquals(emptyList<String>(), left)
    }
}
