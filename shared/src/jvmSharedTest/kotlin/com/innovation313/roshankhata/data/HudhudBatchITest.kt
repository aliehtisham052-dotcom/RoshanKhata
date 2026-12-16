package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Engine batch I of 16 Dec 2026. Every sentence is read by the RULES alone and under the shipped sense, and must hold both ways (lesson 163).
 * The classes:
 * - BC-1420 (money): the "aaya" of the shop's giving compound ("दे आया", "de aya") is no word of getting ([VoiceQuestion.gaveAayaAt]).
 * - BC-1421: Roman Urdu "tak" (until) is no Indonesian "not" ([HudhudEveryday.negated]): "kab tak dega" is his promised day.
 * - BC-934: a name holding a word of money ("Mila Bibi"), Roman "or" between two clauses, the microphone's "diye, baqi kal dega".
 * - BC-1430 (money): the man's name stood in, never taken out, when the side is read again ("Mila Bibi ne 700 diye" read "I gave").
 * - BC-1349 (money, umbrella), by class: his promised day said in seven languages (money he will pay or the shop will get FROM him, his
 *   word given), who took a product (its buyers), who is expected to pay (likely payers), the facet words Farsi, Arabic, Sindhi, Bengali and
 *   Indonesian say (limit, number, village, what is left, the godown, who supplies), and Sindhi's calling "ادا" at the end (never "paid").
 * Invented sentences and names only.
 */
class HudhudBatchITest {

    private val shipped = requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model is needed" }

    private val book = listOf("Javed", "Sultan", "Mila Bibi", "Kashif", "Owais").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun unwrap(a: Ask): Ask = when (a) {
        is Ask.Guessed -> unwrap(a.ask)
        is Ask.Now -> unwrap(a.ask)
        else -> a
    }

    private fun read(lang: String, s: String): Ask =
        unwrap(Hudhud.understand(s, book, HudhudRealPages.forApp(lang), lang, emptyList(), null, emptyList()))

    private fun bothWays(check: (String) -> Unit) {
        try {
            HudhudSense.use(null); check("rules only")
            HudhudSense.use(shipped); check("shipped sense")
        } finally {
            HudhudSense.use(shipped)
        }
    }

    private fun entry(a: Ask, amount: Double, given: Boolean, id: Long) = a is Ask.Entry && a.amount == amount && a.isGiven == given && a.ids == listOf(id)

    // ------------------------------------------------------------------------------------------------ BC-1420 (money)

    @Test fun `the shop's went-and-gave compound is given in every spelling`() {
        val cases = listOf(
            Triple("hi", "जावेद को 650 दे आया", 1L), Triple("hi", "सुल्तान को 400 दे आया", 2L), Triple("hi", "जावेद को 650 दे कर आया", 1L),
            Triple("ur-Latn", "Javed ko 650 de aya", 1L), Triple("ur-Latn", "Sultan ko 400 de ke aaya", 2L), Triple("ur", "جاوید کو 650 دے آیا", 1L)
        )
        bothWays { how -> for ((lang, s, id) in cases) { val a = read(lang, s); assertTrue("$how: '$s' read as $a", entry(a, if (id == 1L) 650.0 else 400.0, true, id)) } }
    }

    @Test fun `the giving compound's aaya is no getting in voice entry, the fetching one still is`() {
        assertEquals(null, VoiceEntry.parse("जावेद को 650 दे आया", emptyList(), "hi").isGiven)
        assertEquals(null, VoiceEntry.parse("Javed ko 650 de aya", emptyList(), null).isGiven)
        assertEquals(false, VoiceEntry.parse("Javed se 650 le aaye", emptyList(), null).isGiven)
        assertEquals(false, VoiceEntry.parse("Javed se 650 aaye", emptyList(), null).isGiven)
        assertTrue(VoiceQuestion.gaveAayaAt(listOf("de", "kar", "aaya"), 2))
        assertFalse(VoiceQuestion.gaveAayaAt(listOf("le", "aaya"), 1))
        assertFalse("BC-1431: the plural may be someone else's act", VoiceQuestion.gaveAayaAt(listOf("de", "aaye"), 1))
    }

    @Test fun `a man said bare before the giving compound drafts nothing`() {
        bothWays { how -> for (s in listOf("Javed 650 de aaye", "Javed ne 650 de aaye", "Sultan ko 400 de ke aaye", "Javed ko 650 de aaye")) {
            val a = read("ur-Latn", s); assertTrue("$how: '$s' read as $a", a !is Ask.Entry && a !is Ask.Entries)
        } }
    }

