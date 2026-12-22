package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Goods a customer brings back on his khata come off the sales report as they come off Insights (A-02, 22 Dec 2026).
 * 10 bags at 100 (cost 60), 2 brought back: 800 kept, 480 of cost, 320 earned. */
class KhataReturnInSalesReportTest {

    private val from = MONEY_DAY - 1_000
    private val to = MONEY_DAY + 1_000

    private fun book(check: suspend (SalesReport, Profit.ProfitReport) -> Unit, back: suspend KhataDao.(Long, Long) -> Unit) = moneyBook { dao, _ ->
        val buyer = dao.party("Hina Test")
        val bag = dao.product("Demo Bag", 60.0)
        dao.gave(buyer, 1_000.0, items = listOf(goods("Demo Bag", 10.0, 100.0, bag)))
        dao.back(buyer, bag)
        check(SalesReport.compute(dao, from, to), Profit.between(dao, from, to))
    }

    @Test
    fun `two bags back leave eight sold`() = book({ report, insights ->
        assertEquals(1_000.0, report.revenue, 0.001)
        assertEquals("said on the returns line, as a counter return is", 200.0, report.returnsTotal, 0.001)
        assertEquals("what was kept", 800.0, report.revenue - report.returnsTotal, 0.001)
        assertEquals(320.0, report.grossProfit, 0.001)
        assertEquals(800.0, insights.coveredRevenue, 0.001)
        assertEquals(320.0, insights.grossProfit, 0.001)
    }) { buyer, bag -> got(buyer, 200.0, MONEY_DAY + 1, listOf(goods("Demo Bag", 2.0, 100.0, bag))) }

    @Test
    fun `a payment of the same money takes nothing off`() = book({ report, insights ->
        assertEquals(1_000.0, report.revenue, 0.001)
        assertEquals(0.0, report.returnsTotal, 0.001)
        assertEquals(400.0, report.grossProfit, 0.001)
        assertEquals(400.0, insights.grossProfit, 0.001)
    }) { buyer, _ -> got(buyer, 200.0, MONEY_DAY + 1, method = PaymentMethod.CASH) }

    @Test
    fun `a loan that carries goods in an old row is no sale and no profit`() = book({ report, insights ->
        assertEquals(400.0, report.grossProfit, 0.001)
        assertEquals(400.0, insights.grossProfit, 0.001)
    }) { buyer, bag ->
        val loan = insertEntry(LedgerEntry(partyId = buyer, amount = 1_000.0, isGiven = true, entryNumber = "RK-000900", timestamp = MONEY_DAY, isQarzeHasna = true))
        insertEntryItems(listOf(goods("Demo Bag", 10.0, 100.0, bag).copy(entryId = loan)))
    }
}
