package com.innovation313.roshankhata.screens

import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.data.Sale
import com.innovation313.roshankhata.data.SaleItem
import com.innovation313.roshankhata.data.SaleReturn
import com.innovation313.roshankhata.data.SaleWithLines
import com.innovation313.roshankhata.data.Stock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-209 and RK-046: a count or a return's quantity that cannot be read is named; a kept return keeps how it is paid and who it is. */
class CountUnreadableTest {
    private fun stock(id: Long, name: String, onHand: Double?) =
        Stock.ProductStock(id, name, onHand ?: 0.0, 0.0, 0.0, "bag", "bag", mixedUnits = onHand == null)

    private fun sale(party: Long?) = SaleWithLines(
        Sale(id = 3, partyId = party, subtotal = 5000.0, grandTotal = 5000.0, paidTotal = 5000.0),
        listOf(SaleItem(id = 21, saleId = 3, itemName = "Urea", quantity = 5.0, rate = 1000.0)), emptyList()
    )

    @Test
    fun aCountThatCannotBeReadIsNamedAndABlankOneIsNot() {
        val d = CountDraft(listOf(stock(1, "Urea", 10.0), stock(2, "DAP", 4.0), stock(3, "Potash", null)))
        d.lines.first { it.stock.name == "Urea" }.counted = "1o"
        d.lines.first { it.stock.name == "DAP" }.counted = "0"
        assertEquals(listOf("Urea"), d.unread())
        assertEquals(mapOf(2L to 0.0), d.counts())
    }

    @Test
    fun aReturnedQuantityThatCannotBeReadIsNamed() {
        val d = ReturnDraft(sale(null), emptyMap())
        d.lines[0].qty = "2x"
        assertEquals(listOf("Urea"), d.unread())
        d.lines[0].qty = "2"
        assertTrue(d.unread().isEmpty())
    }

    @Test
    fun aKeptReturnKeepsItsRefundAndItsIdentity() {
        val a = ReturnDraft(sale(8), emptyMap())
        a.lines[0].qty = "2"; a.reason = "torn"; a.refundMethod = PaymentMethod.CASH
        val b = ReturnDraft(sale(8), emptyMap())
        assertNotEquals(a.uid, b.uid)
        b.restore(a.snapshot())
        assertEquals(PaymentMethod.CASH, b.refundMethod)
        assertEquals("2", b.lines[0].qty)
        assertEquals(a.toReturn(null).uid, b.toReturn(null).uid)
        assertEquals(a.uid, a.toReturn(null).uid)
    }

    @Test
    fun aFormKeptBeforeTheTagsStillReadsAndAWalkInHasNoAccount() {
        val walkIn = ReturnDraft(sale(null), emptyMap())
        walkIn.restore(listOf("torn", "", "method=" + SaleReturn.ACCOUNT, "21=3"))
        assertEquals(PaymentMethod.CASH, walkIn.refundMethod)
        assertEquals("3", walkIn.lines[0].qty)
        val old = ReturnDraft(sale(8), emptyMap())
        old.restore(listOf("torn", "500", "21=3"))
        assertEquals("torn", old.reason)
        assertEquals("500", old.refundText)
        assertEquals("3", old.lines[0].qty)
    }
}
