package com.innovation313.roshankhata.data

import java.io.StringWriter
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every column of every table goes out in a backup and comes back (B-11, B-12, 22 Dec 2026). Each table gets a row whose every
 * column holds its own value; a column added to a table and forgotten in BackupCodec comes back changed and fails here. */
class BackupEveryColumnTest {

    // sync_* are this device's own; sqlite_sequence is SQLite's; a table with no rows to carry is named here with its reason.
    private val notCarried = setOf("android_metadata", "room_master_table", "sqlite_sequence")

    private suspend fun SyncSql.tables(): List<String> = read {
        rows("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name", types = "T").map { it[0] as String }
            .filter { it !in notCarried && !it.startsWith("sync_") }
    }

    private suspend fun SyncSql.dump(table: String): String = read {
        val cols = rows("PRAGMA table_info(`$table`)", types = "ITTITI").map { it[1] as String }.sorted()
        rows("SELECT " + cols.joinToString(" || '|' || ") { "'$it=' || COALESCE(CAST(`$it` AS TEXT), 'NULL')" } + " FROM `$table` ORDER BY 1", types = "T").joinToString("\n") { it[0] as String }
    }

    /** The other tables' ids a pointer must lead to: every table's one row is id 1, so each pointer is 1. */
    private fun pointer(name: String) = name != "id" && (name.endsWith("Id") || name in setOf("refundCashId"))

    @Test
    fun `a row with a value of its own in every column comes back whole`() = moneyBook { dao, db ->
        val sql = db.syncSql()
        val tables = sql.tables()
        assertTrue("the schema has its tables: $tables", tables.size >= 31)
        sql.write {
            exec("PRAGMA defer_foreign_keys = ON", emptyList())
            for ((t, table) in tables.withIndex()) {
                val cols = rows("PRAGMA table_info(`$table`)", types = "ITTITI")
                val values = cols.mapIndexed { i, c ->
                    val name = c[1] as String
                    val type = (c[2] as String).uppercase()
                    val special: Any? = when {
                        name == "id" -> 1L
                        pointer(name) -> 1L
                        table == "book_settings" && name == "key" -> "made_up_key"
                        // Read back by a rule, so given a value the rule keeps: an entry's kind, a product's keys made from its name.
                        table == "transactions" && name == "entryKind" -> EntryKind.OPENING
                        table == "products" && name == "nameKey" -> ProductName.key("products-name")
                        table == "products" && name == "normalisedName" -> ProductName.normalised("products-name")
                        name.startsWith("is") || name == "noEntryShare" || name == "taxIncluded" || name == "countsAsCash" -> 1L
                        type.contains("INT") -> 1_000L + 50 * t + i
                        type.contains("REAL") -> 10.5 + t + i / 64.0
                        else -> "$table-$name"
                    }
                    name to special
                }
                exec("INSERT INTO `$table` (" + values.joinToString { "`${it.first}`" } + ") VALUES (" + values.joinToString { "?" } + ")", values.map { it.second })
            }
        }
        val out = StringWriter().also { BackupCodec.exportTo(dao, null, JSONObject(), it) }.toString()
        val (result, data) = BackupCodec.parseText(out)
        assertTrue("$result", result is BackupCodec.ImportResult.Ok)
        assertEquals("no link of these rows is lost", 0, (result as BackupCodec.ImportResult.Ok).clearedLinks)
        moneyBook { fresh, there ->
            BackupCodec.restoreLedger(fresh, data!!, keepAccess = false)
            val back = there.syncSql()
            // The restore writes its own line in Who did what: the copy's row must be there beside it.
            val wrong = tables.filter { if (it == "audit_log") sql.dump(it) !in back.dump(it) else sql.dump(it) != back.dump(it) }.map { t -> "$t\n  out:  ${sql.dump(t)}\n  back: ${back.dump(t)}" }
            assertEquals("columns not carried:\n" + wrong.joinToString("\n"), 0, wrong.size)
        }
    }
}
