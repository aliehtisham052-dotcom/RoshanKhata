package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-2200, the pages' half: each of the writes the owner decided on stands behind a PIN and is the one that leaves a row. */
class OwnerDecidedGatesDeskTest {

    @Test
    fun `no page calls the write that leaves no name`() {
        val bare = Regex("""dao\.(dropHeldSale|assignInternalBarcodes|saveOrder|setOrderStatus|setInvoiceTemplate|setSchemeClaim)\(""")
        val found = MONEY_PANES.flatMap { f -> bare.findAll(paneSource(f)).map { f + ": " + it.value } }
        assertEquals(emptyList<String>(), found)
    }

    @Test
    fun `each asks first and hands on who allowed it`() {
        val counter = paneSource("CounterSalePane.kt").between("dropping?.let { h ->", "returning?.let")
        assertTrue(counter.indexOf("Permission.VOID") in 0 until counter.indexOf("dao.dropHeldSaleAudited(h.id, by)"))
        val records = paneSource("RecordsPanes.kt")
        for (w in listOf("dao.assignInternalBarcodesAudited(missing.map { it.id }, by)", "dao.setInvoiceTemplateAudited(saved.id, t, by)")) {
            val before = records.substringBefore(w, "")
            assertTrue(w, before.isNotEmpty() && before.takeLast(400).contains("Gates.needBy("))
        }
        val orders = paneSource("OrdersPane.kt")
        assertEquals("sending, marking sent, closing", 3, Regex("""gated \{ by ->""").findAll(orders).count())
        assertTrue(orders.contains("dao.saveOrderAudited(order, draft.toItems(), by)"))
        assertTrue(paneSource("SchemesPane.kt").contains("claimBy = by"))
    }

    @Test
    fun `one PIN for giving the codes and printing them`() {
        val s = paneSource("RecordsPanes.kt").between("assignCodes?.let", "onDismiss = { assignCodes = null }")
        assertTrue(s.contains("showLabels(") && !s.contains("printLabels("))
    }
}
