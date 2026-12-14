package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-930 (14 Dec 2026, the owner's decision of 12 Dec 2026): two customers share a first name ("Saleem Raza", "Saleem Butt") and the
 * sentence says only the first name ("Saleem ko 500 diye"). Until now ONE entry was drafted offering both men; now NOTHING is drafted
 * until he chooses: the reading is a question of which man ([Hudhud.Unsure.PERSON]), each option the same entry for one man, and the
 * tap drafts it for that man only. The class, broad-spectrum: given and got, English word orders, goods with no price, two entries in
 * one sentence (the same word twice is one choice), Urdu and Hindi script; the Khata microphone keeps the amount for after the tap of
 * its own picker and never when it chose a man itself. Controls: the full name, a lone name, two full names said apart, and no side
 * said (the side is still asked first). Invented names only.
 */
class HudhudSameFirstNameEntryTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val roman = listOf("Saleem Raza", "Saleem Butt", "Nadeem Akhtar", "Rafiq Ghani").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val urdu = listOf("سلیم رضا", "سلیم بٹ", "رفیق غنی").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val hindi = listOf("सलीम रज़ा", "सलीम बट", "रफ़ीक़ ग़नी").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, book: List<Hudhud.Name> = roman, lang: String? = null): Ask =
        Hudhud.understand(s, book, emptyList(), lang, emptyList(), null, emptyList())

    /** [a] asks which of the two Saleems, each option one man's entry of [amount] on [given]; nothing is drafted. */
    private fun asksWhichSaleem(s: String, a: Ask, amount: Double, given: Boolean) {
        assertTrue("[$s] $a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.PERSON)
        a as Ask.DidYouMean
        assertEquals("[$s] both men offered", setOf(1L, 2L), a.men.toSet())
        assertEquals("[$s] one option per man", a.men.size, a.options.size)
        for ((man, option) in a.men.zip(a.options)) {
            val e = option as Ask.Entry
            assertEquals("[$s] the option is that man's alone", listOf(man), e.ids)
            assertEquals("[$s]", amount, e.amount, 0.0)
            assertEquals("[$s]", given, e.isGiven)
        }
    }

    @Test fun `a first name two men share asks which man and drafts nothing`() {
        for (s in listOf("Saleem ko 500 diye", "Gave Saleem 500", "Paid Saleem 500")) asksWhichSaleem(s, read(s), 500.0, given = true)
        for (s in listOf("Saleem ne 500 diye", "Saleem paid 500", "Saleem se 500 liye")) asksWhichSaleem(s, read(s), 500.0, given = false)
    }

    @Test fun `in Urdu and Hindi letters too`() {
        asksWhichSaleem("ur", read("سلیم کو 500 دیے", urdu, "ur"), 500.0, given = true)
        asksWhichSaleem("hi", read("सलीम को 500 दिए", hindi, "hi"), 500.0, given = true)
        // Controls: the full name is one man.
        assertEquals(listOf(1L), (read("سلیم رضا کو 500 دیے", urdu, "ur") as Ask.Entry).ids)
        assertEquals(listOf(1L), (read("सलीम रज़ा को 500 दिए", hindi, "hi") as Ask.Entry).ids)
    }

    @Test fun `goods with no price ask which man as well`() {
        val a = read("Saleem ko 2 bori urea di")
        assertTrue("$a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.PERSON)
        for (o in (a as Ask.DidYouMean).options) {
            val e = o as Ask.Entry
            assertEquals(1, e.ids.size); assertEquals(0.0, e.amount, 0.0); assertTrue(e.goods != null)
        }
    }

    @Test fun `two entries in one sentence ask which man of the shared name, and the same word twice once`() {
        val a = read("Saleem ko 500 diye aur Nadeem se 300 liye")
        assertTrue("$a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.PERSON)
        a as Ask.DidYouMean
        assertEquals(setOf(1L, 2L), a.men.toSet())
        for ((man, option) in a.men.zip(a.options)) {
            assertEquals(listOf(listOf(man), listOf(3L)), (option as Ask.Entries).entries.map { it.ids })
        }
        // "Saleem" said twice is one choice that answers both entries, never a second question of the same men.
        val twice = read("Saleem ko 500 diye aur Saleem se 300 liye") as Ask.DidYouMean
        for ((man, option) in twice.men.zip(twice.options)) {
            assertEquals(listOf(listOf(man), listOf(man)), (option as Ask.Entries).entries.map { it.ids })
        }
    }

    @Test fun `controls - one man named surely drafts as before`() {
        assertEquals(listOf(1L), (read("Saleem Raza ko 500 diye") as Ask.Entry).ids)
        assertEquals(listOf(2L), (read("Saleem Butt ne 500 diye") as Ask.Entry).ids)
        assertEquals(listOf(3L), (read("Nadeem ko 500 diye") as Ask.Entry).ids)
        val two = read("Saleem Raza ko 300 diye aur Saleem Butt se 200 liye") as Ask.Entries
        assertEquals(listOf(listOf(1L), listOf(2L)), two.entries.map { it.ids })
    }

    @Test fun `control - no side said is still asked the side first, the man after the tap`() {
        val a = read("Saleem 500")
        assertTrue("$a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.SIDE)
        assertTrue((a as Ask.DidYouMean).options.all { it is Ask.Entry && it.ids.toSet() == setOf(1L, 2L) })
        // The chip's entry, asked again, is the man's question ([AnswerBook.entry] asks it on the card by the same rule).
        val chip = a.options.first() as Ask.Entry
        assertEquals(Hudhud.Unsure.PERSON, (Hudhud.personFirst(chip) as Ask.DidYouMean).unsure)
    }

    @Test fun `the Khata microphone fills nothing on a man it guessed, and keeps the amount for its picker`() {
        // Its picker (no man chosen) is the question: the amount and side wait for the tap.
        assertEquals(KhataMicDraft.Draft(500.0, true, agreed = true), KhataMicDraft.agreed("Saleem ko 500 diye", roman, 500.0, true, null, null))
        // A man it chose itself where Hudhud asks which: the safe default, nothing filled.
        assertEquals(KhataMicDraft.Draft(null, null, agreed = false), KhataMicDraft.agreed("Saleem ko 500 diye", roman, 500.0, true, 1L, null))
        // Another amount than Hudhud's: nothing filled.
        assertEquals(KhataMicDraft.Draft(null, null, agreed = false), KhataMicDraft.agreed("Saleem ko 500 diye", roman, 700.0, true, null, null))
        // Control: the full name and the man the screen chose agree.
        assertEquals(KhataMicDraft.Draft(500.0, true, agreed = true), KhataMicDraft.agreed("Saleem Raza ko 500 diye", roman, 500.0, true, 1L, null))
    }

    @Test fun `the question is asked, never taken - certainty and its meaning`() {
        val a = read("Saleem ko 500 diye")
        val v = HudhudCertainty.of("Saleem ko 500 diye", a, roman)
        assertEquals(HudhudCertainty.Level.ASKED, v[HudhudCertainty.Part.PERSON])
        assertEquals(HudhudCertainty.Level.ASKED, v[HudhudCertainty.Part.MEANING])
        assertEquals(HudhudCertainty.Level.SURE, v[HudhudCertainty.Part.AMOUNT])
        // The meaning is decided (an entry given), only the man is asked.
        assertEquals("entry_gave", Hudhud.labelOf(a))
        assertEquals("Unsure:PERSON", HudhudShown.of(a))
    }
}
