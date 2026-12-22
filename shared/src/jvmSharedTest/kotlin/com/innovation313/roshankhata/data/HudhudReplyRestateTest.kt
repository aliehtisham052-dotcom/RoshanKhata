package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.HudhudCoordinator.Outcome
import com.innovation313.roshankhata.data.HudhudReply.Plan
import com.innovation313.roshankhata.data.HudhudReply.Restate
import com.innovation313.roshankhata.words.W
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Restate-first and the one next-step offer (master plan v2 track A, 19 Dec 2026): each template of the registry for its reading, the
 * RESOLVED name only, no line where the meaning is not safe to assert, the card byte-identical under every plan with the extras, the
 * offer only after a full answer and first among the chips, and the strings in all nine locales with their placeholders, no figure
 * and the respectful form. Invented names and amounts only.
 */
class HudhudReplyRestateTest {

    private val people = mapOf(1L to "Adnan Aslam", 2L to "Bilal Ahmad")
    private val products = mapOf(11L to "Urea")
    private fun understood(a: Ask, card: AnswerCard = CARD, outcome: Outcome = Outcome.ACCEPT) =
        HudhudReply.understood(a, card, outcome, { people[it] }, { products[it] })

    private val CARD = AnswerCard(AnswerCard.Mood.CALM, label = "Adnan Aslam", figure = "Rs 4,500", lines = listOf("You will get"), openParty = 1L, money = true)

