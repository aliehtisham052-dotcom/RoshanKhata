package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The cards of the second round of 24 Dec 2026 (BC-3734, BC-3737) on a book of its own: the days asked, and the rate of the sale told. Invented data. */
class AnswerDaysToldTest : AnswerFigureBase() {
    private fun text(c: AnswerCard) = (listOfNotNull(c.label, c.figure) + c.lines + c.rows.map { "${it.name} ${it.figure} ${it.sub}" }).joinToString(" | ")

    @Test fun `his entries are counted over the days asked`() = runBlocking {
        val dao = book("count")
        val him = dao.insertParty(party("Karamat Ali"))
        entry(dao, him, 900.0, true, monthEdge(-1) + day)
        entry(dao, him, 400.0, false, monthEdge(-1) + 2 * day)
        repeat(3) { entry(dao, him, 100.0 + it, true, now - (it + 1) * hour) }
        assertEquals(2.0, num(ask(dao, Hudhud.Ask.Person(listOf(him), Hudhud.Facet.ENTRIES, VoiceQuestion.Window.LAST_MONTH)).figure), 0.0)
        assertEquals(3.0, num(ask(dao, Hudhud.Ask.Person(listOf(him), Hudhud.Facet.ENTRIES, VoiceQuestion.Window.TODAY)).figure), 0.0)
        assertEquals(5.0, num(ask(dao, Hudhud.Ask.Person(listOf(him), Hudhud.Facet.ENTRIES)).figure), 0.0)
    }

    @Test fun `the rate is the one of the sale told`() = runBlocking {
        val dao = book("rate")
        val him = dao.insertParty(party("Karamat Ali"))
        val urea = dao.insertProduct(product("Urea", "bag"))
        entry(dao, him, 4100.0, true, monthEdge(-1) + day, listOf(line(urea, "Urea", 1.0, "bag", 4100.0)))
        entry(dao, him, 4700.0, true, now - hour, listOf(line(urea, "Urea", 1.0, "bag", 4700.0)))
        val then = text(ask(dao, Hudhud.Ask.Took(listOf(him), listOf(urea), VoiceQuestion.Window.LAST_MONTH)))
        assertTrue(then, "4,100" in then && "4,700" !in then)
        val last = text(ask(dao, Hudhud.Ask.Took(listOf(him), listOf(urea), null)))
        assertTrue(last, "4,700" in last)
    }

    @Test fun `money in leaves goods brought back out, read once for the days`() = runBlocking {
        val dao = book("in")
        val him = dao.insertParty(party("Karamat Ali"))
        val urea = dao.insertProduct(product("Urea", "bag"))
        entry(dao, him, 5000.0, false, now - 2 * hour)
        entry(dao, him, 1200.0, false, now - hour, listOf(line(urea, "Urea", 1.0, "bag", 1200.0)))
        val card = ask(dao, Hudhud.Ask.Collected(VoiceQuestion.Window.TODAY))
        assertEquals(text(card), 5000.0, num(card.figure), 0.0)
        assertEquals(text(card), 5000.0, lineNum(card, 0), 0.0)
        assertEquals(1, dao.gotEntriesWithGoodsBetween(dayStart, dayEnd).size)
    }

    @Test fun `a ranking of the whole book has no day of 1970`() = runBlocking {
        val dao = book("rank")
        val him = dao.insertParty(party("Karamat Ali"))
        entry(dao, him, 5000.0, true, now - hour)
        val card = ask(dao, Hudhud.Ask.Rank(VoiceQuestion.Rank(VoiceQuestion.RankBy.BIGGEST_BUYER, false, VoiceQuestion.Window.ALL_TIME)))
        assertFalse(text(card), "1970" in text(card))
    }
}
