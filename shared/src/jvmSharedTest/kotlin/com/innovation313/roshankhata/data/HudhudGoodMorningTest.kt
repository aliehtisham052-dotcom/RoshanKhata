package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "Good morning" is a greeting (BC-2912, the owner's yes of 23 Dec 2026): greeted back in every language, with today's account offered
 * one tap away and never opened by itself. Asked for, the day's account opens as before. All names are
 * invented. The card itself: HudhudGoodMorningCardTest.
 */
class HudhudGoodMorningTest {

    private val morning = Hudhud.Ask.Chat(Hudhud.Talk.MORNING)

    private val people = listOf(Hudhud.Name(1, "Subah Khan"), Hudhud.Name(2, "Ali Raza"), Hudhud.Name(3, "Bashir Ahmad"), Hudhud.Name(4, "صبح گل"))
    private val subahOnly = listOf(Hudhud.Name(1, "Subah"), Hudhud.Name(2, "Ali Raza"))

    private fun read(said: String, names: List<Hudhud.Name> = people, s: HudhudDialogue.State = HudhudDialogue.State(), language: String? = null) =
        HudhudDialogue.read(listOf(said), names, emptyList(), language, s = s).second

    private val greetings = listOf(
        "good morning", "Good Morning!", "very good morning", "good morning sir", "good morning Hudhud", "hi Hudhud good morning", "yes, good morning",
        "good morning to you", "a very good morning to you all", "gud morning", "morning",
        "subah bakhair", "subha bakhair", "Subah Bakhair ji", "subah bakhair bhai", "subah bakhair janab", "subah ba khair",
        "صبح بخیر", "صبح بخیر جناب", "صبح بخیر بھائی", "گڈ مارننگ", "صبح بہ خیر",
        "सुप्रभात", "सुप्रभात जी", "गुड मॉर्निंग", "शुभ प्रभात", "सुबह बखैर",
        "সুপ্রভাত", "শুভ সকাল", "শুভ সকাল ভাই", "গুড মর্নিং",
        "صباح الخير", "صباح النور", "صباح الخير يا هدهد",
        "صبح بخير", "صبح بخير سائين", "صبح بخير ادا",
        "صبح بخیر هدهد", "صبح شما بخیر",
        "selamat pagi", "selamat pagi pak", "pagi"
    )

    @Test
    fun `a good morning in nine languages is greeted, whoever is in the book`() {
        val wrong = ArrayList<String>()
        for (g in greetings) for ((which, names) in listOf("no names" to emptyList(), "names" to people, "Subah" to subahOnly)) {
            val got = read(g, names)
            if (got != morning) wrong += "$g ($which): $got"
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test
    fun `asked for, today's account still opens, with a good morning before it too`() {
        val today = read("aaj ka hisaab dikhao")
        assertTrue("$today", HudhudKind.needs(today).isNotEmpty() && today !is Hudhud.Ask.Chat && today != Hudhud.Ask.Unknown)
        assertEquals(today, read("good morning, aaj ka hisaab dikhao"))
        assertEquals(today, read("subah bakhair, aaj ka hisaab dikhao"))
        assertEquals(read("aaj ka hisaab"), read("good morning, aaj ka hisaab"))
        assertEquals(read("آج کا حساب دکھاؤ"), read("صبح بخیر، آج کا حساب دکھاؤ"))
        assertEquals(Hudhud.Ask.Today, read("aaj ka khulasa"))
        assertEquals(Hudhud.Ask.Today, read("good morning, aaj ka khulasa"))
        assertEquals(Hudhud.Ask.Today, read("What's on today?"))
        assertEquals(Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), read("good morning today sales"))
        assertEquals(Hudhud.Ask.Parties(listOf(2L)), read("good morning how much does Ali Raza owe"))
    }

    @Test
    fun `a customer named Subah stays a customer`() {
        for (s in listOf("Subah Khan ka balance", "good morning, Subah Khan ka balance")) {
            val got = read(s)
            assertEquals("$s: $got", listOf(1L), HudhudDialogue.peopleOf(got))
        }
        // "Subah ka ..." alone is the morning's, as "kal ka ..." is yesterday's, before this change and after it: never another man's.
        for (names in listOf(people, subahOnly)) assertEquals(emptyList<Long>(), HudhudDialogue.peopleOf(read("good morning, Subah ka balance", names)).orEmpty())
        val his = read("Subah ko 500 diye", subahOnly)
        assertTrue("$his", his is Hudhud.Ask.Entry && his.ids == listOf(1L))
        val entry = read("Subah Khan ko 500 diye")
        assertTrue("$entry", entry is Hudhud.Ask.Entry && entry.ids == listOf(1L) && entry.isGiven)
        assertFalse("the morning is no man", HudhudDialogue.peopleOf(read("subah bakhair", subahOnly)).orEmpty().isNotEmpty())
    }

    @Test
    fun `yes takes the offer, no leaves it, and a new question is read on its own`() {
        val now = 1_000_000_000L
        val s = HudhudDialogue.after(HudhudDialogue.State(), morning, reverent = false, now = now)
        for (y in listOf("haan", "haan ji", "yes", "ہاں", "हाँ", "ya")) assertEquals(y, Hudhud.Ask.Today, read(y, s = s))
        assertEquals(Hudhud.Ask.Chat(Hudhud.Talk.ADDRESS), read("nahi", s = s))
        for (q in listOf("Ali Raza ka balance", "aaj ki sale", "Bashir ko 500 diye", "shukriya", "good morning")) assertEquals(q, read(q), read(q, s = s))
    }
}
