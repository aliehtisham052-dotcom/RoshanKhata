package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.BackupCodec
import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.data.LineDraft
import com.innovation313.roshankhata.data.ShopCountry
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.util.Locale

/** Reader R6b's findings on the Windows program's panes (24 Dec 2026), BC-3421 and BC-3426 to BC-3436. Invented names and figures. */
class DeskPanesTruthTest {
    @Test fun `one shop's cash is never in another shop's Zakat, nor one person's in another's`() {
        val a = ZakatMemory.of(901, "")
        a.stock = "2000000"
        assertSame("kept while the app is open", a, ZakatMemory.of(901, ""))
        assertEquals("the other shop", "", ZakatMemory.of(902, "").stock)
        assertEquals("another person", "", ZakatMemory.of(901, "7").stock)
        ZakatMemory.forget(901)
        assertNotSame("a restored book", a, ZakatMemory.of(901, ""))
        val s = DeskSource.of("ZakatPane.kt")
        assertTrue("no figure before the khata is read", "if (rows != null && stockBox" in s && "if (readFailed) LoadState.Failed" in s)
        assertTrue("ZakatMemory.forget(activeBusiness)" in DeskSource.of("Main.kt"))
    }

    @Test fun `no batch chosen on a corrected line takes the batch off`() {
        val was = LineDraft(itemName = "Demo Urea", quantity = 5.0, unit = "bag", rate = 100.0, productId = 3, billItemId = 41, rateEdited = true)
        fun line(batch: Long?, cleared: Boolean) = boxesLine("Demo Urea", 5.0, "bag", 100.0, true, null, batch, was, cleared)!!.billItemId
        assertEquals("not touched", 41L, line(null, false))
        assertNull("cleared by the owner", line(null, true))
        assertEquals("another one", 42L, line(42, false))
        val s = DeskSource.of("EntryEditor.kt")
        assertTrue("onClick = { batchId = null; batchCleared = true; batchMenu = false }" in s)
        assertTrue("kept through a lock", "mutableStateOf(kept?.batchCleared ?: false)" in s && "batchCleared = batchCleared" in s)
    }

    @Test fun `the stock register leaves the book only through the export's question and its row`() {
        val s = DeskSource.of("StockPane.kt")
        assertEquals(2, s.split("StatementPrint.show(").size - 1)
        assertEquals(2, s.split("exportSheet(dao, words.text(W.inspector_title))").size - 1)
        assertFalse("a made-up reason", "IllegalStateException(\"inspector\")" in s)
    }

    @Test fun `the customer's window reads the payment code again when a picture changes, and never stands on the till`() {
        val s = DeskSource.of("CounterExtras.kt")
        assertTrue("(null, paymentQr, pictures)" in s && "ProfileImages.changes" in s)
        val till = java.awt.Rectangle(0, 0, 1920, 1080); val other = java.awt.Rectangle(1920, 0, 1280, 1024)
        assertEquals(other, customerScreenAt(listOf(till, other), till))
        assertEquals("the till is on the second one", till, customerScreenAt(listOf(till, other), other))
        assertNull(customerScreenAt(listOf(till), till))
    }

    @Test fun `a supplier gone meanwhile is let go of on both forms`() {
        assertTrue("if (supplierId != null && parties.isNotEmpty() && chosen == null) { supplierId = null; problem = needSupplier }" in DeskSource.of("BillForm.kt"))
        assertTrue("suppliers.none { it.id == draft.partyId }) draft.partyId = null" in DeskSource.of("OrdersPane.kt"))
    }

    @Test fun `more than the shelf holds is asked before it goes to another shop`() {
        assertTrue(overShelf(50.0, 20.0))
        assertFalse(overShelf(20.0, 20.0) || overShelf(0.1 + 0.2, 0.3) || overShelf(5.0, null) || overShelf(null, 2.0))
        val s = DeskSource.of("InventoryPane.kt")
        assertTrue("blocks -> problem =" in s && "else -> asking = true" in s && "short.isEmpty() -> send()" in s)
        assertFalse("a shelf not read is said", "runCatching { com.innovation313.roshankhata.data.Counter.onHand" in s)
    }

