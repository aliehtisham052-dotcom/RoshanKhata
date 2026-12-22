package com.innovation313.roshankhata.screens

import com.innovation313.roshankhata.data.OrderDraft
import com.innovation313.roshankhata.data.PurchaseOrder
import com.innovation313.roshankhata.data.PurchaseOrderItem
import com.innovation313.roshankhata.data.PurchaseOrderWithLines
import com.innovation313.roshankhata.data.ReceiveDraft
import com.innovation313.roshankhata.data.ReceiveMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-209: goods that arrived with a box that cannot be read are refused by name, never counted as nothing. */
class ReceiveOrderUnreadableTest {
    private fun line(name: String, qty: String, rate: String) = ReceiveMath.Line(name, qty, rate)
    private fun goods() = ReceiveDraft(
        PurchaseOrderWithLines(
            PurchaseOrder(id = 4, orderNumber = "PO-000004", partyId = 9),
            listOf(
                PurchaseOrderItem(id = 11, orderId = 4, itemName = "Urea", quantity = 10.0, unit = "bag", rate = 4500.0),
                PurchaseOrderItem(id = 12, orderId = 4, itemName = "DAP", quantity = 5.0, unit = "bag", rate = 3200.0)
            )
        )
    )

    @Test
    fun aRateThatCannotBeReadNamesItsItem() {
        assertEquals("DAP", ReceiveMath.problem(listOf(line("Urea", "10", "4500"), line("DAP", "5", "3200+")))?.item)
        assertEquals("DAP", ReceiveMath.problem(listOf(line("Urea", "10", "4500"), line("DAP", "4o0", "3200")))?.item)
    }

    @Test
    fun aFigureBelowNoughtIsRefused() {
        assertEquals("Urea", ReceiveMath.problem(listOf(line("Urea", "-2", "4500")))?.item)
        assertEquals("Urea", ReceiveMath.problem(listOf(line("Urea", "2", "-4500")))?.item)
    }

    @Test
    fun whatDidNotArriveIsNoProblem() {
        assertNull(ReceiveMath.problem(listOf(line("Urea", "", "4500"), line("DAP", "0", "3200"), line("Potash", "2+3", "100"))))
    }

    @Test
    fun aMissingRateIsNamedAndAFreeItemIsNot() {
        assertEquals(listOf("DAP"), ReceiveMath.noRate(listOf(line("Urea", "10", "5000"), line("DAP", "5", ""), line("Gift", "1", "0"), line("Potash", "", ""))))
        assertEquals(50000.0, ReceiveMath.total(listOf(line("Urea", "10", "5000"), line("DAP", "5", ""))), 0.001)
    }

    @Test
    fun theBillTotalFollowsTheLinesUntilTyped() {
        val g = goods()
        assertEquals(61000.0, g.total, 0.001)
        g.got[1].rate = ""
        assertEquals(45000.0, g.total, 0.001)
        assertEquals(listOf("DAP"), g.noRate())
        g.billTotal = "61,000"
        assertEquals(61000.0, g.total, 0.001)
        assertTrue("the bill's own total covers the item with no rate", g.noRate().isEmpty())
        g.billTotal = "61o00"
        assertTrue(g.totalUnreadable)
    }

    @Test
    fun receivedGoodsComeBackAsTyped() {
        val a = goods()
        a.billNumber = "77"; a.billTotal = "60000"
        a.got[0].batch = "B-1"; a.got[0].expiry = 1_800_000_000_000L; a.got[1].qty = "4"
        val kept = a.snapshot()
        assertEquals(4L, ReceiveDraft.orderIdOf(kept))
        val b = goods()
        assertTrue(b.restore(kept))
        assertEquals(kept, b.snapshot())
        // An order being written is never taken for received goods.
        assertNull(ReceiveDraft.orderIdOf(OrderDraft(null, emptyList()).snapshot()))
        assertFalse(b.restore(listOf("receive1", "5", "", "")))
    }

    @Test
    fun anOrderLineIsNotDroppedUnseen() {
        val d = OrderDraft(null, emptyList())
        d.partyId = 9L
        d.lines += OrderDraft.Line(null, "Urea", "10", null, "4500")
        d.lines += OrderDraft.Line(null, "", "1", null, "")
        assertNull("a line added and left alone", d.problem())
        d.lines += OrderDraft.Line(null, "DAP", "4o0", null, "")
        assertEquals("DAP", d.problem()?.item)
        d.lines.removeAt(2)
        d.lines += OrderDraft.Line(null, "", "6", null, "300")
        assertEquals(ReceiveMath.Why.NO_NAME, d.problem()?.why)
        assertNotNull(d.problem())
    }
}
