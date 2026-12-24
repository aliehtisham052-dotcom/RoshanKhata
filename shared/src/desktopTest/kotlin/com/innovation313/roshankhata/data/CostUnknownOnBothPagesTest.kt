package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** BC-3056 on a real book: Insights and the sales report say the net together or not at all, an amount with no goods included; and a voided return is in no figure (BC-3070). */
class CostUnknownOnBothPagesTest {
    private val from = MONEY_DAY - 1_000
    private val to = MONEY_DAY + 1_000

    @Test fun `a sale with no goods hides the net on both pages`() = moneyBook { dao, _ ->
        val him = dao.party("Demo Buyer")
        dao.gave(him, 1_000.0, items = listOf(goods("Demo Bag", 1.0, 1_000.0, dao.product("Demo Bag", 800.0))))
        assertEquals(200.0, Profit.between(dao, from, to).netOrNull!!, 0.001)
        assertEquals(200.0, SalesReport.compute(dao, from, to).netOrNull!!, 0.001)
        dao.gave(him, 5_000.0)
        val page = Profit.between(dao, from, to); val report = SalesReport.compute(dao, from, to)
        assertEquals("one rule", report.costComplete, page.costComplete)
        assertEquals(report.netOrNull, page.netOrNull)
    }

    @Test fun `a voided return is not among the returns`() = moneyBook { dao, _ ->
        val sale = dao.postSale(Sale(timestamp = MONEY_DAY, subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0),
            listOf(SaleItem(saleId = 0, itemName = "Demo Bag", quantity = 1.0, unit = "bag", rate = 1_500.0, costRate = 1_000.0)),
            listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = 1_500.0)))
        val line = dao.saleItems(sale).single()
        val back = dao.postReturn(SaleReturn(saleId = sale, total = 0.0, refundMethod = PaymentMethod.CASH, refundAmount = 1_500.0, reason = "torn", timestamp = MONEY_DAY + 1),
            listOf(SaleReturnItem(returnId = 0, saleItemId = line.id, itemName = line.itemName, quantity = 1.0, unit = "bag", rate = line.rate)))
        assertEquals(1_500.0, SalesReport.compute(dao, from, to).returnsTotal, 0.0)
        assertEquals(0.0, ZReport.compute(dao, from, to).profit!!, 0.001)
        dao.voidReturn(back, "typed wrong")
        assertEquals(0.0, SalesReport.compute(dao, from, to).returnsTotal, 0.0)
        assertEquals(500.0, ZReport.compute(dao, from, to).profit!!, 0.001)
    }
}
