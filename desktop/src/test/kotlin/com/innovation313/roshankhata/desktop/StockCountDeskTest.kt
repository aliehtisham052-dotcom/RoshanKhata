package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-085: a stock count the book would not take closed its form and said "0 saved". */
class StockCountDeskTest {

    private val count = paneSource("InventoryPane.kt").between("counting?.let { draft ->", "if (adjusting) AdjustDialog(")

    @Test
    fun `the form goes only once the count is written`() {
        assertFalse("a failure is never a count of nought", count.contains("getOrDefault(0)"))
        assertTrue(count.between(".onSuccess { n ->", ".onFailure").contains("counting = null"))
        assertTrue(count.substringAfter(".onFailure").substringBefore("\n").contains("W.save_failed_not_saved"))
    }

    @Test
    fun `it is written once and not closed while it is`() {
        assertTrue(count.indexOf("draft.saving = true") in 0 until count.indexOf("dao.recordCount("))
        assertTrue(count.contains("if (!draft.saving) counting = null"))
        assertTrue("180 shelves are asked about before Esc loses them", count.contains("draft.snapshot() != opened"))
    }

    @Test
    fun `Cancel asks too, on the computer and on the phone`() {
        assertTrue("BC-3423", count.contains("onCancel = guardedClose(close)"))
        val phone = phoneSource("ProductsActivity.kt").between("private fun countStock(", "private fun adjustStock(")
        assertTrue(phone.contains("onCancel = { leave() }") && phone.contains("leave = com.innovation313.roshankhata.ui.FormGuard.guard("))
    }

    @Test
    fun `both hosts keep the moment each shelf was counted`() {
        val phone = phoneSource("ProductsActivity.kt").between("private fun countStock(", "private fun adjustStock(")
        for (host in listOf(count, phone)) assertTrue("BC-3422", host.contains("draft.follow(dao)") && host.contains("movedThen = "))
    }

    @Test
    fun `what the stock cost is not a cashier's to see`() {
        val pane = paneSource("InventoryPane.kt")
        assertTrue(pane.contains("val seesCost = Access.can(Access.Permission.REPORTS)"))
        assertTrue(pane.contains("if (!seesCost) word(W.cost_owner_only)"))
        assertTrue(pane.contains("if (seesCost) MoneyText(r.cost?.let") && pane.contains("if (seesCost) MoneyText(r.value?.let"))
    }
}
