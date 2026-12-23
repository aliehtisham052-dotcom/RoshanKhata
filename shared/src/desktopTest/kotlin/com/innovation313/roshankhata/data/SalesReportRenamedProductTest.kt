package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** The sales report's items keep one product one row after a rename, as the best sellers do (BC-2500, 23 Dec 2026). */
class SalesReportRenamedProductTest {

    private val from = MONEY_DAY - 1_000
    private val to = MONEY_DAY + 1_000

    private suspend fun ticket(dao: KhataDao, product: Long, name: String, quantity: Double, unit: String = "bag") = dao.postSale(
        Sale(timestamp = MONEY_DAY, subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0),
        listOf(SaleItem(saleId = 0, productId = product, itemName = name, quantity = quantity, unit = unit, rate = 100.0, costRate = 60.0)),
        listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = quantity * 100.0))
    )

    @Test
    fun `renamed between two sales, at the counter and on the khata`() = moneyBook { dao, _ ->
        val buyer = dao.party("Kamran Test")
        val oil = dao.product("Demo Oil", 60.0)
        ticket(dao, oil, "Demo Oil", 1.0)
        dao.gave(buyer, 200.0, items = listOf(goods("Demo Oil", 2.0, 100.0, oil)))
        dao.productById(oil)!!.let { dao.editProduct(it, it.copy(name = "Demo Oil 1L")) }
        ticket(dao, oil, "Demo Oil 1L", 4.0)
        dao.gave(buyer, 800.0, items = listOf(goods("Demo Oil 1L", 8.0, 100.0, oil), goods("demo tea", 1.0, null)))
        val report = SalesReport.compute(dao, from, to)
        val row = report.byItem.single { it.key.startsWith("Demo Oil") }
        assertEquals("Demo Oil 1L", row.key)
        assertEquals(15.0, row.quantity, 0.0)
        assertEquals(1_500.0, row.revenue, 0.0)
        assertEquals(600.0, row.profit!!, 0.0)
        assertEquals("the count the best sellers give", 15.0, dao.topProductsBetween(from, to, 5).single { it.name == row.key }.qty, 0.0)
        assertEquals("the ticket keeps the name it was sold under", "Demo Oil", dao.saleItems(1L).single().itemName)
    }

    @Test
    fun `goods of no product are one item whatever the letters, and units stay apart`() = moneyBook { dao, _ ->
        val buyer = dao.party("Kamran Test")
        dao.gave(buyer, 30.0, items = listOf(goods("demo tea", 1.0, 10.0), goods("Demo Tea ", 2.0, 10.0)))
        assertEquals(listOf("demo tea" to 3.0), SalesReport.compute(dao, from, to).byItem.map { it.key to it.quantity })
        dao.gave(buyer, 500.0, items = listOf(goods("DEMO TEA", 1.0, 500.0, unit = "carton")))
        assertEquals("each unit its own row", listOf(1.0, 3.0), SalesReport.compute(dao, from, to).byItem.map { it.quantity }.sorted())
    }
}
