package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-235: this batch's pages scroll with a bar that shows it. */
class ScrollbarSourceTest {

    @Test
    fun `no bare vertical scroll is left in these files`() {
        for (f in listOf("EntryEditor.kt", "PartyForm.kt", "HomePane.kt", "KhataCustomer.kt", "AccessDialogs.kt", "TradeKit.kt")) {
            val t = DeskSource.text(f)
            assertFalse(f, t.contains(".verticalScroll("))
            assertFalse(f, Regex("\\bLazyColumn\\(").containsMatchIn(t))
            assertTrue(f, t.contains("ScrollBox(") || t.contains("ListBox("))
        }
    }
}
