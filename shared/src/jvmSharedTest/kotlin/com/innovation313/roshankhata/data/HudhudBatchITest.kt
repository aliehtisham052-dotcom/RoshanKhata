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
            Triple("ur-Latn", "Javed ko 650 de aya", 1L), Triple("ur-Latn", "Sultan ko 400 de ke aaye", 2L), Triple("ur", "جاوید کو 650 دے آئے", 1L)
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
    }

    @Test fun `a man said bare before the giving compound drafts nothing`() {
        bothWays { how -> for (s in listOf("Javed 650 de aaye", "Javed ne 650 de aaye")) {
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
}