    // ------------------------------------------------------------------------------------------------ BC-1421

    @Test fun `by when will he pay is his promised day`() {
        val cases = listOf("Javed kab tak paise dega" to 1L, "Sultan kab tak dega" to 2L, "Javed paise kab tak dega" to 1L, "kab tak Javed paise dega" to 1L)
        bothWays { how -> for ((s, id) in cases) assertEquals("$how: '$s'", Ask.WhenPays(listOf(id)), read("ur-Latn", s)) }
    }

    @Test fun `until is no not`() {
        for (s in listOf("Javed kab tak paise dega", "aaj tak kitne paise aaye", "abhi tak kis ne paise diye", "abhi tak kaun sa maal sab se zyada bika"))
            assertFalse(s, HudhudEveryday.negated(Hudhud.norm(s)))
        // Indonesian's own "tak" still denies.
        for (s in listOf("siapa yang tak bayar", "uang tak masuk")) assertTrue(s, HudhudEveryday.negated(Hudhud.norm(s)))
        // And a Roman Urdu denial is still one.
        assertTrue(HudhudEveryday.negated(Hudhud.norm("Kis ne abhi tak paise nahi diye")))
    }

    @Test fun `money that came until now is money in, never the unpaid list`() {
        bothWays { how -> for (s in listOf("aaj tak kitne paise aaye", "abhi tak kis ne paise diye")) {
            val a = read("ur-Latn", s)
            assertTrue("$how: '$s' read as $a", a != Ask.Figure(VoiceQuestion.Kind.NOT_PAID))
        } }
    }

    // ------------------------------------------------------------------------------------------------ BC-934, BC-1430 (money)

    @Test fun `a name holding a word of money keeps its side both ways`() {
        bothWays { how ->
            assertTrue(how, entry(read("ur-Latn", "Mila Bibi ko 700 diye"), 700.0, true, 3))
            assertTrue(how, entry(read("ur-Latn", "Mila Bibi ne 700 diye"), 700.0, false, 3))
            assertTrue(how, entry(read("ur-Latn", "Mila Bibi se 700 liye"), 700.0, false, 3))
            // The verb said after the name is still the verb: "ko … mila" is his getting, held as before.
            val a = read("ur-Latn", "Mila Bibi ko 700 mila"); assertTrue("$how: $a", a !is Ask.Entry)
        }
    }

    @Test fun `Roman or between two clauses is and, never between two figures`() {
        bothWays { how ->
            val two = read("ur-Latn", "Kashif ko 500 diye or 300 diye")
            assertTrue("$how: $two", two is Ask.Entries && two.entries.map { it.amount } == listOf(500.0, 300.0) && two.entries.all { it.isGiven && it.ids == listOf(4L) })
            for (s in listOf("Kashif ko 500 or 300 diye", "gave Kashif 500 or paid 300")) {
                val a = read("ur-Latn", s); assertTrue("$how: '$s' read as $a", a !is Ask.Entries && a !is Ask.Entry)
            }
        }
    }

    @Test fun `the microphone drafts the money paid now beside a promise of the rest`() {
        for (s in listOf("Owais ne 700 diye, baqi kal dega", "Owais ne 700 diye baqi kal dega")) assertFalse(s, VoiceQuestion.laterMoneyOnly(s))
        for (s in listOf("Owais kal 700 dega", "Owais 700 dega, baqi diye", "Owais ka 700 hai, kal dega")) assertTrue(s, VoiceQuestion.laterMoneyOnly(s))
        val p = VoiceEntry.parse("Owais ne 700 diye, baqi kal dega", book.map { it.name }, null)
        assertEquals(700.0, p.amount)
        assertEquals(false, p.isGiven)
        assertFalse(VoiceQuestion.moneyNotMoved("Owais ne 700 diye, baqi kal dega"))
    }

    // ------------------------------------------------------------------------------------------------ BC-1349 (money, by class)

    private fun person(lang: String, s: String) = read(lang, s)

