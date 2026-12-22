package com.innovation313.roshankhata.desktop

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-259: "nothing here" is said of a list that was read, never while it is read or when it could not be. */
class LoadStateTest {

    @Test
    fun `a read that throws is Failed, an empty one is Ready`() = runBlocking {
        assertEquals(LoadState.Failed, loadOrFail<List<String>>("test") { throw IllegalStateException("locked") })
        assertEquals(LoadState.Ready(emptyList<String>()), loadOrFail("test") { emptyList<String>() })
    }

    @Test
    fun `each page named has the three states`() {
        for (name in listOf("InventoryPane.kt", "BillEdit.kt", "StockPane.kt", "RecordsPanes.kt", "CashFlowPane.kt", "SeasonsPane.kt", "SchemesPane.kt", "CounterSalePane.kt", "CounterSettings.kt", "CashbookPane.kt")) {
            val s = paneSource(name)
            assertTrue(name, s.contains("loadOrFail(") && s.contains("LoadBox(") || name == "CounterSalePane.kt" && s.contains("W.try_again"))
        }
        assertFalse("a failed trace is no answer to an inspector", paneSource("BillEdit.kt").contains("dao.findByBatch(q) }.getOrDefault(emptyList())"))
        assertTrue(paneSource("InventoryPane.kt").contains("W.stock_nothing_low"))
    }
}
