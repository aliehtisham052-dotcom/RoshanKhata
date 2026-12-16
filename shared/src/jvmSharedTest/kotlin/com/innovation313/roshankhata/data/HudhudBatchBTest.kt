package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch B of 15 Dec 2026: BC-1184 (a payment that may come, said with the bare "de", drafted "I got"), BC-1183 (a two-way noun of
 * money drafted opposite sides by script; the owner's decision: ask the side) and BC-1182 (a Hindi name whose nukta the sentence lost
 * never met its Urdu-script spelling). Invented names and amounts only.
 */
class HudhudBatchBTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model (app/src/main/assets/hudhud/sense.bin) is needed" }) }

    private val book = listOf("Kamran", "Saleem Raza", "Tahir", "Sajid").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, names: List<Hudhud.Name> = book): Ask {
        val a = Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())
        return (a as? Ask.Guessed)?.ask ?: a
    }

    private fun entry(s: String, names: List<Hudhud.Name> = book): Ask.Entry {
        val a = read(s, names)
        assertTrue("$s -> $a", a is Ask.Entry)
        return a as Ask.Entry
    }

    /** Whether a reading offers any money entry: drafted, several, or a choice among entries. */
    private fun drafts(a: Ask): Boolean = when (a) {
        is Ask.Entry, is Ask.Entries -> true
        is Ask.Guessed -> drafts(a.ask)
        is Ask.Now -> drafts(a.ask)
        is Ask.Both -> drafts(a.first) || drafts(a.second)
        is Ask.DidYouMean -> a.options.any { drafts(it) }
        else -> false
    }

    // ------------------------------------------------------------------------------------------------ BC-1184

    @Test fun `a payment that may come tomorrow is no entry in any script`() {
        for (s in listOf("کامران کل 500 دے", "ممکن ہے کامران کل 500 دے", "ہو سکتا ہے کامران کل 500 دے", "कामरान कल 500 दे",
            "ho sakta hai Kamran kal 500 de", "mumkin hai Kamran kal 500 de", "हो सकता है कामरान कल 500 दे", "मुमकिन है कामरान कल 500 दे",
            "Kamran parson 500 de", "کامران پرسوں 500 دے", "कामरान परसों 500 दे", "ہو سکتا ہے ساجد پرسوں 700 دے", "کامران کل 500 دیں",
            "कामरान कल 500 दें", "Kamran kal 500 dein", "Kamran kal 500 de", "کامران کل 500 لے", "Kamran kal 500 le",
            "shayad Kamran kal 500 de", "Kamran kal 500 ada kare")) {
            val a = read(s)
            assertFalse("$s -> $a", drafts(a))
        }
    }

    @Test fun `a word of maybe before the figure is a guess, as shayad is`() {
        for (s in listOf("ho sakta hai Kamran ne kal 500 diye", "ہو سکتا ہے کامران نے کل 500 دیے", "mumkin hai Kamran ne 500 diye",
            "हो सकता है कामरान ने 500 दिए")) {
            val a = read(s)
            assertFalse("$s -> $a", drafts(a))
        }
        assertTrue(VoiceQuestion.maybeBefore("ho sakta hai Kamran ne 500 diye"))
        assertFalse("after the figure it is not before it", VoiceQuestion.maybeBefore("Kamran ne 500 diye ho sakta hai"))
    }

    @Test fun `a payment done, an order to the owner and a condition read as before`() {
        // Done: the "de" has its own verb after it.
        for (s in listOf("Kamran ne kal 500 de diye", "کامران نے کل 500 دے دیے", "कामरान ने कल 500 दे दिए", "Kamran kal 500 de gaya",
            "کامران کل 500 دے گیا", "Kamran ne 500 diye", "Kamran ne 500 diye, ho sakta hai baqi kal de")) {
            val e = entry(s)
            assertFalse("$s drafted 'I gave'", e.isGiven)
            assertEquals(s, 500.0, e.amount, 0.0)
            assertEquals(s, listOf(1L), e.ids)
        }
        assertTrue(entry("Kamran ne kal 500 liye").isGiven)
        assertTrue(entry("Kamran kal 500 le gaya").isGiven)
        // An order to the owner, the man marked: never drafted by itself. Since BC-1350 (16 Dec 2026, batch G) the amount is kept and the side
        // asked, the shop giving first (before, the 500 was lost); with a day said it reads as before.
        for (s in listOf("Kamran ko 500 de do", "کامران کو 500 دے دو", "कामरान को 500 दे दो")) {
            val a = read(s)
            assertTrue("$s -> $a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.SIDE && (a.options[0] as Ask.Entry).isGiven &&
                a.options.all { (it as Ask.Entry).amount == 500.0 })
        }
        assertFalse(drafts(read("Kamran ko kal 500 de do")))
        val marked = read("Kamran ko kal 500 de")
        assertTrue("an order with the man marked is asked as before: $marked", marked is Ask.DidYouMean && marked.unsure == Hudhud.Unsure.SIDE)
        // A condition and the future with "ga" were held already.
        for (s in listOf("agar Kamran 500 de to likh lo", "اگر کامران 500 دے تو لکھ لو")) assertFalse(s, drafts(read(s)))
        assertEquals(Ask.WhenPays(listOf(1L)), read("Kamran kal 500 dega"))
        assertEquals(Ask.WhenPays(listOf(1L)), read("کامران کل 500 دے گا"))
        assertTrue(VoiceQuestion.mayCome("Kamran kal 500 de"))
        assertFalse(VoiceQuestion.mayCome("Kamran ne kal 500 de diye"))
        assertFalse(VoiceQuestion.mayCome("Kamran ko kal 500 de"))
    }

    // ------------------------------------------------------------------------------------------------ BC-1183

    @Test fun `a two-way noun with no side said asks the side in every script`() {
        for (s in listOf("کامران کی 500 کی ادائیگی", "کامران کی 500 کی خریداری", "Kamran ki 500 ki adaigi", "Kamran ki 500 ki kharidari",
            "कामरान की 500 की खरीदारी", "कामरान का 500 का भुगतान", "Kamran ki 500 ki payment", "کامران کی 500 کی پیمنٹ", "Kamran ki adaigi 500",
            "Kamran 500 adaigi", "Kamran ka 500 ka bhugtan", "Kamran ki 500 ki khareed", "Kamran ki 500 ki adaigi hui", "Kamran ki 500 ki len den")) {
            val a = read(s)
            assertTrue("$s -> $a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.SIDE)
            val sides = (a as Ask.DidYouMean).options.map { (it as Ask.Entry).isGiven }.toSet()
            assertEquals(s, setOf(true, false), sides)
            assertTrue(s, a.options.all { (it as Ask.Entry).ids == listOf(1L) && it.amount == 500.0 })
        }
    }

    @Test fun `a two-way noun with its side said keeps the side, and a return is still got`() {
        assertFalse(entry("Kamran ki 500 ki adaigi aa gayi").isGiven)
        assertFalse(entry("کامران کی 500 کی ادائیگی آ گئی").isGiven)
        assertTrue(entry("Kamran ko 500 ki adaigi kar di").isGiven)
        assertTrue(entry("کامران کو 500 کی ادائیگی کر دی").isGiven)
        assertFalse(entry("Kamran ne 500 ki adaigi ki").isGiven)
        assertFalse(entry("کامران نے 500 کی ادائیگی کی").isGiven)
        assertFalse(entry("Kamran ki 500 ki wapsi").isGiven)
        assertFalse(entry("کامران کی 500 کی واپسی").isGiven)
    }

    // ------------------------------------------------------------------------------------------------ BC-1182

    @Test fun `a bare ja is read as z too against the Urdu script, and the j it is written ranks first`() {
        assertEquals("mumtaz", HudhudNameBridge.indicLatinZ("मुमताज"))
        assertNull("no bare ja", HudhudNameBridge.indicLatinZ("कामरान"))
        assertNull("a written nukta is the z already", HudhudNameBridge.indicLatinZ("ज़ैन"))
        val urdu = book + listOf(Hudhud.Name(11L, "ممتاز"), Hudhud.Name(12L, "عزیز"), Hudhud.Name(13L, "ناز"))
        assertEquals(Ask.Parties(listOf(11L)), read("मुमताज़ का बैलेंस", urdu))
        assertEquals(Ask.Parties(listOf(11L)), read("मुमताज का बैलेंस", urdu))
        assertEquals(Ask.Parties(listOf(12L)), read("अज़ीज़ का बैलेंस", urdu))
        assertEquals(listOf(12L), entry("अजीज को 500 दिए", urdu).ids)
        assertEquals(listOf(12L), entry("अज़ीज़ को 500 दिए", urdu).ids)
        assertEquals(Ask.Parties(listOf(13L)), read("नाज़ का बैलेंस", urdu))
        assertEquals(listOf(12L), entry("আজিজ কে 500 দিলাম", urdu).ids)
        // With its "ह" kept apart as well (the review sweep's Shahzad): both ways across the two scripts.
        val hindi = book + Hudhud.Name(14L, "शहज़ाद")
        assertEquals(Ask.Parties(listOf(14L)), read("شہزاد کا بیلنس", hindi))
        assertEquals(listOf(14L), entry("شہزاد کو 500 دیے", hindi).ids)
        val shahzad = book + Hudhud.Name(14L, "شہزاد")
        assertEquals(Ask.Parties(listOf(14L)), read("शहज़ाद का बैलेंस", shahzad))
        assertEquals(listOf(14L), entry("शहजाद को 500 दिए", shahzad).ids)
        // The j a word is written with outranks the z it may be: a Jamil and a Zamil, a Raja and a Raza, a Raj and a Raz.
        // (Each pair in a book of its own: "राजा" also begins "راج", a reading older than this batch.)
        fun two(a: String, b: String) = listOf(Hudhud.Name(21L, a), Hudhud.Name(22L, b), Hudhud.Name(1L, "Kamran"))
        assertEquals(Ask.Parties(listOf(21L)), read("जमील का बैलेंस", two("جمیل", "زمیل")))
        assertEquals(Ask.Parties(listOf(22L)), read("जमील का बैलेंस", two("کامل", "زمیل")))
        assertEquals(Ask.Parties(listOf(21L)), read("राजा का बैलेंस", two("راجہ", "رضا")))
        assertEquals(Ask.Parties(listOf(21L)), read("राज का बैलेंस", two("راج", "راز")))
        // Ordinary words with a ja name nobody.
        assertEquals(Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), read("आज की बिक्री", urdu))
    }

    @Test fun `the nukta z stays exact against a Latin spelling (BC-946)`() {
        val latin = book + listOf(Hudhud.Name(31L, "Zain"), Hudhud.Name(32L, "Jain"))
        assertEquals(listOf(31L), entry("ज़ैन को 500 दिए", latin).ids)
    }
}