    @Test fun `a rebuilt book keeps the details this computer still has`() {
        val dir = Files.createTempDirectory("rk-own").toFile()
        try {
            val s = FileShopSettings(dir.resolve("shop.properties"))
            val copy = BackupCodec.BusinessProfileData("Demo Shop", "Old Bazaar", "Demo Bank", null, "PK-OLD", null, null, null, false)
            assertSame("nothing here: the copy's", copy, BookHealth.ownFirst(s, copy))
            s.setBusinessName("Demo Shop"); s.setBankIban("PK-NEW"); s.setCountry(ShopCountry.PAKISTAN)
            val p = BookHealth.ownFirst(s, copy)
            assertEquals("PK-NEW", p.bankIban)
            assertEquals("a box empty here takes the copy's", "Old Bazaar", p.businessAddress)
            assertNull("the steps and choices are files of their own", p.habits)
        } finally { dir.deleteRecursively() }
    }

    @Test fun `a row that breaks its table's rule is no damage`() {
        assertEquals(BookHealth.Verdict.SOUND, BookHealth.verdictOf(listOf("ok")))
        assertEquals(BookHealth.Verdict.SOUND, BookHealth.verdictOf(listOf("NULL value in parties.name", "CHECK constraint failed in entries")))
        assertEquals(BookHealth.Verdict.DAMAGED, BookHealth.verdictOf(listOf("NULL value in parties.name", "row 7 missing from index i")))
        assertEquals(BookHealth.Verdict.DAMAGED, BookHealth.verdictOf(listOf("*** in database main ***")))
        assertEquals(BookHealth.Verdict.DAMAGED, BookHealth.verdictOf(emptyList()))
    }

    @Test fun `a report in Urdu fits the mail link whole characters at a time`() {
        fun escaped(s: String) = java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20").length
        val urdu = "کھاتہ نہیں کھل رہا ".repeat(60)
        val part = mailPart(urdu, 1_500)
        assertTrue(escaped(part) <= 1_500 && escaped(part) > 1_400 && urdu.startsWith(part))
        assertEquals("a b", mailPart("a b", 5))
        assertEquals("", mailPart("\uD83D\uDE00", 11))
        assertEquals("\uD83D\uDE00", mailPart("\uD83D\uDE00", 12))
    }

    @Test fun `the drawn text never cuts a character in two`() {
        assertTrue("if (rest[n - 1].isHighSurrogate()) n += if (n > 1) -1 else 1" in DeskSource.of("gfx/Graphics.kt"))
    }

    @Test fun `with no internet the version already known stands`() {
        assertEquals("1.9.0", UpdateCheck.newestKnown(null, "1.9.0"))
        assertEquals("1.9.1", UpdateCheck.newestKnown("1.9.1", "1.9.0"))
        assertNull(UpdateCheck.newestKnown(null, null))
    }

    @Test fun `an address of two lines is one line with a comma`() {
        assertEquals("Main Bazaar, Demo Nagar", RegisterPrint.identityLine(desktopWords(Locale.ENGLISH), "Main Bazaar\r\n Demo Nagar\n", null, ShopCountry.PAKISTAN))
    }

    @Test fun `a page left open past midnight turns with the day, and a list not read is not empty`() {
        for (f in listOf("RegisterPane.kt", "ReportPane.kt")) assertTrue(f, "OnNewDay { if (period != ReportWindow.CUSTOM) choose(period) }" in DeskSource.of(f))
        for (f in listOf("SalesReportPane.kt", "InsightsPane.kt")) assertTrue(f, "reload, again, day)" in DeskSource.of(f))
        assertTrue("today0, readBoth)" in DeskSource.of("FollowUpPane.kt"))
        for ((f, m) in listOf("OrdersPane.kt" to "if (ordersRead == null) LoadBox(", "RateListPane.kt" to "if (productsRead == null) LoadBox(", "SchemesPane.kt" to "schemes ?: return@LaunchedEffect", "InsightsPane.kt" to "lapsed is LoadState.Failed"))
            assertTrue("$f $m", m in DeskSource.of(f))
        assertTrue("Order refused is said", "if (!it) onTell(words.text(W.edit_refused_changed), true)" in DeskSource.of("OrdersPane.kt"))
    }
}