    @Test fun `each template for its reading, with the resolved name`() {
        assertEquals(HudhudReply.Understood(Restate.BALANCE, "Adnan Aslam"), understood(Ask.Parties(listOf(1L))))
        assertEquals(HudhudReply.Understood(Restate.EXISTS, "Adnan Aslam"), understood(Ask.Exists(listOf(1L), "adnan")))
        val phone = Ask.Person(listOf(2L), Hudhud.Facet.PHONE)
        assertEquals(HudhudReply.Understood(Restate.ABOUT, "Bilal Ahmad", phone), understood(phone))
        val stock = Ask.Goods(listOf(11L), Hudhud.GoodsFacet.STOCK)
        assertEquals(HudhudReply.Understood(Restate.ABOUT, "Urea", stock), understood(stock))
        val moved = Ask.Moved(listOf(1L), VoiceQuestion.Window.TODAY, got = true)
        assertEquals(HudhudReply.Understood(Restate.NAME, "Adnan Aslam"), understood(moved))
        val sales = Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)
        assertEquals(HudhudReply.Understood(Restate.TOPIC, topic = sales), understood(sales))
        val period = Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.LAST_MONTH)
        assertEquals(HudhudReply.Understood(Restate.TOPIC, topic = period), understood(period))
        // "As it stands now" restates its inner reading; a missing record still says what was asked.
        assertEquals(Restate.BALANCE, understood(Ask.Now(Ask.Parties(listOf(1L))))?.kind)
        assertEquals(Restate.TOPIC, understood(sales, outcome = Outcome.NO_DATA)?.kind)
        // Every kind has its own key, each a different word.
        assertEquals(Restate.values().size, Restate.values().map { it.key }.toSet().size)
    }

    @Test fun `no definitive line where the meaning is not safe to assert`() {
        val bal = Ask.Parties(listOf(1L))
        // A guess (its card already says "Samjha: …" and is quiet), a choice, a question back, a refusal, a draft, an error.
        assertNull(understood(Ask.Guessed(bal), CARD.copy(tookAs = "Samjha: Balance", quiet = true), Outcome.SAFE_GUESS))
        assertNull(understood(bal, CARD.copy(choice = true)))
        assertNull(understood(Ask.Parties(listOf(1L, 2L))))
        assertNull(understood(Ask.Exists(listOf(1L, 2L), "x")))
        assertNull(understood(Ask.Exists(emptyList(), "Zubair")))
        assertNull(understood(Ask.Parties(listOf(99L))))
        assertNull(understood(bal, outcome = Outcome.CLARIFY))
        assertNull(understood(bal, outcome = Outcome.REFUSE))
        assertNull(understood(Ask.Entry(500.0, true, listOf(1L), listOf("adnan")), outcome = Outcome.DRAFT))
        assertNull(understood(bal, outcome = Outcome.ERROR))
        assertNull(understood(Ask.NeedName(), outcome = Outcome.CLARIFY))
        assertNull(understood(Ask.Unknown, outcome = Outcome.REFUSE))
        assertNull(understood(Ask.Chat(Hudhud.Talk.HOW_ARE_YOU)))
        assertNull(understood(Ask.Abilities))
        assertNull(understood(bal, CARD.copy(reverent = true)))
    }

    private val sig = HudhudReply.Signals()
    private fun frame(s: HudhudReply.Signals, a: Ask = Ask.Parties(listOf(1L)), outcome: Outcome = Outcome.ACCEPT, offer: Ask? = OFFER) =
        HudhudReply.frame(s, a, CARD, outcome, null, true, emptyList(), understood(a, outcome = outcome), offer)

    private val OFFER = Ask.Person(listOf(1L), Hudhud.Facet.LAST_PAYMENT)
    private val say: (String, String?) -> String = { k, a -> if (a == null) k else "$k($a)" }
    private val extras = HudhudReply.Extras("RESTATE", "OFFER")

    @Test fun `restate rides on the answering plans, the offer only after a full answer`() {
        val plain = frame(sig)
        assertEquals(Plan.PLAIN, plain.plan)
        assertTrue(plain.understood != null && plain.offer == OFFER)
        val warm = frame(sig.copy(said = setOf(HudhudReply.Signal.CASUAL)))
        assertEquals(Plan.WARM, warm.plan); assertTrue(warm.understood != null && warm.offer != null)
        val brief = frame(sig.copy(said = setOf(HudhudReply.Signal.HURRY)))
        assertEquals(Plan.BRIEF, brief.plan); assertTrue(brief.understood != null); assertNull(brief.offer)
        val calm = frame(sig.copy(said = setOf(HudhudReply.Signal.ANNOYED)))
        assertEquals(Plan.CALM, calm.plan); assertNull(calm.offer)
        val same = frame(sig.copy(repeat = 1))
        assertEquals(Plan.SAME_AGAIN, same.plan); assertNull(same.understood); assertNull(same.offer)
        val guide = HudhudReply.frame(sig.copy(again = true, misses = 1), Ask.Voice(Hudhud.VoiceChange.AGAIN), CARD, Outcome.ACCEPT, null, true,
            emptyList(), HudhudReply.Understood(Restate.BALANCE, "Adnan Aslam"), OFFER)
        assertEquals(Plan.GUIDE, guide.plan); assertNull(guide.understood); assertNull(guide.offer)
        // A missing record: what was asked is said, nothing is offered.
        val none = frame(sig, Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), Outcome.NO_DATA)
        assertTrue(none.understood != null); assertNull(none.offer)
        // A draft, a refusal: nothing at all.
        val draft = HudhudReply.frame(sig, Ask.Entry(500.0, true, listOf(1L), listOf("adnan")), CARD, Outcome.DRAFT, null, true, emptyList(),
            HudhudReply.Understood(Restate.BALANCE, "Adnan Aslam"), OFFER)
        assertEquals(HudhudReply.PLAIN, draft)
        assertEquals(HudhudReply.PLAIN, frame(sig, outcome = Outcome.REFUSE))
        // An offer that would write (an entry) is never made.
        assertNull(frame(sig, offer = Ask.Entry(1.0, true, listOf(1L), emptyList())).offer)
    }

    @Test fun `the card is byte-identical under every plan with the extras`() {
        val plans = listOf(
            sig, sig.copy(said = setOf(HudhudReply.Signal.HURRY)), sig.copy(said = setOf(HudhudReply.Signal.CASUAL)),
            sig.copy(said = setOf(HudhudReply.Signal.JOKE)), sig.copy(said = setOf(HudhudReply.Signal.ANNOYED)), sig.copy(repeat = 2),
            sig.copy(said = setOf(HudhudReply.Signal.DETAIL)), sig.copy(said = setOf(HudhudReply.Signal.THANKS))
        )
        for (s in plans) {
            val f = frame(s)
            val shown = HudhudReply.shown(f, CARD, extras, say)
            assertEquals("$s", CARD, shown.card)
            assertTrue("$s", shown.card === CARD)
            // The restate is drawn over the card, the offer under it; neither inside it.
            if (f.understood != null) assertTrue("$s ${shown.lead}", shown.lead!!.endsWith("RESTATE"))
            if (f.offer != null) assertTrue("$s ${shown.tail}", shown.tail!!.endsWith("OFFER"))
            if (f.offer == null) assertFalse("$s", shown.tail.orEmpty().contains("OFFER"))
        }
    }

    @Test fun `what is said - the restate before the card, the offer only after the whole card`() {
        val plain = frame(sig)
        assertEquals("RESTATE card OFFER", HudhudReply.speech(plain, "card", extras, say))
        val brief = frame(sig.copy(said = setOf(HudhudReply.Signal.HURRY)))
        assertEquals("card", HudhudReply.speech(brief, "card", extras, say))
        // Nothing of the card to say (a quiet card, every amount hidden): no restate said over a silence.
        assertNull(HudhudReply.speech(plain, null, extras, say))
        // No extras made (the platform had no words): as before.
        assertEquals("card", HudhudReply.speech(plain, "card", null, say))
    }

    @Test fun `the offer is the first chip, and a pending offer is a choice of one`() {
        val f = frame(sig)
        val chips = HudhudReply.chips(f, listOf(Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), OFFER))
        assertEquals(OFFER, chips.first()); assertEquals(2, chips.size)
        val s = HudhudReply.after(HudhudDialogue.State(book = 1L, who = "o", at = 1L), Ask.Parties(listOf(1L)), false, 2L, sig, f)
        assertEquals(Ask.DidYouMean(listOf(OFFER)), s.pending)
        // A question asked back stays the one pending: an offer never replaces it.
        val back = HudhudReply.after(HudhudDialogue.State(book = 1L, who = "o", at = 1L), Ask.Parties(listOf(1L, 2L)), false, 2L, sig, f)
        assertEquals(Ask.Parties(listOf(1L, 2L)), back.pending)
    }

    // ------------------------------------------------------------------------------------------------------- the strings

    private val KEYS = Restate.values().map { it.key } + listOf(
        W.hudhud_exists_yes, W.hudhud_exists_none, W.hudhud_exists_none_customer, W.hudhud_exists_many, W.hudhud_exists_near,
        W.hudhud_exists_open, W.hudhud_offer_more, W.hudhud_offer_open
    )
    private val LOCALES = listOf("values", "values-b+ur+Latn", "values-ur", "values-sd", "values-ar", "values-fa", "values-in", "values-hi", "values-bn")
    private val ARGS = mapOf(W.hudhud_restate_about to setOf("%1\$s", "%2\$s"), W.hudhud_exists_many to emptySet(),
        W.hudhud_exists_near to emptySet(), W.hudhud_offer_open to emptySet())
    private val NOT_RESPECTFUL = Regex("(?i)\\b(tum|tu|tera|teri|tumhara|kamu|lu)\\b|तुम|तू|तेरा|তুমি|তুই")

    private fun res(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null && !File(dir, "app/src/main/res").isDirectory) dir = dir.parentFile
        return File(requireNotNull(dir) { "the repository's root" }, "app/src/main/res")
    }

    @Test fun `every new key in all nine locales, its placeholders, no figure, respectful`() {
        for (loc in LOCALES) {
            val xml = File(res(), "$loc/strings.xml").readText()
            for (k in KEYS) {
                val m = Regex("<string name=\"$k\">(.*?)</string>").find(xml)
                assertTrue("$loc has no $k", m != null)
                val v = m!!.groupValues[1]
                val want = ARGS[k] ?: setOf("%1\$s")
                assertEquals("$loc $k: $v", want, Regex("%\\d\\$[sd]").findAll(v).map { it.value }.toSet())
                assertFalse("$loc $k has a figure: $v", v.replace(Regex("%\\d\\$[sd]"), "").any { it.isDigit() })
                assertFalse("$loc $k is not in the respectful form: $v", NOT_RESPECTFUL.containsMatchIn(v))
                // The Persian "تو" as a pronoun (standing alone) is never used.
                if (loc == "values-fa") assertFalse("$loc $k: $v", Regex("(^|\\s)تو(\\s|$)").containsMatchIn(v))
            }
        }
    }

    /** BC-2103 (22 Dec 2026): what a figure rests on is said after the card, before the offer, and never over a card with no figure. */
    @Test fun `what a figure rests on - after the card, before the offer, only in a full answer that has a figure`() {
        val withBasis = extras.copy(basis = "BASIS")
        val sales = Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)
        val f = frame(sig, sales)
        assertEquals("BASIS OFFER", HudhudReply.shown(f, CARD, withBasis, say).tail)
        assertEquals("RESTATE card BASIS OFFER", HudhudReply.speech(f, "card", withBasis, say))
        val none = CARD.copy(figure = null, money = false)
        val bare = HudhudReply.frame(sig, sales, none, Outcome.NO_DATA, null, true, emptyList(), understood(sales, none, Outcome.NO_DATA), null)
        assertFalse(HudhudReply.shown(bare, none, withBasis, say).tail.orEmpty().contains("BASIS"))
        assertFalse(HudhudReply.speech(bare, "card", withBasis, say).orEmpty().contains("BASIS"))
        val brief = frame(sig.copy(said = setOf(HudhudReply.Signal.HURRY)), sales)
        assertEquals("card", HudhudReply.speech(brief, "card", withBasis, say))
        val same = frame(sig.copy(repeat = 1), sales)
        assertFalse(HudhudReply.shown(same, CARD, withBasis, say).tail.orEmpty().contains("BASIS"))
    }

    /** Each basis is the side's or the measure's own: a profit never told as a sale, what is to get never as what is to give. */
    @Test fun `the basis of a figure is its own, and holds no figure in any language`() {
        assertEquals(W.hudhud_basis_profit, AnswerBook.basisOf(Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH)))
        assertEquals(W.hudhud_basis_profit, AnswerBook.basisOf(Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.LAST_MONTH)))
        assertEquals(W.hudhud_basis_sales, AnswerBook.basisOf(Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.TODAY)))
        assertEquals(W.hudhud_basis_get, AnswerBook.basisOf(Ask.Now(Ask.Figure(VoiceQuestion.Kind.TO_GET))))
        assertEquals(W.hudhud_basis_give, AnswerBook.basisOf(Ask.Figure(VoiceQuestion.Kind.TO_GIVE)))
        for (a in listOf(Ask.Parties(listOf(1L)), Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST), Ask.Drawer, Ask.Entry(500.0, true, listOf(1L), listOf("adnan")))) assertNull(AnswerBook.basisOf(a))
        for (dir in File("../app/src/main/res").listFiles()!!.filter { it.name.startsWith("values") && File(it, "strings.xml").exists() }) {
            val lines = File(dir, "strings.xml").readLines().filter { it.contains("name=\"hudhud_basis_") }
            if (lines.isEmpty()) continue
            assertEquals(dir.name, 4, lines.size)
            for (l in lines) assertFalse("${dir.name}: $l", l.substringAfter('>').any { it.isDigit() || it == '%' })
        }
    }

    @Test fun `a ranking, the loans, the counter's books and a why say what was understood by the card's heading`() {
        for (a in listOf(Ask.Qarz, Ask.Counter(Hudhud.CounterFacet.BIGGEST), Ask.Why(Hudhud.WhyOf.PROFIT, VoiceQuestion.Window.THIS_MONTH)))
            assertEquals("$a", HudhudReply.Understood(Restate.TOPIC, topic = a, label = CARD.label), understood(a))
    }
}
