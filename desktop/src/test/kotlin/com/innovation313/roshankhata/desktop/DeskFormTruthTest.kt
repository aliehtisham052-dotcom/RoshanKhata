package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.Invoice
import com.innovation313.roshankhata.data.InvoiceItem
import com.innovation313.roshankhata.words.desktopWords
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.nio.file.Files
import java.util.Locale

/** Reader R6a's findings on the Windows program's largest files (23 Dec 2026), BC-3305 to BC-3320; read from the source where Compose draws. */
class DeskFormTruthTest {
    private val main = DeskSource.of("Main.kt")

    @Test fun `the entry form asks as this party, never as the one open before`() {
        assertTrue("if (way != null && forParty != null && formReady) {" in main)
        assertTrue("isCustomer = forParty.isCustomer," in main)
        assertFalse("partyRow?.isCustomer ?: true, dao" in main)
        assertTrue("rowRead?.takeIf { it.first == forParty?.id }?.second" in main)
    }

    @Test fun `a form is not closed while it is written, and an account that went is said`() {
        assertTrue("val closeNew = { if (!savingEntry.busy) entryWay = null }" in main)
        assertFalse("onCloseRequest = { entryWay = null }" in main || "onCloseRequest = { editing = null }" in main)
        assertTrue("formFor = null; entryWay = null; editing = null" in main)
    }

    @Test fun `a statement asks the reports' right and is written down, from all three doors`() {
        assertEquals("only the gate opens it", 1, Regex("statementFor = (p|party|it)\\b").findAll(main).count())
        assertEquals(4, main.split("askStatement(").size - 1)
        val shown = main.substringAfter("StatementRangeDialog(party.name").substringBefore("StatementPrint.show(")
        assertTrue("AuditAction.EXPORT" in shown && "party.id" in shown)
    }

    @Test fun `the window says it while a shop is being left`() {
        assertTrue("if (switchingTo != null) AppDialog({}" in main && "closable = false" in main)
        assertTrue("{ if (switchingTo == null) leaveAsked { closing = true } }" in main)
    }

    @Test fun `half a change to a pair is said`() {
        assertTrue("if (!changed) told = words.text(W.edit_pair_title)" in main)
    }

    @Test fun `the balances and the drawer are read again when they move`() {
        assertTrue("ExpiryPane(dao) { reload++ }" in main)
        val cash = DeskSource.of("CashbookPane.kt")
        assertTrue("LaunchedEffect(income, expense, last, lineCount, drawerTick)" in cash && "observeBellSources().collectLatest" in cash)
        assertTrue("if (opening.isNotBlank() && Calc.figure(opening) == null) { problem = badOpening" in cash)
    }

    @Test fun `not read is never told as empty`() {
        for ((file, mark) in listOf("Main.kt" to "partiesRead !is LoadState.Ready", "Main.kt" to "alertsUnread = true", "RecordsPanes.kt" to "state = readOnce(billsRead)",
            "RecordsPanes.kt" to "state = readOnce(productsRead)", "RecordsPanes.kt" to "state = readOnce(plansRead)", "RecordsPanes.kt" to "if (!docsRead) LoadBox(",
            "RecordsPanes.kt" to "else if (sheetsFailed)", "ChequesPane.kt" to "if (chequesRead == null) LoadBox(", "CashbookPane.kt" to "if (!pageRead) LoadBox(",
            "BillEdit.kt" to "read !is LoadState.Ready -> LoadBox(read", "BillEdit.kt" to "if (unread && bill == null)", "InvoiceForm.kt" to "pic == null && pictureFailed"))
            assertTrue("$file: $mark", mark in DeskSource.of(file))
        assertTrue(readOnce(null) is LoadState.Reading)
        assertTrue(readOnce(emptyList<Int>()) is LoadState.Ready)
    }

    @Test fun `a picture whose row was not written does not stay`() = runBlocking {
        val f = Files.createTempFile("rk-pic", ".jpg").toFile()
        assertEquals(3, withPicture(f.path) { 3 })
        assertTrue(f.isFile)
        try { withPicture<Unit>(f.path) { error("disk full") }; fail() } catch (e: IllegalStateException) { assertEquals("disk full", e.message) }
        assertFalse(f.exists())
        withPicture(null) { }
        assertEquals(2, main.split("withPicture(photo.takeIf { it != d.entry.billPhotoPath })").size - 1)
    }

    @Test fun `a long note goes on to another sheet and loses no row`() {
        fun paper(lines: Int, note: String) = InvoicePrint(desktopWords(Locale.ENGLISH), false, "Demo Traders", null,
            Invoice(invoiceNumber = "INV-9", customerName = "Demo Gahak", note = note, discountAmount = 10.0, taxPercent = 1.0, additionalChargeAmount = 5.0, receivedAmount = 50.0),
            List(lines) { InvoiceItem(invoiceId = 0, itemName = "Demo $it", quantity = 1.0, rate = 100.0) })
        val rows = (1..70).joinToString("\n") { "row $it" }
        for (n in listOf(1, 20, 27, 28, 29)) {
            val p = paper(n, rows)
            assertEquals("$n lines", (1..70).map { "row $it" }, p.notePages().flatten())
            assertEquals("$n lines", (if (n > 28) 2 else 1) + p.notePages().size - 1, p.pageCount)
        }
        assertEquals("28 lines and every sum leave no room: the note has its own sheet", listOf(0, 1), paper(28, "shukriya").notePages().map { it.size })
        assertEquals("an ordinary one is one sheet", 1, paper(3, "shukriya").pageCount)
        assertTrue("PaperScale.apply(g, format)" in DeskSource.function("InvoiceForm.kt", "class InvoicePrint("))
    }

    @Test fun `small words and guards`() {
        assertTrue("Calc.evalAmount(qty) == null -> W.quantity_hint" in DeskSource.of("EntryEditor.kt"))
        assertTrue("startsWith(\"rk-backup-\")" in main && "writeWhole(file) { java.nio.file.Files.copy(local" in main)
        assertTrue("fun bookIsNew() { shop = shopName(); selected = null; pickedFor = null" in main)
        assertTrue("if (r.purge()) null else words.text(W.bin_purge_gone)" in DeskSource.of("BinKinds.kt"))
        assertTrue("AlertsList(bookAlerts, extraAlerts, late, hidden = totalsHidden," in main)
        assertTrue("UnitWords.canonical(packUnit)" in DeskSource.of("ProductEdit.kt") && "dao.addProduct(updated, allowedBy)" in DeskSource.of("ProductEdit.kt"))
        assertTrue("CounterJournal.of(home, id).forgetAsides()" in DeskSource.of("Businesses.kt"))
        val records = DeskSource.of("RecordsPanes.kt")
        assertTrue("Permission.SETTINGS) { settingFields = true }" in records && "remember(rememberToday())" in records && "noBrowser = runCatching" in records)
    }

    @Test fun `a deleted shop's set-aside bills go, its neighbour's stay`() {
        val home = Files.createTempDirectory("rk-aside").toFile()
        try {
            for (id in listOf(1L, 10L)) CounterJournal.of(home, id).let { it.write(listOf("x")); assertTrue(it.setAside()) }
            CounterJournal.of(home, 1).forgetAsides()
            assertEquals(1, home.listFiles()!!.count { ".found-" in it.name })
            assertEquals(1, CounterJournal.of(home, 10).found().size)
        } finally { home.deleteRecursively() }
    }
}
