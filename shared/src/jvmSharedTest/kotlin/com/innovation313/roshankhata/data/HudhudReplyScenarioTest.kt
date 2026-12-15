package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The reply plan (docs/reply-plan-design-15dec2026.md, the owner's D15-12; built 15 Dec 2026): the 51 scenarios of
 * scripts/experiments/reply/scenarios.tsv played as both screens play a turn ([HudhudReplyScenarios.play], the harness's
 * [HudhudReplyScenarios.StandIn] cards), every row right and the hard zeros zero (R1 the card drawn is the book's card, R2 nothing
 * added to a draft, a refusal, an error, a faith or a quiet card, R3 no figure in a plan line, R9 no secret said); BC-1170; the
 * signal words' own edges; the talk's new counts. The real cards over a real book are HudhudReplyCardTest's (CI). Invented names only.
 */
class HudhudReplyScenarioTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped sense model (app/src/main/assets/hudhud/sense.bin)" }) }

    private val parsed = HudhudDialogueScenarios.parse(HudhudReplyScenarios.file())
    private val book = parsed.first
    private val talks = HudhudDialogueScenarios.scenarios(parsed.second)

    private fun played(vararg ids: String): List<HudhudReplyScenarios.Played> =
        ids.flatMap { id -> HudhudReplyScenarios.play(book, requireNotNull(talks[id]) { "no scenario $id" }, HudhudReplyScenarios.StandIn) }

    private fun report(rows: List<HudhudReplyScenarios.Played>): String = rows.filter { !it.ok }.joinToString("\n") { r ->
        "${r.turn.scenario} line ${r.turn.line} \"${r.turn.said}\" -> ${HudhudDialogueScenarios.show(r.ask, book)} plan ${r.frame.plan}: " +
            (r.failures + r.hardZero)
    }

    @Test fun `every reply scenario plays right, with no hard zero`() {
        assertEquals(51, talks.size)
        val all = played(*talks.keys.toTypedArray())
        assertTrue(report(all), all.all { it.ok })
        assertEquals("hard zeros (R1, R2, R3, R9, drafts)", emptyList<String>(), all.flatMap { it.hardZero })
    }

    @Test fun `BC-1170 - say it again after a miss is the guide, after an answer the last card again`() {
        val g1 = played("R-G1")
        val guess = g1[0]
        assertTrue(guess.ask is Hudhud.Ask.Guessed)
        val guide = g1[1]
        assertEquals(HudhudReply.Plan.GUIDE, guide.frame.plan)
        // Not the guess again: the guide's own card, no figure, the guide line; said: the guide line only.
        assertTrue(guide.shown.card !== guess.card)
        assertEquals(listOf(W.hudhud_reply_guide), guide.shown.card.lines)
        assertNull(guide.shown.card.figure)
        assertNull(guide.shown.card.ask)
        assertEquals(W.hudhud_reply_guide, guide.speech)
        // The last sentence's choices first, then the help chip.
        assertEquals((guess.chips + HudhudReply.HELP).distinct(), guide.chips.take((guess.chips + HudhudReply.HELP).distinct().size))
        // "Samajh nahi aya" again after the guide: still the guide (no answer came between).
        val twice = HudhudReplyScenarios.play(book, talks.getValue("R-G1") + talks.getValue("R-G1").last(), HudhudReplyScenarios.StandIn)
        assertEquals(HudhudReply.Plan.GUIDE, twice.last().frame.plan)
        // After an answer it is the engine's AGAIN, the card as it was (R-G3).
        val g3 = played("R-G3")
        assertEquals(HudhudReply.PLAIN, g3[1].frame)
        assertTrue(g3[1].shown.card === g3[0].card)
        // Words he could not place, then "समझ नहीं आया" (R-G2).
        assertEquals(HudhudReply.Plan.GUIDE, played("R-G2")[1].frame.plan)
    }

    @Test fun `a word of another language or out of place is no mood`() {
        val s = HudhudDialogue.State()
        fun said(t: String, lang: String?) = HudhudReply.signals(t, Hudhud.Ask.Unknown, s, typed = false, language = lang).said
        // Urdu's "to" is no Farsi "you"; Farsi's is, in Farsi.
        assertFalse(HudhudReply.Signal.CASUAL in said("دانش کا بیلنس تو بتاؤ", "ur"))
        assertTrue(HudhudReply.Signal.CASUAL in said("تو بگو موجودی اوره چقدره", "fa"))
        // "Bhai" after a name is how a customer is named; in front it is said to Hudhud.
        assertFalse(HudhudReply.Signal.CASUAL in said("Danish bhai ka balance", "ur-Latn"))
        assertTrue(HudhudReply.Signal.CASUAL in said("bhai Danish ka balance", "ur-Latn"))
        // Sindhi's laugh "کل" is Urdu's "kal".
        assertFalse(HudhudReply.Signal.JOKE in said("کل کی سیل", "ur"))
        // "What?" only as the whole sentence asked; an emoji wherever it stands.
        assertFalse(HudhudReply.Signal.CONFUSED in said("what is Danish's balance", "en"))
        assertTrue(HudhudReply.Signal.CONFUSED in said("what?", "en"))
        assertTrue(HudhudReply.Signal.JOKE in said("Danish ka balance😂", "ur-Latn"))
        // Typed punctuation counts; the recogniser's never does.
        val typed = HudhudReply.signals("Danish ka balance??", Hudhud.Ask.Unknown, s, typed = true, language = "ur-Latn").said
        val spoken = HudhudReply.signals("Danish ka balance??", Hudhud.Ask.Unknown, s, typed = false, language = "ur-Latn").said
        assertTrue(HudhudReply.Signal.HURRY in typed)
        assertFalse(HudhudReply.Signal.HURRY in spoken)
        // One product's capitals are no shouting; three words of capitals are.
        assertFalse(HudhudReply.Signal.ANNOYED in HudhudReply.signals("DAP ka rate", Hudhud.Ask.Unknown, s, true, "ur-Latn").said)
        assertTrue(HudhudReply.Signal.ANNOYED in HudhudReply.signals("WHY SO LATE Danish", Hudhud.Ask.Unknown, s, true, "en").said)
        assertEquals("ur-Latn", HudhudReply.languageOf("b+ur+Latn"))
        assertEquals("ur-Latn", HudhudReply.languageOf("ur-Latn-PK"))
        assertEquals("in", HudhudReply.languageOf("id-ID"))
        assertEquals("fa", HudhudReply.languageOf("fa-IR"))
    }

    @Test fun `the talk keeps only counts, and they start again with the talk`() {
        val owner = HudhudDialogueScenarios.OWNER
        val t0 = 5_000_000L
        val danish = Hudhud.Ask.Parties(listOf(1L))
        var s = HudhudDialogue.current(HudhudDialogue.State(), 1L, owner, t0)
        s = HudhudDialogue.after(s, danish, false, t0)
        assertEquals(0, s.same); assertEquals(0, s.misses)
        s = HudhudDialogue.after(s, danish, false, t0 + 1_000)
        assertEquals(1, s.same)
        s = HudhudDialogue.after(s, Hudhud.Ask.Guessed(Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)), false, t0 + 2_000)
        assertEquals(0, s.same); assertEquals(1, s.misses)
        s = HudhudDialogue.after(s, Hudhud.Ask.Unknown, false, t0 + 3_000)
        assertEquals(2, s.misses)
        // "Say it again" changes no count; an answer not corrected ends the misses; a correction is one.
        assertEquals(s, HudhudDialogue.after(s, Hudhud.Ask.Voice(Hudhud.VoiceChange.AGAIN), false, t0 + 4_000))
        s = HudhudDialogue.after(s, danish, false, t0 + 5_000)
        assertEquals(0, s.misses)
        s = HudhudDialogue.after(s, danish, false, t0 + 6_000, corrected = true)
        assertEquals(1, s.misses)
        // A choice of men is a question, not a miss.
        assertFalse(HudhudDialogue.missed(Hudhud.Ask.DidYouMean(listOf(danish), Hudhud.Unsure.PERSON, listOf(1L, 2L))))
        s = s.copy(laughed = true)
        // Ten quiet minutes, or a greeting: a new talk, every count from nought.
        val later = HudhudDialogue.current(s, 1L, owner, t0 + 6_000 + HudhudDialogue.TIME_OUT_MS + 1)
        assertEquals(0, later.same); assertEquals(0, later.misses); assertFalse(later.laughed)
        val hello = HudhudDialogue.after(s, Hudhud.Ask.Salaam, false, t0 + 7_000)
        assertEquals(0, hello.misses); assertFalse(hello.laughed)
    }

    @Test fun `what is said under a plan, and the chips`() {
        val card = AnswerCard(AnswerCard.Mood.CALM, label = "Danish", figure = "Rs 1,200", lines = listOf("a", "b"),
            rows = listOf(AnswerCard.Row(1L, "r", "Rs 1", null)), secrets = listOf("0300 0000007"))
        fun frame(s: HudhudReply.Speak) = HudhudReply.Frame(HudhudReply.Plan.PLAIN, speak = s)
        assertTrue(HudhudReply.spoken(card, frame(HudhudReply.Speak.FULL)) === card)
        assertEquals(emptyList<String>(), HudhudReply.spoken(card, frame(HudhudReply.Speak.FIGURE))!!.lines)
        assertEquals(listOf("a"), HudhudReply.spoken(card, frame(HudhudReply.Speak.FIRST))!!.lines)
        assertEquals(card.secrets, HudhudReply.spoken(card, frame(HudhudReply.Speak.FIRST))!!.secrets)
        assertNull(HudhudReply.spoken(card, frame(HudhudReply.Speak.LEAD_ONLY)))
        // No figure: FIGURE says the first line, or the first row.
        assertEquals(listOf("a"), HudhudReply.spoken(card.copy(figure = null), frame(HudhudReply.Speak.FIGURE))!!.lines)
        assertEquals(1, HudhudReply.spoken(card.copy(figure = null, lines = emptyList()), frame(HudhudReply.Speak.FIGURE))!!.rows.size)
        // A lead is never said over a silence (a quiet card, every amount hidden).
        val warm = HudhudReply.Frame(HudhudReply.Plan.WARM, lead = HudhudReply.Line(W.hudhud_reply_ji))
        assertNull(HudhudReply.speech(warm, null) { k, _ -> k })
        assertEquals("hudhud_reply_ji card", HudhudReply.speech(warm, "card") { k, _ -> k })
        // BRIEF's cap never cuts the card's own choice.
        val brief = HudhudReply.Frame(HudhudReply.Plan.BRIEF, chipsMax = 2)
        val options = (1L..4L).map { Hudhud.Ask.Parties(listOf(it)) }
        assertEquals(4, HudhudReply.chips(brief, options + Hudhud.Ask.Today, options).size)
        assertEquals(2, HudhudReply.chips(brief, listOf(Hudhud.Ask.Today, Hudhud.Ask.Clock, Hudhud.Ask.Abilities)).size)
    }

    @Test fun `a plan line holds no figure, no name but his own, and no casual form`() {
        val keys = listOf(W.hudhud_reply_ji, W.hudhud_reply_ji_named, W.hudhud_reply_light, W.hudhud_reply_sorry, W.hudhud_reply_same,
            W.hudhud_reply_other_way, W.hudhud_reply_guide, W.hudhud_reply_detail_open, W.hudhud_chat_thanks)
        // Every key a plan can put on a line (R4: a new one fails here until it is added on purpose).
        val used = HashSet<String>()
        val parsedAll = talks.keys.flatMap { id -> HudhudReplyScenarios.play(book, talks.getValue(id), HudhudReplyScenarios.StandIn) }
        for (p in parsedAll) { p.frame.lead?.let { used += it.key }; p.frame.tails.forEach { used += it.key } }
        assertTrue("keys outside the approved list: ${used - keys.toSet()}", (used - keys.toSet()).isEmpty())
        // Only ji_named takes an argument, and it is the owner's own name.
        for (p in parsedAll) for (l in listOfNotNull(p.frame.lead) + p.frame.tails) {
            if (l.key != W.hudhud_reply_ji_named) assertNull(l.arg)
        }
    }
}
