package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a "good morning" is answered with (BC-2912, 23 Dec 2026): the greeting and the offer, nothing of the book. How it is read: HudhudGoodMorningTest. */
class HudhudGoodMorningCardTest : AnswerFigureBase() {

    private val morning = Hudhud.Ask.Chat(Hudhud.Talk.MORNING)

    @Test
    fun `the card greets, offers and opens nothing, and the first chip is today's account`() = runBlocking {
        val dao = book("morning")
        val card = ask(dao, morning)
        val line = card.lines.single()
        assertTrue(line, env().getString(W.hudhud_greet_morning).trimEnd('!') in line && line.endsWith(env().getString(W.hudhud_chat_morning)))
        assertTrue("it opens a screen", card.open == null && card.rows.isEmpty() && card.figure == null)
        assertEquals(Hudhud.Ask.Today, AnswerBook.next(env(), morning).first())
        assertFalse(AnswerBook.readsFigures(morning))
    }
}
