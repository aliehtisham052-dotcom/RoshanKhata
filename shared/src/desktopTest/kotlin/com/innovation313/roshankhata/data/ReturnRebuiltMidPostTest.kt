package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** A phone turned while a return posts brings the form back; the second tap is the same return (D-03, 22 Dec 2026). 5 sold at
 * 1,000, 2 returned: 2,000 refunded once, 3 left. */
class ReturnRebuiltMidPostTest {

    @Test
    fun `the same form twice is one return, a new form is a new one`() = moneyBook { dao, _ ->
        val oil = dao.product("Demo Oil", 600.0)
        val sale = dao.postSale(Sale(subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0),
            listOf(SaleItem(saleId = 0, productId = oil, itemName = "Demo Oil", quantity = 5.0, unit = "bag", rate = 1_000.0)),
            listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = 5_000.0)))
        val line = dao.saleItems(sale).single()
        fun form(q: Double) = SaleReturn(saleId = sale, total = 0.0, refundMethod = PaymentMethod.CASH, refundAmount = q * 1_000.0, reason = "torn") to
            listOf(SaleReturnItem(returnId = 0, saleItemId = line.id, productId = oil, itemName = "Demo Oil", quantity = q, unit = "bag", rate = 1_000.0))
        suspend fun back() = dao.returnedOfSale(sale).sumOf { it.qty }
        suspend fun refunded() = dao.allCashForBackup().filter { !it.isIncome }.sumOf { it.amount }

        val (ret, items) = form(2.0)
        val first = dao.postReturn(ret, items)
        assertEquals(first, dao.postReturn(ret, items))
        assertEquals(listOf(2.0, 2_000.0), listOf(back(), refunded()))
        assertEquals("one row in Who did what", 1, dao.auditInOrder().count { it.action == AuditAction.RETURN_POSTED })

        val (more, one) = form(1.0)
        assertNotEquals(first, dao.postReturn(more, one))
        assertEquals(listOf(3.0, 3_000.0), listOf(back(), refunded()))
    }
}
