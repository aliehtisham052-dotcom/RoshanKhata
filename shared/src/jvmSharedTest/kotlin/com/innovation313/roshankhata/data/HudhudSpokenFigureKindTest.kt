package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.HudhudKind.Kind
import com.innovation313.roshankhata.data.HudhudKind.Reason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-944 (14 Dec 2026, an independent review of 2bc0e09): the kind gate ([HudhudKind]) took a figure as said only when it was in
 * digits, so an entry said in number words with a feeling or a "sunao" after it became small talk or off-book talk: "Rafiq ne paanch
 * sau diye khushi hui" was an entry of 500 that he got before Marhala 3 and a chat after it; "Sher Khan ko paanch sau diye sunao"
 * was off-book ("sher", a poem, and "sunao"). A sum the amount reader reads in number words (a number word with its scale, a hundred
 * or more) is now a figure, so the entry stands. The class, broad-spectrum: given and got, a feeling after or before the sum, a
 * thousand, a quarter hundred, Urdu and Hindi letters. Controls: "ek baat", "do baatein", a bare "hazaar shukriya" and a sum under a
 * hundred stay talk; a word's meaning and "cash flow kya hota hai" stay blocked. Invented names only.
 */
class HudhudSpokenFigureKindTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped sense model (app/src/main/assets/hudhud/sense.bin)" }) }

    private val book = listOf("Rafiq", "Barkat", "Sher Khan", "Danish").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val urdu = listOf("رفیق").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val hindi = listOf("रफ़ीक").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, names: List<Hudhud.Name> = book, lang: String? = null): Ask =
        Hudhud.understand(s, names, emptyList(), lang, emptyList(), null, emptyList())

    private fun entry(s: String, man: Long, amount: Double, given: Boolean, names: List<Hudhud.Name> = book, lang: String? = null) {
        val a = read(s, names, lang)
        assertTrue("[$s] $a", a is Ask.Entry)
        a as Ask.Entry
        assertEquals("[$s]", listOf(man), a.ids)
        assertEquals("[$s]", amount, a.amount, 0.0)
        assertEquals("[$s]", given, a.isGiven)
    }

    @Test fun `an entry said in number words with a feeling or a sunao is an entry`() {
        entry("Rafiq ne paanch sau diye khushi hui", 1L, 500.0, given = false)
        entry("Rafiq ko paanch sau diye maza aaya", 1L, 500.0, given = true)
        entry("Rafiq se baat kar ke paanch sau liye", 1L, 500.0, given = false)
        entry("Barkat ne ek hazar diye bari khushi hui", 2L, 1000.0, given = false)
        entry("Sher Khan ko paanch sau diye sunao", 3L, 500.0, given = true)
        entry("Rafiq ko do sau diye acha laga", 1L, 200.0, given = true)
        entry("Rafiq ko sawa sau diye khushi hui", 1L, 125.0, given = true)
        entry("Rafiq ko five hundred diye maza aaya", 1L, 500.0, given = true)
        entry("رفیق نے پانچ سو دیے خوشی ہوئی", 1L, 500.0, given = false, urdu, "ur")
        entry("रफ़ीक ने पांच सौ दिए खुशी हुई", 1L, 500.0, given = false, hindi, "hi")
    }

    @Test fun `the gate proves the entry by its figure in words`() {
        // Nothing of talk is decided for it: today's path reads it; and as a later guess of the recogniser it is proved data.
        val kd = HudhudKind.decide("Rafiq ne paanch sau diye khushi hui", book, emptyList(), emptyList())
        assertNull("$kd", kd.kind)
        assertTrue(HudhudKind.provesData("Barkat ne ek hazar diye bari khushi hui", book, emptyList(), emptyList()))
    }

    @Test fun `controls - number words that are grammar or an idiom stay talk, and blocked kinds stay blocked`() {
        for (s in listOf("Rafiq ke saath do baatein hui maza aaya", "Rafiq ka hazaar shukriya maza aaya",
            "Rafiq ne hazaar baatein ki maza aaya", "Rafiq ko ek do din mein khushi hui")) {
            val kd = HudhudKind.decide(s, book, emptyList(), emptyList())
            assertEquals("[$s] $kd", Kind.TALK, kd.kind)
            assertNull("[$s] opens nobody", HudhudDialogue.peopleOf(read(s)))
        }
        assertEquals(Reason.R_MEANING_FRAME, HudhudKind.decide("danish ka matlab kya hai", book, emptyList(), emptyList()).reasonCode)
        assertNull(HudhudDialogue.peopleOf(read("danish ka matlab kya hai")))
        assertEquals(Kind.MEANING, HudhudKind.decide("cash flow kya hota hai", book, emptyList(), emptyList()).kind)
        assertTrue(read("cash flow kya hota hai") != Ask.Drawer)
        // The digits' entry is unchanged.
        entry("Rafiq ne 500 diye khushi hui", 1L, 500.0, given = false)
    }
}
