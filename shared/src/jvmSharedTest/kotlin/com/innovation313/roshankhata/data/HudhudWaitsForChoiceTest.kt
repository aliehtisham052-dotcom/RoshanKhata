package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When Hudhud waits for a choice, only its answers are offered (23 Dec 2026, BC-2747). */
class HudhudWaitsForChoiceTest {

    private val one = Hudhud.Ask.Parties(listOf(1L))
    private val two = Hudhud.Ask.Parties(listOf(2L))

    @Test fun `a question back waits, whatever it was unsure of`() {
        for (u in Hudhud.Unsure.values()) assertTrue("$u", AnswerBook.waitsForChoice(Hudhud.Ask.DidYouMean(listOf(one, two), unsure = u), listOf(one, two), choice = false))
        assertTrue("rows to choose from", AnswerBook.waitsForChoice(one, emptyList(), choice = true))
        assertTrue("a name to keep", AnswerBook.waitsForChoice(null, listOf(Hudhud.Ask.CallMe("Ali", save = true)), choice = false))
    }

    @Test fun `an answer with questions after it does not wait`() {
        assertFalse(AnswerBook.waitsForChoice(one, listOf(two), choice = false))
        assertFalse("a guess answered", AnswerBook.waitsForChoice(Hudhud.Ask.DidYouMean(listOf(one, two)), listOf(two), choice = false))
        assertFalse("nothing to tap (refused to a cashier)", AnswerBook.waitsForChoice(Hudhud.Ask.DidYouMean(listOf(one, two), unsure = Hudhud.Unsure.SIDE), emptyList(), choice = false))
        assertFalse(AnswerBook.waitsForChoice(null, emptyList(), choice = false))
    }
}
