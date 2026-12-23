package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.Hudhud.Talk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * General talk in a tidy book and in a crowded one (23 Dec 2026, BC-2650..BC-2655; the owner said "haan ji, assalam o alaikum" and was
 * shown a list of customers). The sentences are in `hudhud/general_talk.txt`; how they are judged is [HudhudGeneralTalk].
 */
class HudhudGeneralTalkTest {

    /** With the learnt sense the phone has: without it the engine guesses less, and the suite would look better than the phone is. */
    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped sense model" }) }

    /** The readings still wrong on 23 Dec 2026 on the engine with the business questions merged in, over both books (fresh). A ratchet: it only goes down. */
    private val stillWrong = 6

    /** The same, for talk inside a talk that still opened something of the shop's (one in four of the marked rows, ten talks each). */
    private val stillOpenedInside = 0

    @Test fun `general talk is answered as talk in both books`() {
        val rows = HudhudGeneralTalk.rows.filter { !HudhudGeneralTalk.elsewhere(it) }
        assertTrue("${rows.size} rows", rows.size > 1500)
        val s = HudhudGeneralTalk.score(rows, talks = false)
        assertTrue("wrong ${s.misses.size} of ${s.asked}:\n" + s.misses.joinToString("\n"), s.misses.size <= stillWrong)
    }

    /** Every fourth marked sentence, inside every talk: enough to hold the rule, quick enough for every run. */
    @Test fun `talk inside a talk opens nothing`() {
        val rows = HudhudGeneralTalk.rows.filter { it.states && !HudhudGeneralTalk.elsewhere(it) }.filterIndexed { i, _ -> i % 4 == 0 }
        val opened = HudhudGeneralTalk.score(rows, talks = true).misses.filter { it.opened && !it.where.endsWith("fresh") }
        assertTrue("${opened.size} opened:\n" + opened.joinToString("\n"), opened.size <= stillOpenedInside)
    }

    private val now = 1_000_000L
    private fun ask(s: String, b: List<Hudhud.Name>, st: HudhudDialogue.State = HudhudDialogue.State()) =
        HudhudDialogue.read(s, b, emptyList(), "ur", emptyList(), emptyList(), st)
    private fun talk(a: Ask) = HudhudDialogue.after(HudhudDialogue.State(at = now), a, false, now)

    /** The owner's own sentence, whoever is in the book and whatever was asked before it. */
    @Test fun `haan ji assalam o alaikum is a salaam in every book`() {
        for (n in MessyBook.names) for (s in listOf("ہاں جی السلام علیکم", "haan ji, assalam o alaikum")) assertEquals("${n.name}: $s", Ask.Salaam, ask(s, listOf(n)))
        for (a in listOf(Ask.NeedName(null), Ask.Parties(listOf(1L)), Ask.Parties(listOf(1L, 2L)), Ask.Guessed(Ask.NeedName(null)))) {
            assertEquals("$a", Ask.Salaam, ask("ہاں جی السلام علیکم", MessyBook.names, talk(a)))
        }
    }

    /** The contacts a real phone holds that sound like "haan ji" (23 Dec 2026): any one of them alone turned the greeting into "whose?". Phone and computer read through this one reader. */
    @Test fun `contacts that sound like a yes take no greeting`() {
        val alike = listOf("Hanif", "Haneef Ji", "Hanji", "Hansi", "\u06C1\u0627\u0646\u06CC\u06C1", "Haan Ji").mapIndexed { i, n -> Hudhud.Name(700L + i, n) }
        val said = listOf("haan ji, assalam o alaikum", "haan ji assalam o alaikum", "haan g salam", "\u06C1\u0627\u06BA \u062C\u06CC \u0627\u0644\u0633\u0644\u0627\u0645 \u0639\u0644\u06CC\u06A9\u0645",
            "\u0939\u093E\u0901 \u091C\u0940 \u0905\u0938\u094D\u0938\u0932\u093E\u092E \u0905\u0932\u0948\u0915\u0941\u092E")
        for (b in alike.map { listOf(it) } + listOf(alike)) for (s in said) for (lang in listOf("ur", "ur-Latn", "hi", "en")) {
            assertEquals("${b.map { it.name }} $lang: $s", Ask.Salaam, HudhudDialogue.read(s, b, emptyList(), lang, emptyList(), emptyList(), HudhudDialogue.State()))
            assertEquals(HudhudKind.Kind.TALK, Hudhud.kindOf(s, b)?.kind)
        }
        assertEquals(Ask.Parties(listOf(705L)), ask("Haan Ji ka balance", alike))
        assertEquals(Ask.Parties(listOf(705L)), ask("show me Haan Ji account", alike))
        assertEquals("a yes, then the shop's question", Ask.Figure(VoiceQuestion.Kind.TO_GET), ask("haan ji kitne paise lene hain", alike))
    }

