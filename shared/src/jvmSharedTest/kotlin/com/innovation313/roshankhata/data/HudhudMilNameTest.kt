package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * BC-935 (a test gap found by the independent review of cc88bd9, 10 Dec 2026): Hudhud.safeDraft holds a giving the clause's own words
 * do not say when a form of "mil" (mil, mile, mila, mili: the money was RECEIVED) stands in the sentence — but not when that word is
 * a whole word of a customer's name. No test pinned the name exclusion, so a mutant that removed it survived the whole suite.
 *
 * The sentences below say the giving in words the clause reader does not take as one ("ka maal diya", "pay kiye", "dilwa diye"), so
 * the only thing that lets them draft for a customer called Mili is the exclusion (found by running them with and without it). Invented names and amounts.
 */
class HudhudMilNameTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private fun bookOf(vararg names: String) = names.mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, book: List<Hudhud.Name>): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private fun drafts(a: Ask): List<Triple<Double, Boolean, List<Long>>> = when (a) {
        is Ask.Entry -> if (a.priced) listOf(Triple(a.amount, a.isGiven, a.ids)) else emptyList()
        is Ask.Entries -> a.entries.map { Triple(it.amount, it.isGiven, it.ids) }
        is Ask.Guessed -> drafts(a.ask)
        else -> emptyList()
    }

    @Test fun `a customer whose own name is a form of mil is still drafted when the shop gave`() {
        val mili = bookOf("Mili", "Kamran", "Tahir")
        for (s in listOf("Mili ko 500 ka maal diya", "Mili ko 500 pay kiye", "Mili ko 500 dilwa diye")) {
            assertEquals("[$s] ${read(s, mili)}", listOf(Triple(500.0, true, listOf(1L))), drafts(read(s, mili)))
        }
    }

    @Test fun `the same sentences about a man with another name and a mil word are still held`() {
        // The control: the rule itself must stay. "mil gaye" is money that came to the shop; a giving is never drafted from it.
        val mili = bookOf("Mili", "Kamran", "Tahir")
        for (s in listOf("Kamran ke 1000 mil gaye", "Tahir ko 500 bheje, 1000 mil gaye")) {
            val d = drafts(read(s, mili))
            if (d.isNotEmpty()) assertEquals("[$s] $d", false, d.single().second)
        }
    }
}
