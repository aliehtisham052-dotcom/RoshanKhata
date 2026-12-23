package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-249: Esc during a transfer left the goods in both shops. The undo itself is the shared code's (StockTransfer). */
class StockTransferCancelTest {

    private val dialog = paneSource("InventoryPane.kt").substringAfter("private fun TransferDialog(")

    @Test
    fun `the two books are written on a scope no close can cancel`() {
        val at = dialog.indexOf("AppScope.async(Dispatchers.IO)")
        assertTrue(at > 0 && at < dialog.indexOf("StockTransfer.send("))
    }

    @Test
    fun `a transfer is marked before the books are written, and settled at the start`() {
        val mark = dialog.indexOf("businesses.transferMarks.during(")
        assertTrue(mark > 0 && mark < dialog.indexOf("StockTransfer.send("))
        assertTrue("one moment, one number", dialog.contains("StockTransfer.number(now)") && dialog.contains("now = now, allowedBy = allowedBy"))
        assertTrue(paneSource("Main.kt").contains("businesses.settleTransfers(activeBusiness, dao)"))
    }

    @Test
    fun `no way out while it writes`() {
        assertTrue(dialog.contains("val close = { if (!busy) onClose() }"))
        assertTrue(dialog.contains("AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close)"))
        assertTrue(dialog.contains("CancelButton(close, kind = ButtonKind.STANDARD, enabled = !busy)"))
        assertFalse("the old close, live while it wrote", dialog.contains("onCloseRequest = onClose"))
    }
}
