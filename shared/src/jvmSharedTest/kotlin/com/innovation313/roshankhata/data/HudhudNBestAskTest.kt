package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.Hudhud.Unsure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-943 (14 Dec 2026, an independent review of 2bc0e09): the recogniser's guesses, best first ([Hudhud.understand] with a list, the
 * path [HudhudDialogue.read] takes for every spoken question). Every [Ask.DidYouMean] was taken as "only a choice" and gave way to a
 * later guess read outright; since BC-930/931 the first guess of a shared first name or a figure "500,600" IS such a question, so the
 * second guess drafted instead: "Saleem ko 500 diye ‖ Salman ko 500 diye" was Salman's entry, "Saleem ko 500 diye ‖ salaam" a greeting
 * (the entry lost), "Rafiq ko 500,600 diye ‖ Rafiq ko 500 diye" an entry of 500. The side question (D15) had the same hole before
 * them. A question of which man, which sum or which way is a firm reading awaiting his tap: it stands. Controls: a plain choice and an
 * unknown first guess still give way; the kind gate's hold (Marhala 3) is HudhudKindGateTest's. Invented names only.
 */
class HudhudNBestAskTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped sense model (app/src/main/assets/hudhud/sense.bin)" }) }

    private val book = listOf("Saleem Raza", "Saleem Butt", "Salman", "Rafiq").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun nBest(vararg guesses: String): Pair<String, Ask> =
        Hudhud.understand(guesses.toList(), book, emptyList(), null, emptyList(), null, emptyList())

    private fun asksWhichSaleem(said: Pair<String, Ask>, first: String, given: Boolean) {
        val (s, a) = said
        assertEquals("the first guess stands", first, s)
        assertTrue("[$s] $a", a is Ask.DidYouMean && a.unsure == Unsure.PERSON)
        a as Ask.DidYouMean
        assertEquals("[$s] both Saleems, never Salman", setOf(1L, 2L), a.men.toSet())
        for (o in a.options) assertEquals("[$s]", given, (o as Ask.Entry).isGiven)
    }

    @Test fun `which man of a shared first name is not replaced by a later guess`() {
        asksWhichSaleem(nBest("Saleem ko 500 diye", "Salman ko 500 diye"), "Saleem ko 500 diye", given = true)
        asksWhichSaleem(nBest("Saleem ne 500 diye", "Salman ne 500 diye"), "Saleem ne 500 diye", given = false)
        // A greeting heard as the second guess never takes the entry away.
        asksWhichSaleem(nBest("Saleem ko 500 diye", "salaam"), "Saleem ko 500 diye", given = true)
    }

    @Test fun `one sum or two is not replaced by a later guess of one sum`() {
        val (s, a) = nBest("Rafiq ko 500,600 diye", "Rafiq ko 500 diye")
        assertEquals("Rafiq ko 500,600 diye", s)
        assertTrue("$a", a is Ask.DidYouMean && a.unsure == Unsure.AMOUNT)
        assertEquals(listOf(500600.0, 500.0, 600.0), (a as Ask.DidYouMean).figures)
    }

    @Test fun `which way the money ran is not replaced by a later guess of another man`() {
        val (s, a) = nBest("Rafiq ke khate mein 500 likho", "Salman ko 500 diye")
        assertEquals("Rafiq ke khate mein 500 likho", s)
        assertTrue("$a", a is Ask.DidYouMean && a.unsure == Unsure.SIDE)
        for (o in (a as Ask.DidYouMean).options) assertEquals(listOf(4L), (o as Ask.Entry).ids)
    }

    @Test fun `the production path asks the same`() {
        val s = HudhudDialogue.State(1L, "owner|r=true|s=true", 1000L)
        val (said, a) = HudhudDialogue.read(listOf("Saleem ko 500 diye", "Salman ko 500 diye"), book, emptyList(), null, s = s)
        assertEquals("Saleem ko 500 diye", said)
        assertTrue("$a", a is Ask.DidYouMean && a.unsure == Unsure.PERSON)
    }

    @Test fun `controls - an unknown first guess still gives way, and a first guess read outright stands`() {
        // The first guess Hudhud does not know: the later firm question is the first he knows, and is taken over a third guess.
        asksWhichSaleem(nBest("zzz qqq", "Saleem ko 500 diye", "Salman ko 500 diye"), "Saleem ko 500 diye", given = true)
        // The full name is one man: an entry outright, as before.
        val (s, a) = nBest("Saleem Raza ko 500 diye", "Salman ko 500 diye")
        assertEquals("Saleem Raza ko 500 diye", s)
        assertEquals(listOf(1L), (a as Ask.Entry).ids)
        // A plain choice (no unsure part: which bill page) still gives way to a later guess read outright (D1, unchanged).
        val topics = listOf("intro_documents", "intro_cashbook", "screen_bills").map { Hudhud.Topic(it, it, it) }
        val plain = Hudhud.understand(listOf("Kaun sa bill baqi hai"), book, topics)
        assertTrue("$plain", plain.second is Ask.DidYouMean && (plain.second as Ask.DidYouMean).unsure == null)
        assertEquals("aaj ki bikri" to Ask.Figure(VoiceQuestion.Kind.SALES_TODAY),
            Hudhud.understand(listOf("Kaun sa bill baqi hai", "aaj ki bikri"), book, topics))
        // One guess alone: the same question as the one-sentence reader's.
        assertEquals(Hudhud.understand("Saleem ko 500 diye", book, emptyList(), null, emptyList(), null, emptyList()),
            nBest("Saleem ko 500 diye").second)
    }
}
