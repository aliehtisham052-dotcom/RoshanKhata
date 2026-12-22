package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What must be asked or said as a guess (22 Dec 2026, audit F-03, F-06, F-07, F-08, F-11; BC-1603..BC-1607): both ways said, a minus, less than a
 * coin, a "what if", a reading no word of the sentence asks for, and a thing called by a figure's own word. Invented sentences.
 */
class HudhudBoundaryAsksTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf(Hudhud.Name(1, "Kamran"), Hudhud.Name(2, "Hina"), Hudhud.Name(3, "Balance"))
    private val goods = listOf(Hudhud.Name(11, "Urea"), Hudhud.Name(12, "Profit"))
    private fun read(s: String, lang: String = "ur-PK") = Hudhud.understand(s, book, emptyList(), lang, goods, null, emptyList())

    private fun asksSide(s: String) {
        val a = read(s)
        assertTrue("[$s] $a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.SIDE)
        val both = (a as Ask.DidYouMean).options.filterIsInstance<Ask.Entry>()
        assertEquals(s, setOf(true, false), both.map { it.isGiven }.toSet())
        assertTrue(s, both.all { it.amount == 500.0 && it.ids == listOf(2L) })
    }

    @Test fun `gave or took is asked`() {
        for (s in listOf("Hina ko 500 diye ya liye", "Hina se 500 liye ya diye", "حنا کو 500 دیے یا لیے", "हिना को 500 दिए या लिए")) asksSide(s)
    }

    @Test fun `a minus is asked, a date's or a dash's line is none`() {
        for (s in listOf("Hina ko -500 diye", "Hina ko minus 500 diye")) asksSide(s)
        val plain = read("Hina ko 500 diye")
        assertEquals(500.0, (plain as Ask.Entry).amount, 0.0)
        assertTrue(plain.isGiven)
        assertTrue(read("Hina - 500 diye").let { it is Ask.Entry || it is Ask.DidYouMean || it is Ask.Parties })
    }

    @Test fun `less than a coin drafts nothing`() {
        val a = read("Hina ko 0.001 diye")
        assertFalse("$a", a is Ask.Entry)
    }

    @Test fun `a what-if about a man is his balance today, said as a guess`() {
        for (s in listOf("agar Hina ko 500 dun to us ka balance kitna hoga", "if I give Hina 500 what will her balance be")) {
            val a = read(s)
            assertTrue("[$s] $a", a !is Ask.Parties)
        }
        assertEquals(Ask.Parties(listOf(2L)), read("Hina ka balance kitna hai"))
    }

    @Test fun `a thing called by a figure's word is found by its own fact`() {
        val rate = read("Profit ka rate")
        assertTrue("$rate", rate is Ask.Goods && rate.ids == listOf(12L))
        assertEquals(listOf(3L), HudhudDialogue.peopleOf(read("Balance ka balance")))
        // The shop's own question keeps its meaning.
        assertTrue(read("profit kitna hai") is Ask.Figure)
        assertEquals(Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.TODAY), read("aaj ka profit"))
    }

    /** F-11's rest (BC-2453): a whole name of two words said alone is him or it, though one of its words is a figure's; a name made of a question is the question. */
    @Test fun `a whole name said alone is the one it names, whatever its words mean apart`() {
        val people = listOf(Hudhud.Name(1, "Kamran"), Hudhud.Name(2, "Udhaar Wala"), Hudhud.Name(3, "Cash Traders"), Hudhud.Name(4, "Aaj Ki Sale"),
            Hudhud.Name(5, "اُدھار والا"), Hudhud.Name(6, "उधार वाला"))
        val things = listOf(Hudhud.Name(11, "Profit Plus"), Hudhud.Name(12, "Urea"))
        fun said(s: String, before: Ask? = null) = Hudhud.understand(s, people, emptyList(), "ur-PK", things, before, emptyList())
        val total = Ask.Figure(VoiceQuestion.Kind.TO_GET)
        for (before in listOf(null, total)) {
            assertEquals(listOf(2L), HudhudDialogue.peopleOf(said("Udhaar Wala", before)))
            assertEquals(listOf(2L), HudhudDialogue.peopleOf(said("udhaar wala", before)))
            assertEquals(listOf(3L), HudhudDialogue.peopleOf(said("Cash Traders", before)))
            assertTrue(HudhudDialogue.peopleOf(said("اُدھار والا", before)).orEmpty().contains(5L))
            assertTrue(HudhudDialogue.peopleOf(said("उधार वाला", before)).orEmpty().contains(6L))
            val plus = said("Profit Plus", before)
            assertTrue("$plus", plus is Ask.Goods && plus.ids == listOf(11L))
        }
        // The question its words make, and a longer sentence, keep their own meaning.
        val plain = Hudhud.understand("aaj ki sale", listOf(Hudhud.Name(1, "Kamran")), emptyList(), "ur-PK", things, null, emptyList())
        assertEquals(plain, said("aaj ki sale"))
        assertEquals(total, said("total udhaar kitna hai"))
        assertTrue(said("profit kitna hai") is Ask.Figure)
    }

    /** F-06's rest (BC-2454): the rules found a page, the sense half sure of a list of the book: shown, and said to be a guess. One word of the book's own is none. */
    @Test fun `a page turned into a figure by a half sure sense is a stated guess`() {
        fun paged(s: String) = Hudhud.understand(s, book, HudhudRealPages.forApp("ur-Latn"), "ur-Latn", goods, null, emptyList())
        val a = paged("logon se paise nikalwane hain")
        assertTrue("$a", a is Ask.Guessed && a.ask == Ask.Figure(VoiceQuestion.Kind.NOT_PAID))
        assertEquals(Ask.Drawer, paged("cash"))
        assertEquals(Ask.Status(Hudhud.StatusOf.PLANS), paged("qisten"))
    }
}
