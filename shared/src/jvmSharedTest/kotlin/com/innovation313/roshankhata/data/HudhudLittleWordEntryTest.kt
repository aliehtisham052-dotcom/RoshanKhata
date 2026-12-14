package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-890 (9 Dec 2026, the independent review of f86223f): BC-883 narrowed "Kuch Bibi ka number" to Kuch Bibi, but an entry did not:
 * "Kuch Bibi ko 500 diye", "Kuch Bibi ne 500 diye" offered all three Bibis. Now an entry's people are narrowed the same way, to the one
 * whose whole name (a set-aside word in it) is said; "Bibi ko 500 diye" is still the choice (asked first, BC-930), and side and
 * amount are unchanged.
 * Invented names.
 */
class HudhudLittleWordEntryTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Darakhshan Bibi", "Kuch Bibi", "Lait Bibi", "Ali Raza", "Ali Khan").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `a whole name with a little word is that one in an entry`() {
        val gave = read("Kuch Bibi ko 500 diye") as Ask.Entry
        assertEquals(listOf(2L), gave.ids); assertEquals(500.0, gave.amount, 0.0); assertTrue(gave.isGiven)
        val got = read("Kuch Bibi ne 500 diye") as Ask.Entry
        assertEquals(listOf(2L), got.ids); assertTrue(!got.isGiven)
    }

    @Test fun `a part of a name is still the choice`() {
        // The choice is asked before anything is drafted (BC-930, the owner's decision of 12 Dec 2026; until 14 Dec this was ONE
        // entry offering every man): each option the same entry for one of them.
        val bibi = read("Bibi ko 500 diye") as Ask.DidYouMean
        assertEquals(Hudhud.Unsure.PERSON, bibi.unsure)
        assertEquals(setOf(1L, 2L, 3L), bibi.men.toSet())
        val ali = read("Ali ne 500 diye") as Ask.DidYouMean
        assertEquals(Hudhud.Unsure.PERSON, ali.unsure)
        assertEquals(setOf(4L, 5L), ali.men.toSet())
        assertTrue(ali.options.zip(ali.men).all { (o, man) -> o is Ask.Entry && o.ids == listOf(man) && !o.isGiven && o.amount == 500.0 })
    }
}
