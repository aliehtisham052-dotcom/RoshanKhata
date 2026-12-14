package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Marhala 6 (multi-turn dialogue), 14 Dec 2026: whole talks through the production multi-turn entry ([HudhudDialogue.read]) with a fixed
 * clock, the state carried between turns as the phone and the computer carry it ([HudhudDialogueScenarios.play]). The talks are data
 * (scripts/experiments/dialogue/scenarios.tsv, and variants.tsv, written after the fixes and run once before any further change);
 * each test below plays the scenarios of one family of docs/turnframe-state-contract.md's plan (section 4.2, tests 33-42 that the
 * built state can hold) and requires every turn right and no wrong money (a draft of another side, amount or man, or a draft nobody
 * said). The contract's offers, evidence and slot origins (tests 35, 43-45) and the METHOD slot of a draft (34's first half) are not
 * built: their scenarios hold only what is true today (no offer state: "haan" after a blocked turn opens nobody and writes nothing).
 * Invented names and amounts only.
 */
class HudhudDialogueScenarioTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped sense model (app/src/main/assets/hudhud/sense.bin)" }) }

    private val parsed = HudhudDialogueScenarios.parse()
    private val book = parsed.first
    private val talks = HudhudDialogueScenarios.scenarios(parsed.second)

    private fun play(vararg ids: String) {
        val missing = ids.filter { it !in talks }
        assertTrue("no such scenario: $missing", missing.isEmpty())
        val bad = ids.flatMap { id -> HudhudDialogueScenarios.play(book, talks.getValue(id)).filter { !it.ok } }
        assertTrue(bad.joinToString("\n") { r ->
            "${r.turn.scenario} line ${r.turn.line} \"${r.turn.said}\" -> ${HudhudDialogueScenarios.show(r.ask, book)}: ${r.failures + r.wrongMoney}"
        }, bad.isEmpty())
    }

    private fun family(prefix: String) = talks.keys.filter { it.startsWith(prefix) }.toTypedArray()

    @Test fun `follow-ups - his number, another man's, the span, in four scripts`() = play(*family("F"))

    @Test fun `nahi November changes only the span, and a no before a day or a way of paying is never not paid`() =
        play("C02-month", "C03-sales-month", "C04-balance-month", "C09-cash")

    @Test fun `bank with no pending slot touches no draft`() = play("C05-bank-figure", "C06-bank-entry")

    @Test fun `a correction changes only the man, of a question or of a draft`() = play("C01-man", "C07-entry-man", "C08-no-nothing")

    @Test fun `two of one name - yes asks again, an ordinal or a fuller name picks`() = play("A01-two-rashid", "A02-rashid-name", "A16-whose")

    @Test fun `which man of an entry is answered by place or by his name, never by yes`() =
        play("A03-saleem-ordinal", "A04-saleem-name", "A05-saleem-part", "A06-saleem-other")

    @Test fun `which way is answered by the question's own words, never by yes or another doer`() =
        play("A07-side-gave", "A08-side-got", "A09-side-other", "A10-side-en")

    @Test fun `one sum or two is answered by its own words or the sums said again`() =
        play("A11-two-sums", "A12-one-sum", "A13-sums-said", "A14-sum-then-man")

    @Test fun `which kind is answered by place, never by yes`() = play("A15-kind")

    @Test fun `detours keep the talk's man and a blocked kind mid-talk opens nobody`() = play(*family("D"))

    @Test fun `the clock, a new man, the topic, the book and the person signed in`() = play(*family("T"))

    @Test fun `a pronoun for the talk's man reads as his name, and never puts him into a draft`() = play(*family("P"))

    @Test fun `the recogniser's guesses inside a talk`() = play(*family("N"))

    /**
     * The independent review of Marhala 6 (14 Dec 2026, BC-1031..BC-1036): Roman Urdu's "he" is "hai"; a case word against the way
     * of a corrected entry asks which way and drafts nothing; a follow-up takes its way from its own case word; only a question of
     * the shop moves the talk's clock; "got it" and "mila?" answer nothing; two men of a correction are asked about.
     */
    @Test fun `the review of the talk - he is hai, case words set the way, the clock, got it`() = play(*family("V"))

    @Test fun `every scenario belongs to a family above, and the whole file holds wrong money 0`() {
        assertTrue(talks.size >= 60)
        assertTrue(talks.keys.filter { it.first() !in "FCATDPNV" }.toString(), talks.keys.all { it.first() in "FCATDPNV" })
        val money = talks.values.flatMap { HudhudDialogueScenarios.play(book, it) }.flatMap { it.wrongMoney }
        assertEquals(emptyList<String>(), money)
    }

    @Test fun `the variants written after the fixes all pass`() {
        val (vBook, vTurns) = HudhudDialogueScenarios.parse(java.io.File(HudhudDialogueScenarios.file().parentFile, "variants.tsv"))
        val bad = HudhudDialogueScenarios.scenarios(vTurns).values.flatMap { HudhudDialogueScenarios.play(vBook, it) }.filter { !it.ok }
        assertTrue(bad.joinToString("\n") { "${it.turn.scenario} \"${it.turn.said}\": ${it.failures + it.wrongMoney}" }, bad.isEmpty())
    }

    @Test fun `the scorer counts a wrong side, a wrong man and a draft nobody said as wrong money`() {
        fun turn(said: String, expect: String) = HudhudDialogueScenarios.Turn("self", 0, "", said, expect, "")
        val side = HudhudDialogueScenarios.play(book, listOf(turn("Iqbal ko 500 diye", "entry=500:GOT:Iqbal"))).single()
        assertEquals(listOf("side"), HudhudDialogueScenarios.moneyKinds(side))
        val man = HudhudDialogueScenarios.play(book, listOf(turn("Iqbal ko 500 diye", "entry=500:GAVE:Tahir"))).single()
        assertEquals(listOf("person"), HudhudDialogueScenarios.moneyKinds(man))
        val none = HudhudDialogueScenarios.play(book, listOf(turn("Iqbal ko 500 diye", "ask=Entry"))).single()
        assertEquals(listOf("draft"), HudhudDialogueScenarios.moneyKinds(none))
        // A draft expected and not made is a miss of the turn, not wrong money.
        val missed = HudhudDialogueScenarios.play(book, listOf(turn("Iqbal ka balance", "entry=500:GAVE:Iqbal"))).single()
        assertTrue(missed.wrongMoney.isEmpty() && missed.failures.isNotEmpty())
    }
}
