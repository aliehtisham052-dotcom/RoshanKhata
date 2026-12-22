package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Test

/** Two bills dated back to one day carry one moment (A-06, H6-02, 22 Dec 2026). The khata's list puts them by when they were
 * written, so the balance beside each and the opening, which is taken from the list's LAST row, are the true ones. */
class StatementTiesTest {

    /** [bills] stamped the same midnight, 500 paid the next day: the opening before them and the running balance. */
    private fun statement(bills: List<Double>, balances: List<Double>) = moneyBook { dao, _ ->
        val p = dao.party("Dilawar Store", customer = false)
        for (b in bills) dao.got(p, b, MONEY_DAY)
        dao.gave(p, 500.0, MONEY_DAY + DayMath.DAY)
        for (list in listOf(dao.observeEntriesWithItems(p).first(), dao.latestEntriesWithItems(p, 60))) {
            var running = 0.0
            assertEquals(balances, list.reversed().map { (e, _) -> running += if (e.isGiven) e.amount else -e.amount; running })
            val oldest = list.last().entry
            val opening = dao.balanceThrough(p, oldest.timestamp, oldest.id) - (if (oldest.isGiven) oldest.amount else -oldest.amount)
            assertEquals("nothing before the first bill", 0.0, opening, 0.0)
        }
        assertEquals("a statement from the payment's day opens on both bills", -3_000.0, dao.balanceThrough(p, MONEY_DAY + DayMath.DAY - 1, Long.MAX_VALUE), 0.0)
    }

    @Test fun `the larger bill first`() = statement(listOf(2_000.0, 1_000.0), listOf(-2_000.0, -3_000.0, -2_500.0))
    @Test fun `the smaller bill first`() = statement(listOf(1_000.0, 2_000.0), listOf(-1_000.0, -3_000.0, -2_500.0))
}