    /** BC-2656 (23 Dec 2026): "I have to get", "I have to pay" are owed money and its side; "I have" alone is the drawer. */
    @Test fun `have to is no money in hand`() {
        for (b in listOf(HudhudGolden.names, MessyBook.names)) {
            for (s in listOf("how much money i have to get", "how much money i have to take", "okay how much money do i have to collect", "how much money people have to give me")) assertEquals(s, Ask.Figure(VoiceQuestion.Kind.TO_GET), ask(s, b))
            for (s in listOf("how much money i have to give", "how much money do i have to pay", "give me the list of who i have to pay")) assertEquals(s, Ask.Figure(VoiceQuestion.Kind.TO_GIVE), ask(s, b))
            for (s in listOf("how much money i have", "how much cash do i have")) assertEquals(s, Ask.Drawer, ask(s, b))
        }
    }

    /** BC-2655: no page and no figure of the shop for a question no book holds; a sum of two figures is worked out, never two contacts. */
    @Test fun `what no book holds opens nothing`() {
        for (b in listOf(HudhudGolden.names, MessyBook.names)) {
            for (s in listOf("election kab hain", "\u0627\u0644\u06CC\u06A9\u0634\u0646 \u06A9\u0628 \u06C1\u06CC\u06BA", "meri shadi kab hogi", "duniya ka sab se bara mulk kaun sa hai", "paani kyun geela hota hai", "tell me a story"))
                assertEquals(s, Ask.OffTopic(Hudhud.OffTopicWhy.GENERAL), ask(s, b))
            assertEquals(Ask.OffTopic(Hudhud.OffTopicWhy.SUM, "2 + 2", 4.0), ask("2 aur 2 kitne hote hain", b))
            assertEquals("the shop's own question beside such a word", Ask.Cashbook::class, ask("shadi ka kharcha kitna hua", b)::class)
            assertEquals(Ask.Cashbook::class, ask("aaj pani ka bill kitna aaya", b)::class)
            assertTrue(ask("barish mein sale kitni hui", b) is Ask.Figure)
        }
        assertTrue("two sums given to a man", ask("500 aur 300 Kamran Ali ko diye", HudhudGolden.names) is Ask.Entries)
    }

    /** A real customer called by a word of talk is still found when he is asked for. */
    @Test fun `a customer named by a word of talk is still his own`() {
        val b = MessyBook.names
        assertEquals(Ask.Parties(MessyBook.idsOf("Haan Ji")), ask("Haan Ji ka balance", b))
        assertEquals(Ask.Parties(MessyBook.idsOf("Khushi Muhammad")), ask("haan ji Khushi Muhammad ka balance", b))
        assertEquals(MessyBook.idsOf("Jee Mart"), HudhudDialogue.peopleOf(ask("Jee Mart ka balance", b)))
        assertEquals(MessyBook.idsOf("Mausam Khan"), HudhudDialogue.peopleOf(ask("Mausam Khan ka balance", b)))
        assertEquals(MessyBook.idsOf("Latifa Bibi"), HudhudDialogue.peopleOf(ask("Latifa Bibi", b)))
    }

    /** The yes in front of a question of money never changes its sum or its man (BC-2653). */
    @Test fun `a yes in front leaves the entry as it is`() {
        for (s in listOf("Kamran Ali ko 1,500 diye", "Bilal Ahmad se 750 mile", "Kamran Ali ka balance", "kitne paise lene hain")) {
            for (lead in listOf("haan ji", "acha", "yes", "theek hai")) {
                assertEquals("$lead $s", ask(s, HudhudGolden.names), ask("$lead $s", HudhudGolden.names + Hudhud.Name(500L, "Haan Ji") + Hudhud.Name(501L, "Yes")))
            }
        }
    }

    /** Each mood has its own answer (BC-2654): an apology is not "good to talk with you". */
    @Test fun `apology, scolding, low mood and wishes are told apart`() {
        for ((s, t) in listOf("maaf karna" to Talk.SORRY, "tum bekaar ho" to Talk.SCOLD, "main bohat pareshan hoon" to Talk.LOW, "eid mubarak" to Talk.WISH,
            "i am very sorry" to Talk.SORRY, "you are useless" to Talk.SCOLD, "i am very upset" to Talk.LOW, "happy birthday" to Talk.WISH)) {
            assertEquals(s, Ask.Chat(t), ask(s, MessyBook.names))
        }
    }

    @Test fun `no phrase is made of optional words alone`() = assertEquals(emptyList<String>(), HudhudCourtesy.looseForTest())
}
