package com.innovation313.roshankhata.data

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.StringWriter
import java.nio.file.Files

/** Schema 47 (24 Dec 2026): the batch number on an invoice's line, and nothing else moved. Made-up names and figures. */
class Schema47Test {

    private fun dir(body: suspend (File) -> Unit) {
        val d = Files.createTempDirectory("rk-schema47").toFile()
        try { runBlocking { body(d) } } finally { d.deleteRecursively() }
    }

    private suspend fun <R> book(f: File, body: suspend (KhataDatabase) -> R): R {
        val db = DesktopDatabase.open(f)
        try { return body(db) } finally { db.close() }
    }

    private fun <R> raw(f: File, body: (SQLiteConnection) -> R): R { val c = BundledSQLiteDriver().open(f.absolutePath); try { return body(c) } finally { c.close() } }
    private fun SQLiteConnection.texts(sql: String): List<String> { val st = prepare(sql); try { return buildList { while (st.step()) add(st.getText(0)) } } finally { st.close() } }
    private fun SQLiteConnection.columns(table: String) = texts("SELECT name FROM pragma_table_info('$table')")

    /** The book as version 46 left it, live sync's triggers too: they name each column that travels. */
    private fun back(f: File) = raw(f) { c ->
        for ((t, cols) in Schema47.newColumns) {
            fun said(col: String) = " OR OLD.`$col` IS NOT NEW.`$col`"
            val trig = c.texts("SELECT sql FROM sqlite_master WHERE type = 'trigger' AND tbl_name = '$t'")
            for (n in c.texts("SELECT name FROM sqlite_master WHERE type = 'trigger' AND tbl_name = '$t'")) c.execSQL("DROP TRIGGER $n")
            for (col in cols) assertTrue("$t.$col is told to the other device", trig.isEmpty() || trig.any { said(col) in it })
            for (col in cols) c.execSQL("ALTER TABLE $t DROP COLUMN $col")
            for (sql in trig) c.execSQL(cols.fold(sql) { q, col -> q.replace(said(col), "") })
        }
        c.execSQL("PRAGMA user_version = 46")
        for ((t, cols) in Schema47.newColumns) assertTrue(t, cols.none { it in c.columns(t) })
    }

    private suspend fun fill(d: KhataDao): Long {
        val him = d.insertParty(Party(name = "Waqas")); val maker = d.insertParty(Party(name = "Beta Supplies", isCustomer = false))
        d.insertEntryNumbered(LedgerEntry(partyId = him, amount = 4_500.0, isGiven = true, entryNumber = ""))
        d.insertEntryNumbered(LedgerEntry(partyId = him, amount = 1_250.5, isGiven = false, entryNumber = ""))
        d.insertCheque(Cheque(partyId = him, amount = 900.0, isReceived = true, dueDate = 1_798_138_800_000L))
        d.insertPlan(PaymentPlan(partyId = him, totalAmount = 2_000.0, nextDueDate = 1_798_138_800_000L))
        d.insertSupplierBill(null, SupplierBill(partyId = maker, totalAmount = 700.0, dueDate = 1_798_138_800_000L),
            listOf(BillItem(billId = 0, productName = "Soap", batchNumber = "S-1", quantity = 7.0, rate = 100.0)))
        d.insertCashEntryAudited(CashEntry(amount = 350.0, isIncome = true, category = "Rent"))
        return d.saveInvoiceWithItems(
            Invoice(invoiceNumber = "INV-1", customerName = "Waqas", discountAmount = 10.0),
            listOf(InvoiceItem(invoiceId = 0, itemName = "Soap", quantity = 3.0, rate = 33.33), InvoiceItem(invoiceId = 0, itemName = "Oil", quantity = 1.5, unit = "kg", rate = 412.0))
        )
    }

    /** Everything of the book that is a figure or a day, as one text. */
    private suspend fun figures(d: KhataDao): String = listOf(
        d.observePartiesWithBalance().first().map { it.name to it.balance }, d.allEntriesForBackup(), d.allChequesForBackup(), d.allPlansForBackup(),
        d.allBillsForBackup(), d.allBillItemsForBackup(), d.allCashForBackup(), d.allProductsForBackup(), d.allInvoicesForBackup(), d.allInvoiceItemsForBackup(),
        d.allInvoicesForBackup().map { it.totals(d.invoiceItems(it.id)) }
    ).joinToString("\n")

