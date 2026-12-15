package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch C of 15 Dec 2026, one root family: words in front of (or behind) a sentence changed its reading. BC-1204 (money: an answer, a
 * laugh, a hurry or a thanks in front of an English entry drafted the OTHER side), BC-1206 (mood words changed the kind of a reading),
 * BC-1205 (a thanks in front swallowed the question), BC-1201 (a laugh beside his story made it small talk) and BC-1191 (money: the bare
 * "de" in Urdu or Hindi letters drafted "I got" where the Roman form asks the side). The shared fix: [HudhudQuiet] sets the quiet words at
 * the sentence's edges aside before the kind gate and every reader; VoiceEntry never takes such a word for the man who gave. Invented names
 * and amounts only.
 */
class HudhudBatchCTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model (app/src/main/assets/hudhud/sense.bin) is needed" }) }

    private val book = listOf("Faisal", "Nadeem Traders", "Bilal Ahmad", "Sajid", "Zubair").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, names: List<Hudhud.Name> = book): Ask {
        val a = Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())
        return (a as? Ask.Guessed)?.ask ?: a
    }

    private fun entry(s: String, names: List<Hudhud.Name> = book): Ask.Entry {
        val a = read(s, names)
        assertTrue("$s -> $a", a is Ask.Entry)
        return a as Ask.Entry
    }

    private fun drafts(a: Ask): Boolean = when (a) {
        is Ask.Entry, is Ask.Entries -> true
        is Ask.Guessed -> drafts(a.ask)
        is Ask.Now -> drafts(a.ask)
        is Ask.Both -> drafts(a.first) || drafts(a.second)
        is Ask.DidYouMean -> a.unsure != Hudhud.Unsure.SIDE && a.options.any { drafts(it) }
        else -> false
    }

    private fun asksSide(a: Ask): Boolean = a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.SIDE

    // ------------------------------------------------------------------------------------------------ BC-1204 (money)

    @Test fun `a word in front of an English entry never turns its side`() {
        val fronts = listOf("ok", "okay", "right,", "jaldi", "haha", "lol", "thanks,", "shukriya,", "quick,", "yaar", "bro", "hmm", "acha")
        for (f in fronts) {
            assertTrue("$f gave", entry("$f gave Faisal 700").isGiven)
            assertTrue("$f paid", entry("$f paid Nadeem Traders 4000").isGiven)
            assertTrue("$f sent", entry("$f sent Sajid 300").isGiven)
            assertFalse("$f received", entry("$f received 250 from Zubair").isGiven)
            assertFalse("$f got", entry("$f got 900 from Faisal").isGiven)
        }
        assertTrue(entry("jaldi gave him 600").isGiven)
        assertTrue(entry("ok gave 800 to Sajid").isGiven)
    }

    @Test fun `a man named in front still gave, and the words that were read right stay right`() {
        assertFalse(entry("Faisal gave 700").isGiven)
        assertFalse(entry("Zubair paid 450").isGiven)
        assertFalse(entry("ok Faisal gave me 700").isGiven)
        assertTrue(entry("I gave Faisal 700").isGiven)
        assertTrue(entry("today gave Faisal 700").isGiven)
        assertTrue(entry("please gave Faisal 700").isGiven)
        assertTrue(entry("gave Faisal 700 haha").isGiven)
        // After a name the honorific is his (the review sweep's "Kamran bhai sent 500"); the front words are nobody only in front.
        assertFalse(entry("Faisal bhai sent 500").isGiven)
        assertFalse(entry("Faisal ji paid 500").isGiven)
        assertFalse(entry("Faisal returned 500").isGiven)
        assertTrue(entry("ok returned 500 to Faisal").isGiven)
    }

    @Test fun `a thanks in front of an Urdu entry keeps its side`() {
        assertFalse(entry("thanks Faisal ne 500 diye").isGiven)
        assertFalse(entry("shukriya, Sajid ne 300 diye").isGiven)
        assertTrue(entry("shukriya, maine Sajid ko 300 diye").isGiven)
        assertTrue(entry("haha Faisal ko 500 diye").isGiven)
        assertTrue(entry("Faisal ko 500 diye shukriya").isGiven)
    }

    // ------------------------------------------------------------------------------------------------ BC-1191 (money)

    @Test fun `the bare de with no day and no maybe word asks the side in every script`() {
        for (s in listOf("Faisal 500 de", "فیصل 500 دے", "फ़ैसल 500 दे", "फैसल 500 दें", "ساجد 700 دے", "आज फैसल 500 दे")) {
            val a = read(s)
            assertTrue("$s -> $a", asksSide(a))
        }
        // A man marked by ko is given to, as before; a promise is no entry; a done giving is drafted.
        assertTrue(entry("فیصل کو 500 دے").isGiven)
        assertFalse(drafts(read("فیصل 500 دے گا")))
        assertTrue(entry("فیصل کو 500 دیے").isGiven)
        assertFalse(entry("فیصل نے 500 دیے").isGiven)
    }

    // ------------------------------------------------------------------------------------------------ BC-1205

    @Test fun `a thanks in front never swallows the question after it`() {
        assertEquals(Ask.Cashbook(VoiceQuestion.Window.TODAY), read("shukriya, aaj ka kharcha"))
        assertEquals(Ask.Cashbook(VoiceQuestion.Window.TODAY), read("meherbani, aaj ka kharcha"))
        assertEquals(Ask.Cashbook(VoiceQuestion.Window.TODAY), read("thanks, today's expenses"))
        assertEquals(Ask.Hello, read("shukriya, hello"))
        assertEquals(Ask.Abilities, read("thanks, PIN kaise badlun"))
        assertEquals(Ask.Abilities, read("shukriya, backup kaise lete hain"))
        assertEquals(Ask.Parties(listOf(1L)), read("Faisal ka balance batao, shukriya"))
    }

    @Test fun `a thanks with nothing of a question after it is still the thanks`() {
        for (s in listOf("shukriya", "thanks", "thank you", "thanks bhai", "shukriya Hudhud", "thank you Hudhud", "shukriya, kuch nahi",
            "thanks, kuch nahi", "shukriya tafseel se", "bohat shukriya", "theek hai, shukriya", "okay so thank you", "hello shukriya",
            "thank you very much indeed my friend", "thanks for the help", "terima kasih atas bantuannya",
            "shukriya, rehmat ho aap par")) {
            val a = read(s)
            assertTrue("$s -> $a", a is Ask.Chat && a.talk == Hudhud.Talk.THANKS)
        }
    }

    // ------------------------------------------------------------------------------------------------ BC-1201

    @Test fun `a laugh beside his story is still his story`() {
        for (s in listOf("Hudhud ka qissa sunao", "haha Hudhud ka qissa sunao", "lol Hudhud ka qissa sunao", "Hudhud ka qissa sunao haha",
            "haha apna qissa sunao", "hehe apni kahani sunao", "Hudhud ka qissa sunao 😂")) {
            assertEquals(s, Ask.About(Hudhud.AboutTopic.HOOPOE_STORY), read(s))
        }
    }

    // ------------------------------------------------------------------------------------------------ BC-1206

    @Test fun `a mood word changes no reading's kind`() {
        assertEquals(Ask.Unknown, read("jaldi kuch nahi"))
        assertEquals(Ask.Unknown, read("lol kuch bhi nahi"))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GIVE), read("yaar how much do I owe"))
        assertEquals(Ask.Chat(Hudhud.Talk.FINE), read("haha theek hai"))
        assertTrue(entry("Bilal Ahmad ne 3 bori DAP li tafseel se").ids == listOf(3L))
        assertFalse(entry("he paid 300 tafseel se").isGiven)
        assertEquals(Ask.Parties(listOf(1L)), read("lol Faisal ka balance"))
        assertEquals(Ask.Parties(listOf(1L)), read("Faisal ka balance 😂"))
    }

    @Test fun `an account asked in detail is its details, and detail behind another question is that question`() {
        assertEquals(Ask.Person(listOf(1L), Hudhud.Facet.DETAILS), read("Faisal ka balance tafseel se"))
        assertEquals(Ask.Person(listOf(1L), Hudhud.Facet.DETAILS), read("فیصل کا کھاتہ دکھاؤ تفصیل سے"))
        val moved = read("Faisal ne kal kitna diya tafseel se")
        assertTrue("$moved", moved is Ask.Moved)
    }

    @Test fun `the words that carry meaning are never set aside`() {
        // The voice's speed, a question of who he is, a joke asked for, a vocative's reading of its own.
        assertEquals(Ask.Voice(Hudhud.VoiceChange.FASTER), read("jaldi bolo"))
        assertEquals(Ask.Voice(Hudhud.VoiceChange.FASTER), read("jaldi jaldi bolo"))
        assertEquals(Ask.Chat(Hudhud.Talk.WHO_ARE_YOU), read("haha tum kaun ho"))
        assertEquals(read("joke sunao"), read("haha joke sunao"))
        assertEquals(read("haha"), read("haha"))
        // A word of a name the book holds is the man.
        val yar = listOf(Hudhud.Name(1L, "Yar Muhammad"), Hudhud.Name(2L, "Sajid"))
        assertEquals(listOf(1L), entry("Yar Muhammad ko 500 diye", yar).ids)
        assertEquals(listOf(1L), entry("yar muhammad ko 500 diye", yar).ids)
    }

    @Test fun `the quiet core keeps the sentence when nothing of a question is left`() {
        val names = book
        assertEquals("haha", HudhudQuiet.core("haha", names).text)
        assertEquals("thanks bhai", HudhudQuiet.core("thanks bhai", names).text)
        assertEquals("jaldi bolo", HudhudQuiet.core("jaldi bolo", names).text)
        assertEquals("gave Faisal 700", HudhudQuiet.core("haha gave Faisal 700", names).text)
        assertEquals("aaj ka kharcha", HudhudQuiet.core("shukriya, aaj ka kharcha !!", names).text.removeSuffix(" !!"))
        val d = HudhudQuiet.core("Faisal ka balance tafseel se", names)
        assertEquals("Faisal ka balance", d.text)
        assertTrue(d.detail)
    }
}