    @Test fun `his promised day and his promise are read by the rules in every language`() {
        val day = listOf("fa" to "Javed چه زمانی پول خواهد داد", "bn" to "Javed এর কাছ থেকে কবে টাকা পাবো", "sd" to "Javed کان پئسا ڪڏهن ملندا",
            "id" to "kapan saya bisa terima uang dari Javed", "en" to "when can I expect money from Javed", "ur-Latn" to "Javed se paise kab milenge",
            "ur-Latn" to "zara batao Javed se wusooli kab hogi", "fa" to "کی Javed تسویه میکنه")
        val promise = listOf("ur-Latn" to "Javed ne kab dene ko kaha tha", "sd" to "Javed ڪهڙي تاريخ تي ڏيڻ جو چيو هو", "ar" to "Javed وعدني بأي تاريخ",
            "fa" to "Javed قرار گذاشته چه روزی تسویه کنه", "bn" to "Javed এর ওয়াদার দিন", "id" to "hari yang dijanjikan Javed")
        bothWays { how ->
            for ((l, s) in day) assertEquals("$how: '$s'", Ask.WhenPays(listOf(1L)), person(l, s))
            for ((l, s) in promise) assertEquals("$how: '$s'", Ask.Person(listOf(1L), Hudhud.Facet.PROMISE), person(l, s))
        }
        // Money HE will get ("ko"), or goods to come, is not his paying.
        HudhudSense.use(null)
        try {
            for (s in listOf("Javed ko paise kab milenge", "Javed se maal kab milega")) assertTrue(s, read("ur-Latn", s) != Ask.WhenPays(listOf(1L)))
        } finally { HudhudSense.use(shipped) }
    }

    @Test fun `who took a product is its buyers`() {
        val urea = listOf(Hudhud.Name(100L, "Urea"))
        fun goods(lang: String, s: String) = unwrap(Hudhud.understand(s, book, HudhudRealPages.forApp(lang), lang, urea, null, emptyList()))
        bothWays { how ->
            for ((l, s) in listOf("ur-Latn" to "Urea kis kis ko gaya", "fa" to "Urea را کی برد", "fa" to "چه کسی Urea خرید", "id" to "siapa yang ambil Urea",
                    "id" to "siapa yang beli Urea", "ar" to "Urea راح لمين")) {
                val a = goods(l, s); assertTrue("$how: '$s' read as $a", a is Ask.Goods && a.facet == Hudhud.GoodsFacet.BUYERS)
            }
            val cost = goods("id", "harga beli Urea berapa"); assertTrue("$how: $cost", cost is Ask.Goods && cost.facet == Hudhud.GoodsFacet.COST)
        }
    }

    @Test fun `who is expected to pay is the likely payers, never the shop's payables`() {
        bothWays { how ->
            for (s in listOf("aaj kis kis ke aane ki umeed hai paise dene", "any customer expected to pay today", "aaj kis kis ne paise dene hain"))
                assertEquals("$how: '$s'", Ask.WhenPays(emptyList()), read("ur-Latn", s))
        }
        HudhudSense.use(null)
        try {
            // To whom the shop hopes to pay is its own paying; with no day, who is to pay is the money to get.
            assertTrue(read("ur-Latn", "aaj kis kis ko paise dene ki umeed hai") != Ask.WhenPays(emptyList()))
            assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("ur-Latn", "kis kis ne paise dene hain"))
        } finally { HudhudSense.use(shipped) }
    }

    @Test fun `Sindhi's calling at the end is no payment`() {
        bothWays { how ->
            assertEquals(how, Ask.Count(Hudhud.Thing.CALCULATIONS, VoiceQuestion.Window.TODAY), read("sd", "اڄ ڪيلڪيوليٽر گهڻا دفعا هليو ادا"))
            assertEquals(how, Ask.Collected(VoiceQuestion.Window.TODAY), read("sd", "اڄ ڪيترا پئسا آيا ادا"))
        }
        assertEquals("اڄ ڪيلڪيوليٽر گهڻا دفعا هليو", HudhudQuiet.core("اڄ ڪيلڪيوليٽر گهڻا دفعا هليو ادا", book).text)
        // A figure said: Urdu's "paid" stays.
        assertEquals("Javed ne 500 روپے ادا", HudhudQuiet.core("Javed ne 500 روپے ادا", book).text)
    }

    // The facet words of five languages (Farsi "لیمیت", "شمارش", "روستاست", "گودام", Bengali "সাপ্লাই দেয়", Indonesian "harga terbaik"): their
    // mind words were reverted the same day (D15-26) rather than relearning the sense; they stay in BC-1349 for the next window.
}
