package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shared turn ([HudhudTurn.plan], RV1 6.1, 19 Dec 2026) both platforms call, with a stand-in for the book's side: the calibrated
 * word (S5), the scripted three-miss talk ending in the manual route (S7), the act leads (S17: "I only read" once per talk, "Ji haan, is
 * tarah" for a "can I" answered by a page, "Khate ke mutabiq" for an opinion answered by a figure), the restate table's new kinds (S1.1)
 * and that a plan never changes the card the book made. Invented names only.
 */
class HudhudTurnTest {

    private object Book : HudhudTurn.Env {
        override fun text(key: String): String = key
        override fun callMe(): String? = null
        override val reports: Boolean = true
        override fun offer(ask: Hudhud.Ask, card: AnswerCard): Hudhud.Ask? = null
        override fun extras(ask: Hudhud.Ask, frame: HudhudReply.Frame): HudhudReply.Extras? = null
    }

    private val say: (String, String?) -> String = { k, _ -> k }
    private val manual = listOf(Hudhud.Ask.Today, Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK), Hudhud.Ask.Abilities)

    private fun plan(heard: String, ask: Hudhud.Ask, card: AnswerCard, here: HudhudDialogue.State, before: List<Hudhud.Ask> = emptyList()) =
        HudhudTurn.plan(Book, heard, true, ask, card, here, before, emptyList(), emptyList(), "ur-Latn", manual, say)

    private val miss = AnswerCard(AnswerCard.Mood.CALM, lines = listOf("not found"))

    @Test fun `the sync line (F1) is drawn last on its own line under the card and never changes the card or the reading`() {
        val talk = HudhudDialogue.State(book = 1L, who = "owner", at = 1_000L)
        val ask = Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)
        val card = AnswerCard(AnswerCard.Mood.CALM, label = "Sales today", figure = "Rs 1,200", money = true)
        val note = "Last sync 3 hours ago; entries made on the other device since then are not included."
        val plain = plan("aaj ki sale", ask, card, talk)
        val synced = plan("aaj ki sale", ask, card.copy(syncNote = note), talk)
        assertEquals(plain.frame, synced.frame)
        assertEquals(plain.sure, synced.sure)
        assertEquals(plain.shown.lead, synced.shown.lead)
        assertEquals(card.copy(syncNote = note), synced.shown.card)
        assertEquals(listOfNotNull(plain.shown.tail, note).joinToString("\n"), synced.shown.tail)
        assertFalse(plain.shown.tail.orEmpty().contains(note))
        // A blank note is no line.
        assertEquals(plain.shown.tail, plan("aaj ki sale", ask, card.copy(syncNote = " "), talk).shown.tail)
    }

    @Test fun `three misses in a row end in the manual route, never the same prompt a third time`() {
        var talk = HudhudDialogue.State(book = 1L, who = "owner", at = 1_000L)
        val frames = ArrayList<HudhudReply.Frame>()
        for ((i, said) in listOf("bilal ka wo batao", "haan wo", "wohi").withIndex()) {
            val p = plan(said, Hudhud.Ask.Unknown, miss, talk)
            frames += p.frame
            talk = HudhudReply.after(talk, Hudhud.Ask.Unknown, false, 2_000L + i, p.sig, p.frame)
        }
        assertNotEquals(HudhudReply.Plan.GUIDE, frames[0].plan)
        assertNotEquals(HudhudReply.Plan.GUIDE, frames[1].plan)
        val third = frames[2]
        assertEquals(HudhudReply.Plan.GUIDE, third.plan)
        assertEquals(W.hudhud_guide_manual, third.guide)
        assertEquals(W.hudhud_guide_manual, third.lead?.key)
        assertEquals(manual, third.chipsFirst.take(manual.size))
        assertTrue(third.replaces)
        // What the screen shows on the third miss is the manual route, not the miss card again.
        val shown = HudhudReply.shown(third, miss, null, say)
        assertEquals(listOf(W.hudhud_guide_manual), shown.card.lines)
        // An understood turn resets the count: the next miss is a first miss again.
        talk = HudhudReply.after(talk, Hudhud.Ask.Today, false, 3_000L, HudhudReply.Signals(), HudhudReply.PLAIN)
        assertEquals(0, talk.misses)
        assertNotEquals(HudhudReply.Plan.GUIDE, plan("xyz", Hudhud.Ask.Unknown, miss, talk).frame.plan)
    }

    @Test fun `the sorry lead after a miss is no second apology (S8)`() {
        val talk = HudhudDialogue.State(book = 1L, who = "owner", at = 1_000L, last = Hudhud.Ask.Unknown, misses = 1)
        val card = AnswerCard(AnswerCard.Mood.CALM, label = "Ali Raza", figure = "Rs 500", money = true)
        val p = plan("GALAT HAI YE BILKUL, Ali Raza ka", Hudhud.Ask.Parties(listOf(1L)), card, talk)
        assertEquals(HudhudReply.Plan.CALM, p.frame.plan)
        assertEquals(W.hudhud_reply_sorry, p.frame.lead?.key)
    }

    @Test fun `the calibrated word - pakka, andaza, shayad`() {
        val talk = HudhudDialogue.State()
        val figure = AnswerCard(AnswerCard.Mood.CALM, label = "To get", figure = "Rs 900", money = true)
        assertEquals(HudhudTurn.Sure.PAKKA, plan("kitna lena hai", Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET), figure, talk).sure)
        val likely = AnswerCard(AnswerCard.Mood.GOOD, label = "likely", rows = listOf(AnswerCard.Row(1L, "Ali Raza", "Rs 500", null)))
        assertEquals(HudhudTurn.Sure.ANDAZA, plan("kaun dega", Hudhud.Ask.WhenPays(emptyList()), likely, talk).sure)
        assertEquals(HudhudTurn.Sure.ANDAZA, HudhudTurn.sureOf(Hudhud.Ask.Goods(listOf(100L), Hudhud.GoodsFacet.COVER),
            HudhudCoordinator.Verdict(HudhudCoordinator.Outcome.ACCEPT, "x")))
        val guessed = figure.copy(tookAs = "Taken as: To get", quiet = true)
        assertEquals(HudhudTurn.Sure.SHAYAD, plan("lena", Hudhud.Ask.Guessed(Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET)), guessed, talk).sure)
    }

    @Test fun `I only read is said once per talk`() {
        var talk = HudhudDialogue.State(book = 1L, who = "owner", at = 1_000L)
        val card = AnswerCard(AnswerCard.Mood.CALM, lines = listOf("what I can do"), open = ScreenId.FOLLOW_UP)
        val first = plan("ye reminder bhej do", Hudhud.Ask.Abilities, card, talk)
        assertEquals(HudhudAct.Act.REQUEST_ACTION, first.sig.act)
        assertEquals(W.hudhud_act_read_only, first.frame.lead?.key)
        talk = HudhudReply.after(talk, Hudhud.Ask.Abilities, false, 2_000L, first.sig, first.frame)
        assertTrue(talk.toldReadOnly)
        // (Another reading in between, so the second is no "same question again".)
        val second = plan("ye reminder bhej do", Hudhud.Ask.Abilities, card, talk.copy(last = Hudhud.Ask.Today))
        assertNull(second.frame.lead)
        // A new talk says it again.
        assertFalse(HudhudDialogue.State().toldReadOnly)
    }

    @Test fun `the act leads - can I by a page, an opinion by the book's figure`() {
        val talk = HudhudDialogue.State()
        val page = AnswerCard(AnswerCard.Mood.CALM, label = "Khata link", lines = listOf("steps"), ask = Hudhud.Ask.Help("faq_khata_link"))
        val can = plan("kya customer ko link bhejna mumkin hai", Hudhud.Ask.Help("faq_khata_link"), page, talk)
        assertEquals(HudhudAct.Act.ASK_CAN, can.sig.act)
        assertEquals(W.hudhud_act_can_yes, can.frame.lead?.key)
        val low = AnswerCard(AnswerCard.Mood.CARE, label = "Low stock", figure = "3")
        val opinion = plan("mera khayal hai stock kam hai", Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK), low, talk)
        assertEquals(W.hudhud_act_book_says, opinion.frame.lead?.key)
        // The card itself is the book's, untouched.
        assertEquals(low, opinion.shown.card)
        // A refusal gets no lead (the clamp).
        val refused = plan("kya mumkin hai", Hudhud.Ask.Unknown, miss, talk)
        assertNull(refused.frame.lead)
    }

    @Test fun `the restate table covers the records, a man's days, limit, cheques, what he took, advice, counts, comparisons`() {
        val card = AnswerCard(AnswerCard.Mood.CALM, label = "Heading", figure = "Rs 1")
        val person: (Long) -> String? = { if (it == 1L) "Ali Raza" else null }
        fun u(a: Hudhud.Ask) = HudhudReply.understood(a, card, HudhudCoordinator.Outcome.ACCEPT, person) { null }
        assertEquals(HudhudReply.Understood(HudhudReply.Restate.NAME, "Ali Raza"),
            u(Hudhud.Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(1L))))
        assertEquals(HudhudReply.Understood(HudhudReply.Restate.NAME, "Ali Raza"), u(Hudhud.Ask.Cheque(Hudhud.ChequeAsk.VALID, listOf(1L))))
        assertEquals(HudhudReply.Understood(HudhudReply.Restate.NAME, "Ali Raza"), u(Hudhud.Ask.Took(listOf(1L), emptyList())))
        assertEquals(HudhudReply.Restate.NAME, u(Hudhud.Ask.Record(Hudhud.RecordFacet.PLAN, listOf(1L)))?.kind)
        // A staff record's ids are the staff's: never a customer's name.
        assertEquals(HudhudReply.Understood(HudhudReply.Restate.TOPIC, topic = Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAY, listOf(1L)),
            label = "Heading"), u(Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAY, listOf(1L))))
        for (a in listOf(Hudhud.Ask.Advise(Hudhud.AdviseOf.CHASE), Hudhud.Ask.Cheapest(),
            Hudhud.Ask.Compare(Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_MONTH))))
            assertEquals("$a", HudhudReply.Restate.TOPIC, u(a)?.kind)
        // A guess keeps its own "Samjha:" line: no restate.
        assertNull(HudhudReply.understood(Hudhud.Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(1L)), card.copy(tookAs = "x"),
            HudhudCoordinator.Outcome.ACCEPT, person) { null })
    }
}
