package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Detours keep the talk's man (Marhala 3, the owner's O5, 14 Dec 2026; contract rule S3): a meaning, business knowledge, talk, what
 * he can do, about himself or off the book is answered and the shop's talk goes on from where it was — the question back is
 * dropped, the man ([HudhudDialogue.State.about]) stays. "Danish ka balance?" — "barkat ka matlab?" — "aur us ka number?" is still
 * Danish's number; the meaning question opens nobody. Invented names.
 */
class HudhudKindDetourTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Danish", "Barkat", "Rehmat", "Bahar", "Iqbal", "Insaf", "Nasib", "Bilal", "Raja", "Khushi")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val who = HudhudDialogue.who("owner", reports = true, staff = true)

    private class Talk(var s: HudhudDialogue.State)

    private fun Talk.say(said: String, later: Long = 1L): Ask {
        s = HudhudDialogue.current(s, 1L, who, s.at + later)
        val a = HudhudDialogue.read(said, book, emptyList(), null, s = s)
        s = HudhudDialogue.after(s, a, reverent = false, now = s.at + later)
        return a
    }

    private fun fresh() = Talk(HudhudDialogue.current(HudhudDialogue.State(), 1L, who, 1_000L))

    @Test fun `a meaning question keeps the talk's man and opens nobody`() {
        val t = fresh()
        assertEquals(Ask.Parties(listOf(1L)), t.say("Danish ka balance?"))
        val meaning = t.say("barkat ka matlab?")
        assertNull("$meaning", HudhudDialogue.peopleOf(meaning))
        assertEquals(listOf(1L), t.s.person)
        assertEquals(Ask.Person(listOf(1L), Hudhud.Facet.PHONE), t.say("aur us ka number?"))
    }

    @Test fun `a meaning of the talk's own man's name word opens nobody and keeps him`() {
        val t = fresh()
        t.say("Danish ka balance")
        val m = t.say("danish ka matlab kya hai")
        assertNull("$m", HudhudDialogue.peopleOf(m))
        assertEquals(listOf(1L), t.s.person)
        assertEquals(Ask.Person(listOf(1L), Hudhud.Facet.PHONE), t.say("uska number"))
    }

    @Test fun `talk with book name words leaves the man and opens nobody`() {
        val t = fresh()
        assertEquals(Ask.Parties(listOf(7L)), t.say("Nasib ka balance"))
        for (s in listOf("ye sab nasib ki baat hai", "khushi hui baat kar ke", "cash flow kya hota hai", "karobar mein barkat kaise hoti hai",
                "tumhara naam kya hai", "iqbal ka shair sunao")) {
            val a = t.say(s)
            assertNull("[$s] -> $a", HudhudDialogue.peopleOf(a))
            assertEquals(s, listOf(7L), t.s.person)
            assertNull(s, t.s.pending)
        }
        assertEquals(Ask.Person(listOf(7L), Hudhud.Facet.PHONE), t.say("uska number"))
        // The clock still ends the talk: eleven quiet minutes and "uska number" is nobody's.
        val late = t.say("uska number", later = HudhudDialogue.TIME_OUT_MS + 60_000L)
        assertTrue("$late", 7L !in HudhudDialogue.peopleOf(late).orEmpty())
    }

    @Test fun `a detour drops the question back but keeps the man`() {
        val s = HudhudDialogue.State(1L, who, 1_000L, Ask.Parties(listOf(1L)), Ask.NeedName(Hudhud.Facet.PHONE), Ask.Parties(listOf(1L)))
        for (d in listOf(Ask.Knowledge(KnowKind.GENERAL_GUIDANCE, atom = "K201"), Ask.Abilities, Ask.Chat(Hudhud.Talk.THANKS),
                Ask.OffTopic(Hudhud.OffTopicWhy.GENERAL), Ask.About(Hudhud.AboutTopic.MAKER), Ask.Help("screen_backup"))) {
            val after = HudhudDialogue.after(s, d, reverent = false, now = 1_001L)
            assertEquals("$d", s.about, after.about)
            assertNull("$d", after.pending)
        }
        // A goodbye still ends the talk; a figure of the shop still changes the topic.
        assertNull(HudhudDialogue.after(s, Ask.Chat(Hudhud.Talk.BYE), reverent = false, now = 1_001L).about)
        val sale = Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)
        assertEquals(sale, HudhudDialogue.after(s, sale, reverent = false, now = 1_001L).about)
    }
}
