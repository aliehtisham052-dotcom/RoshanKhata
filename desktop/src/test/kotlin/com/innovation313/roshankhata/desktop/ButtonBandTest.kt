package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sums behind what grows with the text on the computer (22 Dec 2026, D01, D09): no button is ever left without room. */
class ButtonBandTest {

    @Test
    fun `buttons that fit stay on one line, else they go on to the next in their order`() {
        assertEquals(listOf(0..2), BandMath.lines(listOf(100, 100, 100), 8, 316))
        assertEquals(listOf(0..1, 2..2), BandMath.lines(listOf(100, 100, 100), 8, 315))
        assertEquals(listOf(0..0, 1..1, 2..2), BandMath.lines(listOf(300, 300, 300), 8, 320))
        assertEquals("one wider than the room still has its line", listOf(0..0, 1..1), BandMath.lines(listOf(400, 50), 8, 320))
        assertEquals(emptyList<IntRange>(), BandMath.lines(emptyList(), 8, 320))
    }

    @Test
    fun `at the normal size a title is shortened as before, with large text it has its own line sooner`() {
        assertEquals("one long word asks for no more than its share", 76, BandMath.startNeeds(300, 900, 512, large = false))
        assertEquals("a short one asks for itself", 40, BandMath.startNeeds(40, 40, 512, large = false))
        assertEquals(179, BandMath.startNeeds(300, 900, 512, large = true))
    }

    @Test
    fun `the rail is what it was up to Large, and never takes the page's room`() {
        for (scale in listOf(0.9f, 1f, 1.15f)) assertEquals(212, railWidth(212, scale, 1093))
        assertEquals(240, railWidth(212, 1.3f, 1093))
        assertEquals("24% of the laptop's window", 262, railWidth(212, 2f, 1093))
        assertEquals("a small window keeps the rail it had", 212, railWidth(212, 2f, 720))
    }

    /** BC-2582: a name with a figure and buttons beside it, and a row of buttons in a card. */
    @Test
    fun `no list row or card pushes its last button out`() {
        val records = paneSource("RecordsPanes.kt")
        for (row in listOf("p.barcode?.let", "BillState(b, onBill[b.id], today)", "FluentButton(word(W.expiry_write_off), {"))
            assertTrue(row, records.substringBefore(row).takeLast(2_600).contains("ButtonBand("))
        val counter = paneSource("CounterSalePane.kt")
        for (rows in listOf("private fun SaleRows(", "private fun RecentReturns(")) assertTrue(rows, counter.substringAfter(rows).take(1_400).contains("ButtonBand("))
        assertTrue(paneSource("DuplicatesPane.kt").contains("ButtonBand(Modifier.fillMaxWidth().padding(vertical = 4.dp), gap = 10.dp"))
        for ((page, first) in listOf(
            "DailyCopies.kt" to "FillButton(chooseTitle", "BackupLock.kt" to "FluentButton(word(if (st is", "ChequesPane.kt" to "FluentPill(word(W.cheque_pending)",
            "InventoryPane.kt" to "FluentPill(word(W.filter_type_all)", "LiveDesk.kt" to "FluentButton(word(W.live_give_allow)",
            "CounterSalePane.kt" to "FluentButton(word(W.pos_pay_full_cash)", "RecordsPanes.kt" to "if (path != null) FluentButton("
        )) assertTrue("$page: $first", paneSource(page).substringBefore(first).takeLast(60).contains("WrapRow"))
    }

    /** BC-2583: a money figure steps down, a label or a button that is still cut says so. */
    @Test
    fun `what does not fit ends in a sign`() {
        val kit = paneSource("Fluent.kt")
        val bare = kit.lines().filter { "maxLines = 1" in it && "overflow" !in it && "Text(" in it && "KeyCap" !in it && "softWrap = false" !in it && "sumLine" !in it }
        assertEquals(emptyList<String>(), bare)
        assertTrue(kit.substringAfter("fun FluentButton(").substringBefore("fun IconAction(").contains("softWrap = false, overflow = TextOverflow.Ellipsis"))
        val stock = paneSource("InventoryPane.kt")
        assertTrue(stock.contains("MoneyText(r.cost?.let") && stock.contains("MoneyText(r.value?.let"))
        assertTrue(paneSource("CounterSalePane.kt").contains("MoneyText(total, c.ink, sizes = remember(total) { totalSizes(total) }"))
    }

    /** BC-2587: Documents' "+ Add" was cut on the laptop at the normal text size, en and ur; every page's at 200%. */
    @Test
    fun `the page's own buttons in the header never scroll out of it`() {
        val shell = paneSource("Shell.kt")
        assertFalse(shell.substringAfter("fun AppHeader(").substringBefore("DropdownMenu(").contains(".horizontalScroll("))
        val band = shell.substringAfter("internal fun HeadBand(").substringBefore("\n}\n")
        assertTrue(band.contains("val beside = wide <= actionsMax.roundToPx()") && band.contains("BandMath.lines("))
        assertTrue(shell.contains("fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }\n            } }"))
    }

    @Test
    fun `no foot or bar of buttons is a plain Row again, and words' heights may grow`() {
        assertTrue(paneSource("Fluent.kt").substringAfter("fun DialogFrame(").contains("start = footerStart) {"))
        assertTrue(paneSource("PdfPreview.kt").contains("ButtonBand("))
        assertTrue(paneSource("EntryEditor.kt").contains("ButtonBand("))
        assertFalse(paneSource("Panes.kt").contains(".height(36.dp)"))
        assertFalse(paneSource("Panes.kt").contains("modifier = Modifier.height(32.dp)"))
    }
}
