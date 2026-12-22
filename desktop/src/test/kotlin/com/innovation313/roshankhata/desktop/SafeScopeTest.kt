package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RK-051 (22 Dec 2026): a write that failed in a page's own scope was caught by nothing and could take the window with it.
 * Every money page writes on rememberSaveScope, and no save is dropped as "nothing saved".
 */
class SafeScopeTest {

    @Test
    fun `no money page writes on a scope that catches nothing`() {
        assertEquals(emptyList<String>(), MONEY_PANES.filter { paneSource(it).contains("rememberCoroutineScope(") })
    }

    @Test
    fun `the pages that write use the save scope and the one latch`() {
        for (name in listOf("BillEdit.kt", "CashbookPane.kt", "CashEditDialog.kt", "ChequesPane.kt", "CounterSalePane.kt", "CounterSettings.kt", "InventoryPane.kt", "ProductEdit.kt", "RecordsPanes.kt", "SchemesPane.kt")) {
            val s = paneSource(name)
            assertTrue(name, s.contains("rememberSaveScope()"))
            assertTrue("$name: a second click does nothing (RK-004)", s.contains("rememberSaving()") && s.contains(".run(scope)"))
        }
        // The two shared drafts carry their own latch (RK-213), set in the click before anything is launched.
        val orders = paneSource("OrdersPane.kt")
        assertEquals(2, Regex("""draft\.saving = true""").findAll(orders).count())
        assertEquals(2, Regex("""invokeOnCompletion \{ draft\.saving = false \}""").findAll(orders).count())
    }

    @Test
    fun `a money write goes through the call that leaves its row in Who did what`() {
        val all = MONEY_PANES.joinToString("\n") { paneSource(it) }
        for (bare in listOf("dao.insertCheque(", "dao.setPlanNextDue(", "dao.softDeletePlan(", "dao.updatePlan(", "dao.insertEntryWithItems(", "dao.updateProduct("))
            assertFalse(bare, all.contains(bare))
    }
}