    @Test
    fun `a filled version 46 book opens at 47 with every row and figure as it was`() = dir { d ->
        val f = File(d, "khata.db")
        val was = book(f) { fill(it.khataDao()); figures(it.khataDao()) }
        back(f)
        // Opened as the app opens it: Room runs 46 -> 47 and refuses a result that differs from the entities.
        book(f) {
            assertEquals(was, figures(it.khataDao()))
            assertTrue(it.khataDao().allInvoiceItemsForBackup().let { l -> l.size == 2 && l.all { i -> i.batchNumber == null } })
        }
        raw(f) { c ->
            assertEquals(listOf(KHATA_DB_VERSION.toString()), c.texts("SELECT user_version FROM pragma_user_version"))
            assertEquals(listOf("ok"), c.texts("PRAGMA integrity_check"))
        }
    }

    /** app/schemas/47.json is what a phone at 47 is compared with: it must be the schema Room itself built. */
    @Test
    fun `the schema file checked in is this version's own`() = dir { d ->
        val f = File(d, "khata.db"); book(f) { it.khataDao().insertParty(Party(name = "Amin")) }
        val made = raw(f) { it.texts("SELECT identity_hash FROM room_master_table") }.single()
        val file = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "app/schemas/com.innovation313.roshankhata.data.KhataDatabase/$KHATA_DB_VERSION.json") }.first { it.isFile }
        val db = JSONObject(file.readText()).getJSONObject("database")
        assertEquals(made, db.getString("identityHash"))
        assertTrue(made in db.getJSONArray("setupQueries").toString())
    }

    @Test
    fun `written, edited and copied to the next document, the batch stays with its line`() = dir { d ->
        book(File(d, "a.db")) { db ->
            val k = db.khataDao()
            val quote = k.saveInvoiceWithItems(
                Invoice(invoiceNumber = "Q-1", customerName = "Waqas", kind = DocKind.QUOTATION),
                listOf(InvoiceItem(invoiceId = 0, itemName = "Soap", quantity = 2.0, rate = 50.0, batchNumber = "S-1"), InvoiceItem(invoiceId = 0, itemName = "Oil", quantity = 1.0, rate = 80.0))
            )
            assertEquals(listOf("S-1", null), k.invoiceItems(quote).map { it.batchNumber })
            k.updateInvoiceWithItems(k.getInvoice(quote)!!, k.invoiceItems(quote).map { if (it.itemName == "Oil") it.copy(batchNumber = "O-9") else it })
            assertEquals(listOf("S-1", "O-9"), k.invoiceItems(quote).map { it.batchNumber })
            val made = k.convertDocument(quote, DocKind.INVOICE)
            val next = k.allInvoicesForBackup().single { it.id != quote }
            assertTrue("$made", next.kind == DocKind.INVOICE)
            assertEquals(listOf("S-1", "O-9"), k.invoiceItems(next.id).map { it.batchNumber })
            // Words on paper: no figure and no stock hangs on them.
            assertEquals(180.0, next.totals(k.invoiceItems(next.id)).grandTotal, 0.001)
            assertTrue(k.allBillItemsForBackup().isEmpty() && k.allProductsForBackup().isEmpty())
        }
    }

    @Test
    fun `an invoice made from a sale names the batch the sale was tagged to`() = dir { d ->
        book(File(d, "a.db")) { db ->
            val k = db.khataDao(); fill(k)
            val him = k.allPartiesForBackup().first { it.isCustomer }; val lot = k.allBillItemsForBackup().single()
            val sale = LedgerEntry(partyId = him.id, amount = 100.0, isGiven = true, entryNumber = "")
            val lines = listOf(EntryItem(entryId = 0, itemName = "Soap", quantity = 1.0, rate = 60.0, billItemId = lot.id), EntryItem(entryId = 0, lineNo = 1, itemName = "Rope", quantity = 1.0, rate = 40.0))
            assertEquals(listOf("S-1", null), EntryInvoice.rows(sale, lines, EntryInvoice.batches(k, sale, lines)).map { it.batchNumber })
            assertEquals("not asked, not written", listOf(null, null), EntryInvoice.rows(sale, lines).map { it.batchNumber })
        }
    }

    @Test
    fun `backups go both ways - an old file has none, and an older version still takes a new file`() = dir { d ->
        val text = book(File(d, "a.db")) { db ->
            val k = db.khataDao(); val id = fill(k)
            k.updateInvoiceWithItems(k.getInvoice(id)!!, k.invoiceItems(id).map { it.copy(batchNumber = if (it.itemName == "Soap") "S-1" else null) })
            StringWriter().also { BackupCodec.exportTo(k, "Shop", JSONObject(), it) }.toString()
        }
        // An older version refuses a format above its own: this one stays at the format version 46 wrote.
        assertEquals(21, JSONObject(text).getInt("version"))
        suspend fun into(name: String, file: String) = book(File(d, name)) { db ->
            val (r, data) = BackupCodec.parseText(file)
            assertTrue("$r", r is BackupCodec.ImportResult.Ok)
            BackupCodec.restoreLedger(db.khataDao(), data!!)
            db.khataDao().allInvoiceItemsForBackup().filter { !it.isDeleted }.associate { it.itemName to it.batchNumber } to
                db.khataDao().allInvoicesForBackup().single().let { it.totals(db.khataDao().invoiceItems(it.id)).grandTotal }
        }
        val now = into("b.db", text)
        assertEquals(mapOf("Soap" to "S-1", "Oil" to null), now.first)
        val old = JSONObject(text).apply {
            getJSONArray("invoiceItems").let { a -> for (i in 0 until a.length()) a.getJSONObject(i).remove("batchNumber") }
            remove(BackupSum.FLAG); remove(BackupSum.KEY)
        }.toString()
        assertTrue("batchNumber\":\"S-1" in text.replace(" ", ""))
        val then = into("c.db", old)
        assertEquals(mapOf<String, String?>("Soap" to null, "Oil" to null), then.first)
        assertEquals(now.second, then.second, 0.0)
        // A word this version does not know is passed over, as an older one passes over the batch.
        val later = JSONObject(text).apply {
            getJSONArray("invoiceItems").let { a -> for (i in 0 until a.length()) a.getJSONObject(i).put("tomorrowsWord", "x") }
            remove(BackupSum.FLAG); remove(BackupSum.KEY)
        }.toString()
        assertEquals(now, into("d.db", later))
    }

    @Test
    fun `a device still at 46 and one at 47 refuse each other with nothing lost, and meet once both are updated`() = dir { d ->
        val pf = File(d, "phone.db"); val cf = File(d, "pc.db")
        lateinit var me: LiveSync.Identity; lateinit var pcId: LiveSync.Identity
        book(pf) { phone -> book(cf) { pc ->
            me = LiveSync.enable(phone.syncSql(), install = "i1", name = "Phone")
            pcId = LiveSync.enable(pc.syncSql(), install = "i2", name = "PC", adopt = me.book to me.key)
            LiveSync.putPeer(pc.syncSql(), me.device, name = "Phone", sent = 0, recv = 0); LiveSync.putPeer(phone.syncSql(), pcId.device, name = "PC", sent = 0, recv = 0)
            fill(phone.khataDao())
            assertTrue(LiveSync.applyFrom(pc.syncSql(), LiveSync.export(phone.syncSql(), 0), theirAck = 0) is LiveSync.Applied.Done)
        } }
        // The computer is still the older book; what it wrote since waits in it.
        back(cf)
        raw(cf) { it.execSQL("UPDATE invoice_items SET rate = 40.0 WHERE itemName = 'Soap'") }
        book(pf) { phone -> book(cf) { pc ->   // now updated: 46 -> 47 with live sync on
            assertTrue(LiveSync.check(pc.syncSql(), "i2"))
            val k = phone.khataDao(); val inv = k.allInvoicesForBackup().single()
            val sent = LiveSync.export(phone.syncSql(), 0)
            suspend fun recv(sql: SyncSql, dev: String) = LiveSync.state(sql).peers.single { it.device == dev }.recv
            val at = recv(pc.syncSql(), me.device)
            // Either way round, the other version's parcel is refused whole and the place in its log is kept.
            assertEquals(LiveSync.Applied.Refused("schema 46"), LiveSync.applyFrom(pc.syncSql(), sent.copy(schema = 46), theirAck = 0))
            assertEquals(at, recv(pc.syncSql(), me.device))
            // The computer's own change, made at 46, reaches the phone.
            assertTrue(LiveSync.applyFrom(phone.syncSql(), LiveSync.export(pc.syncSql(), recv(phone.syncSql(), pcId.device)), theirAck = at) is LiveSync.Applied.Done)
            assertEquals(40.0, k.invoiceItems(inv.id).first { it.itemName == "Soap" }.rate, 0.0)
            k.updateInvoiceWithItems(inv, k.invoiceItems(inv.id).map { it.copy(batchNumber = "B-" + it.itemName) })
            assertTrue(LiveSync.applyFrom(pc.syncSql(), LiveSync.export(phone.syncSql(), at), theirAck = LiveSync.lastSeq(pc.syncSql())) is LiveSync.Applied.Done)
            val there = pc.khataDao()
            assertEquals(setOf("B-Soap", "B-Oil"), there.invoiceItems(there.allInvoicesForBackup().single().id).map { it.batchNumber }.toSet())
            assertEquals(LiveSync.fingerprint(phone.syncSql()), LiveSync.fingerprint(pc.syncSql()))
            assertNull(LiveSync.conflicts(pc.syncSql()).firstOrNull())
        } }
    }
}
