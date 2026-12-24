package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-2983 (23 Dec 2026): a phone number asked with nobody named lists the customers' names to choose from, never their numbers. Invented data. */
class HudhudNoNumbersListedTest : AnswerFigureBase() {
    @Test
    fun `nobody named, no number told`() = runBlocking {
        val dao = book("numbers")
        dao.insertParty(party("Karamat Ali", "0300 1234567")); val one = dao.insertParty(party("Bahar Khan", "0300 7654321"))
        fun said(c: AnswerCard) = (listOfNotNull(c.label, c.figure) + c.lines + c.rows.map { "${it.name} ${it.figure} ${it.sub}" }).joinToString(" ")
        for (heard in listOf(null, "Zorawar")) {
            val card = ask(dao, Hudhud.Ask.NeedName(Hudhud.Facet.PHONE, heard))
            assertTrue("$card", "Karamat Ali" in said(card) && "Bahar Khan" in said(card))
            assertFalse(said(card), "0300" in said(card))
        }
        // Named, his own number is told as before.
        assertTrue("0300 7654321" in said(ask(dao, Hudhud.Ask.Person(listOf(one), Hudhud.Facet.PHONE))))
    }

    /** BC-2982: two ways of two sums, and each chip says the sum it opens. */
    @Test
    fun `each chip of a part paid says its own sum`() = runBlocking {
        val dao = book("rest"); val him = dao.insertParty(party("Karamat Ali"))
        val got = Hudhud.Ask.Entry(5000.0, false, listOf(him), listOf("karamat")); val rest = got.copy(amount = 4000.0, isGiven = true)
        val card = ask(dao, Hudhud.Ask.DidYouMean(listOf(got, rest), Hudhud.Unsure.SIDE))
        assertTrue("${card.optionLabels}", "5,000" in card.optionLabels.getValue(got) && "4,000" in card.optionLabels.getValue(rest))
        val same = ask(dao, Hudhud.Ask.DidYouMean(listOf(got, got.copy(isGiven = true)), Hudhud.Unsure.SIDE))
        assertFalse("${same.optionLabels}", same.optionLabels.values.any { "5,000" in it })
    }
}
