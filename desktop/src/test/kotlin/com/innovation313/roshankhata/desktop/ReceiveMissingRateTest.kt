package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.PurchaseOrder
import com.innovation313.roshankhata.data.PurchaseOrderItem
import com.innovation313.roshankhata.data.PurchaseOrderWithLines
import com.innovation313.roshankhata.data.ReceiveDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-209: goods arrived with no rate, or one that could not be read, were owed less than the paper bill says. */
class ReceiveMissingRateTest {

    private fun draft() = ReceiveDraft(PurchaseOrderWithLines(PurchaseOrder(partyId = 1), listOf(
        PurchaseOrderItem(orderId = 0, itemName = "Urea", quantity = 10.0, unit = "bag", rate = 5_000.0),
        PurchaseOrderItem(orderId = 0, itemName = "DAP", quantity = 5.0, unit = "bag", rate = null)
    )))

    @Test
    fun `an item with no rate is named before the bill is written`() {
        val d = draft()
        assertEquals(listOf("DAP"), d.noRate())
        assertEquals(50_000.0, d.total, 0.001)
        // The paper bill's own total covers it: nothing to ask.
        d.billTotal = "110,000"
        assertEquals(emptyList<String>(), d.noRate())
        assertEquals(110_000.0, d.total, 0.001)
    }

    @Test
    fun `a figure that cannot be read stops Save, it is not nought`() {
        val d = draft()
        assertNull(d.problem())
        d.got[1].rate = "3200x"
        assertEquals("DAP", assertNotNull(d.problem()).let { d.problem()!!.item })
    }

    @Test
    fun `the page keeps no sum of its own`() {
        val s = paneSource("OrdersPane.kt").substringAfter("private fun ReceiveDialog(")
        assertFalse(s.contains("sumOf"))
        assertTrue(s.contains("draft.problem()") && s.contains("draft.noRate()") && s.contains("W.rate_missing_ask") && s.contains("val total = draft.total"))
        assertTrue("a failure keeps the batches typed", s.contains(
            // With its own words where the supplier's account went meanwhile (BC-3429); the form stays either way.
            ".onFailure { problem = if (it is com.innovation313.roshankhata.data.EditRefused) failText(words, it) else words.text(W.save_failed_not_saved) }"))
    }
}
