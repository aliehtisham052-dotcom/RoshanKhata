package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Test

/** RK-051: the pages that write the book use [rememberSaveScope], never a plain rememberCoroutineScope, whose failed write reaches the window. */
class PaneScopeRuleTest {

    @Test
    fun `no page that writes keeps a plain scope`() {
        val writers = listOf("Main.kt", "CashbookPane.kt", "ChequesPane.kt", "RecordsPanes.kt", "OrdersPane.kt", "StaffPane.kt", "BillEdit.kt", "ProductEdit.kt", "CounterSettings.kt", "EntryReceipt.kt")
        assertEquals(emptyList<String>(), writers.filter { Regex("rememberCoroutineScope\\(\\)").containsMatchIn(DeskSource.of(it)) })
    }
}
