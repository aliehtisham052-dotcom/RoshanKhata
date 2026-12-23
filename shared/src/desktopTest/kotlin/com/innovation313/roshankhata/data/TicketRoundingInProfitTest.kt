package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rounding of a ticket is money he did or did not take, so it is in every profit (BC-2902, the owner, 23 Dec 2026): Insights,
 * the sales report and the day report, by one share a line ([SoldLine.rounding]). What the goods were sold at, and the tax, do not
 * move. Every figure is worked out by hand; names and sums are invented.
 */
class TicketRoundingInProfitTest {

    private val from = MONEY_DAY - 1_000
    private val to = MONEY_DAY + 1_000

    private suspend fun KhataDao.ticket(lines: List<SaleItem>, total: Double, party: Long? = null, tax: Double? = null, off: Double = 0.0): Long =
        postSale(Sale(partyId = party, customerName = party?.let { "Hina Test" }, timestamp = MONEY_DAY, subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, taxPercent = tax, discountAmount = off),
            lines, listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = total)), roundToWhole = true)
            .also { assertEquals("the ticket", total, getSale(it)!!.grandTotal, 0.0) }

    private fun line(name: String, product: Long, q: Double, rate: Double, cost: Double?) =
        SaleItem(saleId = 0, productId = product, itemName = name, quantity = q, unit = "bag", rate = rate, costRate = cost)

    private suspend fun KhataDao.back(sale: Long, quantity: Double, refund: Double, at: Long = MONEY_DAY + 1) {
        val l = saleItems(sale).first()
        postReturn(SaleReturn(saleId = sale, total = 0.0, refundMethod = PaymentMethod.CASH, refundAmount = refund, reason = "torn", timestamp = at),
            listOf(SaleReturnItem(returnId = 0, saleItemId = l.id, productId = l.productId, itemName = l.itemName, quantity = quantity, unit = "bag", rate = l.rate)))
    }

    private suspend fun KhataDao.everywhere(profit: Double, revenue: Double? = null) {
        val page = Profit.between(this, from, to); val report = SalesReport.compute(this, from, to)
        assertEquals("Insights", profit, page.grossProfit, 0.001)
        assertEquals("its products add up to it", profit, page.products.sumOf { it.profit }, 0.001)
        assertEquals("the sales report", profit, report.grossProfit, 0.001)
        assertEquals("the day report", profit, ZReport.compute(this, from, to).profit!!, 0.001)
        // The lines the report prints make the figure under them.
        assertEquals("revenue, cost, rounding and returns", profit,
            report.costKnownRevenue - report.cost + report.rounding - (report.returnedRevenue - report.returnedCost), 0.001)
        if (revenue != null) assertEquals("what the goods were sold at", revenue, report.revenue, 0.001)
    }

    @Test fun `1,003_40 taken as 1,003 earned 203, not 203_40`() = moneyBook { dao, _ ->
        dao.ticket(listOf(line("Demo Bag", dao.product("Demo Bag", 800.0), 1.0, 1_003.40, 800.0)), 1_003.0)
        dao.everywhere(203.0, revenue = 1_003.40)
        val report = SalesReport.compute(dao, from, to)
        assertEquals(-0.40, report.rounding, 0.001)
        for (rows in listOf(report.byItem, report.byDay, report.byCustomer, report.byCashier)) assertEquals("each row's profit", 203.0, rows.single().profit!!, 0.001)
    }

    @Test fun `1,003_60 taken as 1,004 earned 204`() = moneyBook { dao, _ ->
        dao.ticket(listOf(line("Demo Bag", dao.product("Demo Bag", 800.0), 1.0, 1_003.60, 800.0)), 1_004.0)
        dao.everywhere(204.0, revenue = 1_003.60)
    }

    /** 600.20 and 400.20, 100 off: 900.40, taken as 900. Costs 500 and 300: 100. The 0.40 is 0.24 and 0.16 of it. */
    @Test fun `two lines share the rounding of a cut ticket to the coin`() = moneyBook { dao, _ ->
        dao.ticket(listOf(line("Demo Bag", dao.product("Demo Bag", 500.0), 1.0, 600.20, 500.0), line("Demo Cup", dao.product("Demo Cup", 300.0), 1.0, 400.20, 300.0)), 900.0, off = 100.0)
        dao.everywhere(100.0, revenue = 900.40)
        val shares = SoldLines.spread(dao.soldLinesBetween(from, to)).map { it.rounding }
        assertEquals(listOf(-0.24, -0.16), shares)
    }

    /** 1,000 and 5% on top is 1,050; 1,003.40 and 5% is 1,053.57, taken as 1,054: 0.43 more. The tax stays 50.17. */
    @Test fun `the tax is not touched`() = moneyBook { dao, _ ->
        dao.ticket(listOf(line("Demo Bag", dao.product("Demo Bag", 800.0), 1.0, 1_003.40, 800.0)), 1_054.0, tax = 5.0)
        dao.everywhere(203.83, revenue = 1_003.40)
        assertEquals(50.17, ZReport.compute(dao, from, to).tax, 0.001)
        assertEquals(50.17, SalesReport.compute(dao, from, to).tax.single().third, 0.001)
    }

    @Test fun `all of it brought back leaves no profit and no loss, half of it leaves half`() {
        moneyBook { dao, _ ->
            val id = dao.ticket(listOf(line("Demo Bag", dao.product("Demo Bag", 800.0), 1.0, 1_003.40, 800.0)), 1_003.0)
            dao.back(id, 1.0, 1_003.0); dao.everywhere(0.0)
        }
        moneyBook { dao, _ ->
            // Two bags at 501.70: 1,003.40, taken as 1,003, cost 800. One back: 501.50 of money and 400 of cost.
            val id = dao.ticket(listOf(line("Demo Bag", dao.product("Demo Bag", 400.0), 2.0, 501.70, 400.0)), 1_003.0)
            dao.back(id, 1.0, 501.50); dao.everywhere(101.50)
            dao.back(id, 1.0, 501.50, at = MONEY_DAY + 2); dao.everywhere(0.0)
        }
    }

    /** The cup's cost is not known: its profit is not said, nor its share of the rounding (0.20 of the 0.40). */
    @Test fun `a line with no known cost keeps its share of the rounding out`() = moneyBook { dao, _ ->
        dao.ticket(listOf(line("Demo Bag", dao.product("Demo Bag", 300.0), 1.0, 500.20, 300.0), line("Demo Cup", dao.product("Demo Cup"), 1.0, 500.20, null)), 1_000.0)
        val report = SalesReport.compute(dao, from, to)
        assertEquals(200.0, report.grossProfit, 0.001)
        assertEquals(200.0, Profit.between(dao, from, to).grossProfit, 0.001)
        assertTrue(report.netOrNull == null)
    }

    @Test fun `a ticket's own profit says the same`() {
        val lines = listOf(line("Demo Bag", 1, 1.0, 1_003.40, 800.0))
        assertEquals(203.0, SaleMath.profit(lines, SaleMath.totals(lines, roundToWhole = true))!!, 0.001)
    }
}
