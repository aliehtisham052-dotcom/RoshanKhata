package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** A customer's return repeated with the same form credits his khata once (G-19, 22 Dec 2026). */
class ReturnPostedOnceTest {

    @Test
    fun `his khata is credited once`() = moneyBook { dao, _ ->
        val buyer = dao.party("Hina Test")
        val sale = dao.postSale(Sale(partyId = buyer, customerName = "Hina Test", subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0),
            listOf(SaleItem(saleId = 0, itemName = "Demo Oil", quantity = 5.0, unit = "bag", rate = 100.0)), emptyList())
        val ret = SaleReturn(saleId = sale, partyId = buyer, total = 0.0, refundMethod = SaleReturn.ACCOUNT, reason = "torn")
        val items = listOf(SaleReturnItem(returnId = 0, saleItemId = dao.saleItems(sale).single().id, itemName = "Demo Oil", quantity = 1.0, unit = "bag", rate = 100.0))
        repeat(3) { dao.postReturn(ret, items) }
        assertEquals("500 less one bag", 400.0, dao.liveBalance(buyer), 0.0)
        assertEquals(1, dao.allReturnsForBackup().size)
    }
}
