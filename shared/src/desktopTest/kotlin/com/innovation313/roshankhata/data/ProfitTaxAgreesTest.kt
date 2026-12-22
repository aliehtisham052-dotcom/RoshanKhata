package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Insights and the sales report give one gross profit for a customer's ticket, and the government's tax is in neither (A-01,
 * 22 Dec 2026). The expected figures are worked out by hand: goods less discount, tax out, less cost. */
class ProfitTaxAgreesTest {

    private val from = MONEY_DAY - 1_000
    private val to = MONEY_DAY + 1_000

    /** One ticket of [quantity] oil to a customer on account; [back] of it returned. The gross both pages must say. */
    private fun gross(expected: Double, quantity: Double, rate: Double, cost: Double, discount: Double = 0.0, onTop: Double? = null, inside: Double? = null, back: Double = 0.0) =
        moneyBook { dao, _ ->
            val buyer = dao.party("Kamran Test")
            val oil = dao.product("Demo Oil", cost)
            val sale = dao.postSale(
                Sale(partyId = buyer, customerName = "Kamran Test", timestamp = MONEY_DAY, subtotal = 0.0, discountAmount = discount, taxPercent = onTop, grandTotal = 0.0, paidTotal = 0.0),
                listOf(SaleItem(saleId = 0, productId = oil, itemName = "Demo Oil", quantity = quantity, unit = "bag", rate = rate, costRate = cost,
                    taxRate = inside, taxIncluded = inside?.let { true })), emptyList())
            if (back > 0.0) dao.postReturn(
                SaleReturn(saleId = sale, partyId = buyer, total = 0.0, refundMethod = SaleReturn.ACCOUNT, reason = "torn", timestamp = MONEY_DAY + 1),
                listOf(SaleReturnItem(returnId = 0, saleItemId = dao.saleItems(sale).single().id, productId = oil, itemName = "Demo Oil", quantity = back, unit = "bag", rate = rate)))
            val report = SalesReport.compute(dao, from, to)
            val insights = Profit.between(dao, from, to)
            assertEquals("the sales report", expected, report.grossProfit, 0.001)
            assertEquals("Insights", expected, insights.grossProfit, 0.001)
            assertEquals("its products add up to it", expected, insights.products.sumOf { it.profit }, 0.001)
        }

    // 1,180 with 18% inside holds 180 of tax: 1,000 - 800.
    @Test fun `tax inside the price is not profit`() = gross(200.0, 1.0, 1_180.0, 800.0, inside = 18.0)

    // 1,000 less 100, and 10% on top the customer pays (990 in all): 900 - 600.
    @Test fun `tax on top is not profit, and the discount is the shop's`() = gross(300.0, 10.0, 100.0, 60.0, discount = 100.0, onTop = 10.0)

    @Test fun `a ticket returned whole earns nothing and loses nothing`() = gross(0.0, 10.0, 100.0, 60.0, onTop = 10.0, back = 10.0)

    @Test fun `a plain ticket is as it was`() = gross(400.0, 10.0, 100.0, 60.0)
}
