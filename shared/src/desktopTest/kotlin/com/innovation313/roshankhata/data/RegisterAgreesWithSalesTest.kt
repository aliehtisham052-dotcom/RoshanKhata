package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** The signed sales register holds sales only (H5-02, 22 Dec 2026): goods sent back to a supplier were printed as a sale. */
class RegisterAgreesWithSalesTest {

    @Test
    fun `its total is the sales total`() = moneyBook { dao, _ ->
        val c = dao.party("Kamran Test"); val s = dao.party("Nayab Seeds", customer = false)
        dao.gave(c, 950.0, items = listOf(goods("Demo Bag", 5.0, 100.0), goods("Demo Oil", 1.0, 500.0)))
        dao.gave(s, 700.0, items = listOf(goods("Demo Bag", 4.0, 100.0), goods("Demo Oil", 1.0, 400.0)))
        val rows = dao.registerSales(MONEY_DAY - 1, MONEY_DAY + 1, "Discount", "Walk-in")
        assertEquals(listOf("Kamran Test"), rows.map { it.partyName }.distinct())
        assertEquals(950.0, rows.sumOf { it.amount }, 0.001)
        assertEquals(dao.salesTotalBetween(MONEY_DAY - 1, MONEY_DAY + 1), rows.sumOf { it.amount }, 0.001)
    }
}
