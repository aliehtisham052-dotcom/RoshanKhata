package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * "What will be lost" is complete by construction (BC-3484): one row in every table of the book, a copy made of it, and
 * then, table by table, a row more here and every figure changed here. A restore would undo each, so each must be told.
 * A table added to the book and not to [RestoreCheck] fails the first test.
 */
class RestoreTellsEveryTableTest {

    private lateinit var dir: File
    private lateinit var db: KhataDatabase
    private lateinit var tables: List<String>
    private class Col(val name: String, val type: String, val notNull: Boolean, val pk: Boolean)
    private val cols = HashMap<String, List<Col>>()

    /** Figures of a ticket and its lines that never change alone: the ticket's own total does with them, and a worker's percent is written once, with the sale. */
    private val withTheTotal = setOf(
        "sales.subtotal", "sales.discountAmount", "sales.taxPercent", "sales.taxAmount", "sales.roundOff", "sales.commissionPercent",
        "sale_items.costRate", "sale_items.taxRate", "sale_items.taxAmount", "transactions.quantity"
    )

    @Before
    fun open() = runBlocking {
        dir = Files.createTempDirectory("rk-loss").toFile()
        db = DesktopDatabase.open(dir.resolve("book.db"))
        tables = db.syncSql().read {
            rows("SELECT name FROM sqlite_master WHERE type = 'table'", types = "T").map { it[0] as String }
        }.filter { it != "room_master_table" && it != "android_metadata" && !it.startsWith("sqlite_") && !it.startsWith("sync_") }.sorted()
        for (t in tables) cols[t] = db.syncSql().read {
            rows("SELECT name, type, \"notnull\", pk FROM pragma_table_info('$t')", types = "TTII").map { Col(it[0] as String, it[1] as String, it[2] == 1L, it[3] != 0L) }
        }
        val order = SyncSchema.tables.map { it.name }
        db.syncSql().write { exec("PRAGMA defer_foreign_keys = ON"); for (t in tables.sortedBy { order.indexOf(it) }) insert(t, 1) }
    }

    @After
    fun close() { db.close(); dir.deleteRecursively() }

    /** One row of made-up values: every column filled, a pointer that must be there on row 1, any other empty. */
    private suspend fun SyncTx.insert(table: String, id: Int) {
        val fks = SyncSchema.table(table)?.fks.orEmpty()
        val c = cols[table]!!
        val values = c.map {
            when {
                it.name == "id" -> id.toLong()
                it.name in fks -> if (it.notNull) 1L else null
                it.name == "uid" -> "%032x".format(tables.indexOf(table) * 1000 + id)
                it.name == "day" || it.name == "sealedAt" || it.name == "toId" -> 1_700_000_000_000L + id * 86_400_000L
                it.type == "REAL" -> 10.0
                it.type == "INTEGER" -> if (it.name.startsWith("is") || it.name == "taxIncluded" || it.name.startsWith("deleted") || it.name.startsWith("no")) 0L else 1L
                it.type == "BLOB" -> null
                else -> "made up $id"
            }
        }
        exec("INSERT INTO `$table` (${c.joinToString { "`${it.name}`" }}) VALUES (${c.joinToString { "?" }})", values)
    }

    /** Which rows the check reads as corrected, for the message of a failure. */
    private suspend fun differs(copy: BackupCodec.ParsedBackup): String {
        suspend fun <T> of(o: RestoreCheck.Other<T>): List<String> {
            val there = o.there(copy).associateBy { o.uid(it) }
            return o.here(db.khataDao()).mapNotNull { r -> there[o.uid(r)]?.let { c -> if (o.says(r) != o.says(c)) "${o.table}: ${o.says(r)} / ${o.says(c)}" else null } }
        }
        val d = db.khataDao()
        return (RestoreCheck.OTHERS.flatMap { of(it) } + "cash ${d.allCashForBackup()} / ${copy.cash}" + "sales ${d.allSalesForBackup()} / ${copy.sales}" +
            "settings ${d.allSettingsForBackup()} / ${copy.settings}").joinToString("; ")
    }

    private suspend fun copy(): BackupCodec.ParsedBackup {
        val out = java.io.StringWriter()
        BackupCodec.exportTo(db.khataDao(), "Shop", JSONObject(), out)
        val (r, parsed) = BackupCodec.parseText(out.toString())
        return parsed ?: error("$r")
    }

    @Test
    fun `every table of the book is told or is left out with a reason`() {
        val told = RestoreCheck.OTHERS.flatMap { listOf(it.table) + it.lines } + RestoreCheck.OWN
        assertEquals("no table twice", told.size, told.toSet().size)
        assertEquals("a table a restore wipes and RestoreCheck does not know", tables, (told + RestoreCheck.NOT_TOLD.keys).sorted())
        assertTrue(RestoreCheck.NOT_TOLD.values.all { it.length > 20 })
    }

    @Test
    fun `a row more here, in any table, is told`() = runBlocking {
        val copy = copy()
        assertTrue("the same book loses nothing: ${RestoreCheck.of(db.khataDao(), copy)} ${differs(copy)}", RestoreCheck.of(db.khataDao(), copy).none)
        for (t in tables - RestoreCheck.NOT_TOLD.keys) {
            db.syncSql().write { insert(t, 2) }
            assertTrue("$t: a row made here since the copy", !RestoreCheck.of(db.khataDao(), copy).none)
            db.syncSql().write { exec(if (t == SyncSchema.SETTINGS) "DELETE FROM `$t` WHERE `key` = 'made up 2'" else "DELETE FROM `$t` WHERE id = 2") }
            assertTrue("$t: put back", RestoreCheck.of(db.khataDao(), copy).none)
        }
    }

    @Test
    fun `a figure corrected here, in any table, is told`() = runBlocking {
        val copy = copy()
        var seen = 0
        for (t in tables - RestoreCheck.NOT_TOLD.keys) for (c in cols[t]!!.filter { it.type == "REAL" }) {
            if ("$t.${c.name}" in withTheTotal) continue
            db.syncSql().write { exec("UPDATE `$t` SET `${c.name}` = 500.0") }
            val loss = RestoreCheck.of(db.khataDao(), copy)
            assertTrue("$t.${c.name} corrected from 10 to 500", loss.edited + loss.changed + loss.others > 0)
            db.syncSql().write { exec("UPDATE `$t` SET `${c.name}` = 10.0") }
            seen++
        }
        assertTrue("$seen figures", seen > 40)
        assertTrue(RestoreCheck.of(db.khataDao(), copy).none)
    }

    @Test
    fun `a salary, a corrected cashbook row, a bounced cheque and a second Ali are each said in their own words`() = runBlocking {
        val copy = copy()
        db.syncSql().write {
            insert("staff_payments", 2)
            exec("UPDATE cashbook SET amount = 500.0")
            exec("UPDATE cheques SET status = 2")
            insert("parties", 2)
            exec("UPDATE parties SET name = 'made up 1' WHERE id = 2")
        }
        val loss = RestoreCheck.of(db.khataDao(), copy)
        assertEquals(1, loss.wages)
        assertEquals(2, loss.edited)
        assertEquals("one Ali in the copy does not cover two here", 1, loss.parties)
        assertEquals(0, loss.others)
        // The bin counts too: a row deleted here comes back, one deleted there goes.
        db.syncSql().write { exec("UPDATE cashbook SET amount = 10.0, isDeleted = 1") }
        assertEquals(2, RestoreCheck.of(db.khataDao(), copy).edited)
    }
}
