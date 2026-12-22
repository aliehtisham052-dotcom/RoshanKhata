package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RK-258: six controls on an order's row left the supplier's name no room on a laptop. Two stay, the rest are behind the
 * more button; the widths themselves are ScreenProofTest's pictures to show.
 */
class OrdersRowFitTest {

    private val actions = paneSource("OrdersPane.kt").between("private fun OrderActions(", "private fun OrderDialog(")

    @Test
    fun `the row holds one worded button, one picture and the menu`() {
        val row = actions.substringAfter("Row(horizontalArrangement")
        assertEquals(1, Regex("""FluentButton\(""").findAll(row).count())
        assertEquals(1, Regex("""IconAction\(""").findAll(row).count())
        val menu = row.substringAfter("MoreMenu(")
        for (w in listOf("W.po_mark_sent", "W.pdf_preview", "W.edit", "W.po_close")) assertTrue(w, menu.contains(w))
    }

    @Test
    fun `closing an order is asked first, and copied is said only when it was (RK-216, RK-239)`() {
        assertTrue(actions.contains("W.order_close_ask"))
        assertTrue(actions.indexOf("OrderStatus.CLOSED") in actions.indexOf("onConfirm = {")..actions.indexOf("onDismiss"))
        assertTrue(actions.contains("if (copied) W.po_copied_no_number else W.copy_failed_clip"))
        assertFalse(actions.contains("systemClipboard"))
    }

    @Test
    fun `the products' search keeps its room`() {
        val head = paneSource("RecordsPanes.kt").between("FluentField(query, { query = it }, Modifier.weight(1f), placeholder = word(W.tile_products)", "SaidLine(")
        assertEquals("Add alone stands beside it", 1, Regex("""FluentButton\(""").findAll(head).count())
    }
}
