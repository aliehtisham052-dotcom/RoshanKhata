package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Cashbook's Today, This week, This month and All (23 Dec 2026, BC-2950): the figures and the list are the period's, on both. */
class CashPeriodTest : AnswerFigureBase() {

    private fun row(id: Long, at: Long) = CashEntry(id = id, amount = 10.0, isIncome = true, category = "Tea", timestamp = at)

    @Test
    fun theFiguresAreThePeriodsUpToNow() = blocking {
        val dao = book("cash-period")
        suspend fun put(amount: Double, income: Boolean, at: Long) = dao.insertCashEntry(CashEntry(amount = amount, isIncome = income, category = "Tea", timestamp = at))
        put(100.10, true, dayStart)                 // today's first moment
        put(20.20, false, now)                      // this very moment
        put(7.07, false, dayEnd - 1)                // later today: listed, not counted yet
        put(3_000.30, true, dayStart - 40 * day)    // in no period but the whole book
        assertEquals(100.10 to 20.20, CashTotals.soFar(dao, now, PartyWhen.TODAY))
        assertEquals(3_100.40, CashTotals.soFar(dao, now).first, 0.0001)
        for (p in listOf(PartyWhen.THIS_WEEK, PartyWhen.THIS_MONTH)) assertEquals("$p", 100.10 to 20.20, CashTotals.soFar(dao, now, p))
        assertEquals(100.10 to 20.20, CashTotals.observe(dao, period = PartyWhen.TODAY, clock = { now }).first())
        assertEquals(listOf(7.07, 20.20, 100.10), CashTotals.observePage(dao, 200, PartyWhen.TODAY, clock = { now }).first().rows.map { it.amount })
        assertEquals(4, CashTotals.observePage(dao, 200, PartyWhen.ALL, clock = { now }).first().rows.size)
    }

    @Test
    fun aPeriodIsCutFromTheNewestRowsAndSaysWhenItIsWhole() {
        val page = listOf(row(9, dayEnd), row(8, dayEnd - 1), row(7, dayStart), row(6, dayStart - 1))
        val today = CashPage.of(page, 4, PartyWhen.TODAY, now)
        assertEquals("tomorrow's row and yesterday's are left out", listOf(8L, 7L), today.rows.map { it.id })
        assertEquals("one row stands unseen over the first", 1, today.ahead)
        assertTrue("yesterday was reached", today.whole)
        assertFalse("all read rows are today's: more may follow", CashPage.of(page.dropLast(1), 3, PartyWhen.TODAY, now).whole)
        assertEquals(page, CashPage.of(page, 4, PartyWhen.ALL, now).rows)
        // The screen's window grows by the row's place among the read ones, the unseen one counted.
        assertEquals(400, ListWindow.grown(200, 200, 169 + today.ahead))
    }
}
