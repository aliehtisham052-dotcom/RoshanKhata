package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The cards told right (24 Dec 2026, BC-3544, BC-3547, BC-3548): money is no goods, a rate has its unit, a day to come has its date. Invented data. */
class AnswerToldRightTest : AnswerFigureBase() {
    private fun text(c: AnswerCard) = (listOfNotNull(c.label, c.figure) + c.lines + c.rows.map { "${it.name} ${it.figure} ${it.sub}" }).joinToString(" | ")

    @Test fun `goods brought back are no payment`() = runBlocking {
        val dao = book("back")
        val him = dao.insertParty(party("Karamat Ali"))
        val urea = dao.insertProduct(product("Urea", "bag"))
        entry(dao, him, 9000.0, true, now - 5 * day)
        entry(dao, him, 5000.0, false, now - 2 * hour)
        entry(dao, him, 1200.0, false, now - hour, listOf(line(urea, "Urea", 1.0, "bag", 1200.0)))
        assertEquals(5000.0, num(ask(dao, Hudhud.Ask.Person(listOf(him), Hudhud.Facet.LAST_PAYMENT)).figure), 0.0)
        val paid = ask(dao, Hudhud.Ask.Moved(listOf(him), VoiceQuestion.Window.TODAY, got = true))
        assertEquals(text(paid), 5000.0, num(paid.figure), 0.0)
    }

    @Test fun `a supplier paid from his khata went out`() = runBlocking {
        val dao = book("out")
        val him = dao.insertParty(party("Omega Traders", customer = false))
        entry(dao, him, 50_000.0, true, now - hour)
        val card = ask(dao, Hudhud.Ask.Activity(VoiceQuestion.Window.TODAY))
        assertTrue(text(card), "50,000" in text(card))
    }

    @Test fun `a day to come and a day of another year have their date`() {
        val words = env().words
        val soon = WhenWords.dayWord(now + 30 * day, now, words)
        assertTrue(soon, soon.any { it.isDigit() })
        val old = WhenWords.dayWord(now - 800 * day, now, words)
        assertTrue(old, Regex("\\d{4}").containsMatchIn(old))
        assertFalse(WhenWords.dayWord(now - 3 * day, now, words).any { it.isDigit() })
    }

    @Test fun `a secret is hidden only where it stands whole`() {
        val said = AnswerBook.speechOf(env(), false, null, "Batch", null, false, listOf("120 bags of batch 12"), emptyList(), listOf("12"), false)
        assertTrue("$said", "120 bags" in said!!.text)
        assertFalse("$said", said.text.trim().endsWith(" 12"))
    }

    @Test fun `a month still running is said to be running`() = runBlocking {
        val dao = book("run")
        walkIn(dao, now - hour, listOf(soldLine(null, "Tea", 1.0, "cup", 100.0)), 100.0)
        val card = ask(dao, Hudhud.Ask.Compare(Hudhud.Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.THIS_MONTH), Hudhud.Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.LAST_MONTH)))
        assertTrue(text(card), card.lines.size >= 4)
    }
}
