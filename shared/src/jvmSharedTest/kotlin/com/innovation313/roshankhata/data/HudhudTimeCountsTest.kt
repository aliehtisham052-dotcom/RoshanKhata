package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-829 (8 Dec 2026, found while fixing BC-822..828): a count of time is never money. "Ali Raza ko 3 din pehle 500 diye" was Rs 3 on
 * the Khata microphone (VoiceEntry.parse) and a span question in Hudhud; "10 baje 700 liye" Rs 10, "2 ghante pehle 400 diye" Rs 2,
 * "2 mahine se 3000 baqi" Rs 2 — in Roman Urdu, Urdu letters and Devanagari. Now the count before a word of days, weeks, months,
 * years, hours, minutes, "baje" or "tarikh" is blanked before the amount is read (VoiceEntry.withoutTimeCounts), and "N din / N hafte
 * pehle" is the entry's day, as "kal" and "parson" are (VoiceQuestion.entryDay: daysBack), on both doors.
 *
 * Invented names and amounts only (lesson 80).
 */
class HudhudTimeCountsTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(
        Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Bashir Ahmad"), Hudhud.Name(6, "علی رضا"), Hudhud.Name(7, "अली रज़ा")
    )

    private fun read(s: String): Ask = plain(Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList()))
    private fun plain(a: Ask): Ask = when (a) {
        is Ask.Guessed -> plain(a.ask)
        is Ask.Now -> plain(a.ask)
        else -> a
    }
    private fun mic(s: String): VoiceEntry.Parsed = VoiceEntry.parse(s, names.map { it.name })

    /** Hudhud drafts the amount said for the man named, on [daysBack] days back (null: no one day); the microphone the same. */
    private fun entry(s: String, id: Long, amount: Double, daysBack: Int?) {
        val a = read(s)
        assertTrue("$s read as $a", a is Ask.Entry)
        a as Ask.Entry
        assertEquals("$s: the amount, never the count of time", amount, a.amount, 0.0)
        assertEquals("$s: the man named", listOf(id), a.ids)
        assertEquals("$s: the day", daysBack, a.day?.daysBack)
        val m = mic(s)
        assertEquals("$s: the Khata microphone's amount", amount, m.amount!!, 0.0)
        assertEquals("$s: the Khata microphone's day", daysBack, m.day?.daysBack)
    }

    @Test fun `days and weeks ago are the entry's day and never its amount, in every script`() {
        entry("Ali Raza ko 3 din pehle 500 diye", 1, 500.0, 3)
        entry("Ali Raza ko 500 diye 3 din pehle", 1, 500.0, 3)
        entry("Ali Raza ko 2 hafte pehle 1500 diye", 1, 1500.0, 14)
        entry("Ali Raza ne 2 roz pehle 800 diye", 1, 800.0, 2)
        entry("علی رضا کو 3 دن پہلے 500 دیے", 6, 500.0, 3)
        entry("علی رضا کو 2 ہفتے پہلے 1500 دیے", 6, 1500.0, 14)
        entry("अली रज़ा को 3 दिन पहले 500 दिए", 7, 500.0, 3)
        entry("अली रज़ा को 2 हफ्ते पहले 1500 दिए", 7, 1500.0, 14)
    }

    @Test fun `months, years, hours, minutes, baje and tarikh are no amount, in every script`() {
        entry("Ali Raza ko 1 saal pehle 9000 diye", 1, 9000.0, null)
        entry("Ali Raza ko 2 ghante pehle 400 diye", 1, 400.0, null)
        entry("Ali Raza ko 15 minute pehle 300 diye", 1, 300.0, null)
        entry("Ali Raza ko 3 din ka udhaar 500 diya", 1, 500.0, null)
        entry("Ali Raza ko 3 dino se 500 diye", 1, 500.0, null)
        entry("علی رضا کو 2 مہینے پہلے 1500 دیے", 6, 1500.0, null)
        entry("علی رضا کو 1 سال پہلے 9000 دیے", 6, 9000.0, null)
        entry("علی رضا کو 2 گھنٹے پہلے 400 دیے", 6, 400.0, null)
        entry("अली रज़ा को 2 महीने पहले 1500 दिए", 7, 1500.0, null)
        entry("अली रज़ा को 1 साल पहले 9000 दिए", 7, 9000.0, null)
        entry("अली रज़ा को 2 घंटे पहले 400 दिए", 7, 400.0, null)
        for (s in listOf("Ali Raza ne 10 baje 700 liye", "علی رضا نے 10 بجے 700 دیے", "अली रज़ा ने 10 बजे 700 दिए")) {
            val a = read(s)
            assertTrue("$s read as $a", a is Ask.Entry && a.amount == 700.0)
            assertEquals(s, 700.0, mic(s).amount!!, 0.0)
        }
        for (s in listOf("Ali Raza ne 5 tarikh ko 2000 diye", "Ali Raza ke 2 mahine se 3000 baqi")) {
            assertEquals(s, if ("baqi" in s) 3000.0 else 2000.0, mic(s).amount!!, 0.0)
        }
        // Number words before the time are its count too ("do hafte pehle"), and a count alone is still no amount.
        assertEquals(1500.0, mic("Ali Raza ko do hafte pehle 1500 diye").amount!!, 0.0)
        // The amount said in words too: the reader adds every number word it is left, so the time's were added in (Rs 700, Rs 5,000).
        entry("Ali Raza ko do hafte pehle paanch sau diye", 1, 500.0, 14)
        entry("Ali Raza ko teen din pehle do hazar diye", 1, 2000.0, 3)
        assertNull(mic("Ali Raza ko 3 din pehle diye").amount)
        assertNull(mic("Ali Raza ko teen din pehle diye").amount)
    }

    @Test fun `a figure past the time word's largest count stays money, and three stays three`() {
        // "500 roz" is Rs 500 a day: no time is 500 days said as a count before "roz".
        assertEquals(500.0, mic("Ali Raza ko 500 roz diye").amount!!, 0.0)
        assertEquals(3000.0, mic("Ali Raza ko 3000 tin din pehle diye").amount!!, 0.0)
        assertEquals("  din pehle 500 diye", VoiceEntry.withoutTimeCounts("3 din pehle 500 diye"))
        assertEquals("Ali ko 500 diye", VoiceEntry.withoutTimeCounts("Ali ko 500 diye"))
        // "kal" and "parson" were days already, never numbers.
        entry("Ali Raza ko kal 500 diye", 1, 500.0, 1)
        entry("Ali Raza ko parson 500 diye", 1, 500.0, 2)
    }
}
