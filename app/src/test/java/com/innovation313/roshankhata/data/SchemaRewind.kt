package com.innovation313.roshankhata.data

import android.database.sqlite.SQLiteDatabase
import org.junit.Assert.assertTrue

/**
 * Takes a real database file back to an older schema, for the migration
 * tests: today's tables with exactly what a version added taken out again.
 *
 * Robolectric's SQLite predates ALTER TABLE … DROP COLUMN (3.35), so a
 * column is removed the way every SQLite supports: rebuild the table from
 * its own CREATE statement minus that column, copy the rows across, put the
 * indices back. A table with rows keeps them.
 */
object SchemaRewind {

    fun sqlOf(raw: SQLiteDatabase, type: String, table: String): List<String> =
        raw.rawQuery(
            "SELECT sql FROM sqlite_master WHERE type = ? AND tbl_name = ? AND sql IS NOT NULL",
            arrayOf(type, table)
        ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }

    /**
     * Rebuilds [table] without [columns]. Each column's declaration is cut out
     * of the CREATE statement by name, whatever its type or NOT NULL, and the
     * test fails loudly if a name was not found — a rewind that silently left
     * a column in place would make the migration under test "add" a column
     * that already exists and fail for the wrong reason.
     */
    fun stripColumns(raw: SQLiteDatabase, table: String, columns: List<String>) {
        val create = sqlOf(raw, "table", table).single()
        val indices = sqlOf(raw, "index", table)
        var older = create
        for (col in columns) {
            val m = Regex(", `$col` [A-Z]+( NOT NULL)?( DEFAULT [^,)]+)?").find(older)
                ?: error("could not find column $col in: $create")
            older = older.removeRange(m.range)
        }
        val keep = raw.rawQuery("PRAGMA table_info($table)", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val col = c.getString(c.getColumnIndexOrThrow("name"))
                    if (col !in columns) add("`$col`")
                }
            }
        }.joinToString(", ")
        raw.execSQL("ALTER TABLE $table RENAME TO ${table}_newer")
        raw.execSQL(older)
        raw.execSQL("INSERT INTO $table ($keep) SELECT $keep FROM ${table}_newer")
        raw.execSQL("DROP TABLE ${table}_newer")
        // Indices on the dropped columns are gone with them; the rest come back.
        indices.filter { idx -> columns.none { idx.contains("`$it`") } }.forEach { raw.execSQL(it) }
    }

    /** Undo version 47: the batch number on an invoice's line (24 Dec 2026). */
    fun undo47(raw: SQLiteDatabase) {
        raw.execSQL("PRAGMA foreign_keys = OFF")
        raw.execSQL("PRAGMA legacy_alter_table = ON")
        for ((table, cols) in Schema47.newColumns) stripColumns(raw, table, cols)
    }

    /** Undo version 46: who wrote a cashbook row, and a sale's held ticket with its index (17 Nov 2026). Undoes 47 first. */
    fun undo46(raw: SQLiteDatabase) {
        undo47(raw)
        raw.execSQL("PRAGMA foreign_keys = OFF")
        raw.execSQL("PRAGMA legacy_alter_table = ON")
        for (idx in Schema46.newIndices) raw.execSQL("DROP INDEX IF EXISTS `$idx`")
        for ((table, cols) in Schema46.newColumns) stripColumns(raw, table, cols)
        for ((table, cols) in Schema46.newColumns) {
            val now = raw.rawQuery("PRAGMA table_info($table)", null).use { c ->
                buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
            }
            assertTrue("rewind left ${cols.filter { it in now }} on $table", cols.none { it in now })
        }
    }

    /** Undo version 45: an entry's kind on transactions and a product's other names (16 Nov 2026). Undoes 46 first. */
    fun undo45(raw: SQLiteDatabase) {
        undo46(raw)
        raw.execSQL("PRAGMA foreign_keys = OFF")
        raw.execSQL("PRAGMA legacy_alter_table = ON")
        for ((table, cols) in Schema45.newColumns) stripColumns(raw, table, cols)
        for ((table, cols) in Schema45.newColumns) {
            val now = raw.rawQuery("PRAGMA table_info($table)", null).use { c ->
                buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
            }
            assertTrue("rewind left ${cols.filter { it in now }} on $table", cols.none { it in now })
        }
    }

    /** Undo version 44: the book's seals, one table and its index (4 Nov 2026). Undoes 45 first. */
    fun undo44(raw: SQLiteDatabase) {
        undo45(raw)
        for (t in Schema44.newTables) raw.execSQL("DROP TABLE IF EXISTS `$t`")
        val left = raw.rawQuery("SELECT name FROM sqlite_master", null).use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(0)) }
        }
        assertTrue("rewind left ${Schema44.newTables + Schema44.newIndices}", (Schema44.newTables + Schema44.newIndices).none { it in left })
    }

    /** Undo version 43: a party's note, a cashbook row's and a cheque's photo path (4 Nov 2026). Undoes 44 first. */
    fun undo43(raw: SQLiteDatabase) {
        undo44(raw)
        raw.execSQL("PRAGMA foreign_keys = OFF")
        raw.execSQL("PRAGMA legacy_alter_table = ON")
        for ((table, cols) in Schema43.newColumns) stripColumns(raw, table, cols)
        for ((table, cols) in Schema43.newColumns) {
            val now = raw.rawQuery("PRAGMA table_info($table)", null).use { c ->
                buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
            }
            assertTrue("rewind left ${cols.filter { it in now }} on $table", cols.none { it in now })
        }
    }

    /** Undo version 42: the covering index out, version 41's (partyId, isDeleted, timestamp) back (3 Nov 2026). Undoes 43 first. */
    fun undo42(raw: SQLiteDatabase) {
        undo43(raw)
        for (idx in Schema42.newIndices) raw.execSQL("DROP INDEX IF EXISTS `$idx`")
        for (create in Schema42.droppedIndices.values) raw.execSQL(create)
        val left = raw.rawQuery("SELECT name FROM sqlite_master WHERE type = 'index'", null).use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(0)) }
        }
        assertTrue("rewind left ${Schema42.newIndices.filter { it in left }}", Schema42.newIndices.none { it in left })
        assertTrue("rewind did not put back ${Schema42.droppedIndices.keys - left}", left.containsAll(Schema42.droppedIndices.keys))
    }

    /** Undo version 41: indexes only (30 Oct 2026). Undoes 42 first. */
    fun undo41(raw: SQLiteDatabase) {
        undo42(raw)
        for (idx in Schema41.newIndices) raw.execSQL("DROP INDEX IF EXISTS `$idx`")
        val left = raw.rawQuery("SELECT name FROM sqlite_master WHERE type = 'index'", null).use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(0)) }
        }
        assertTrue("rewind left ${Schema41.newIndices.filter { it in left }}", Schema41.newIndices.none { it in left })
    }

    /** Undo version 40: the documents' kind, status and source on invoices, and the source's index. Undoes 41 first. */
    fun undo40(raw: SQLiteDatabase) {
        undo41(raw)
        raw.execSQL("PRAGMA foreign_keys = OFF")
        raw.execSQL("PRAGMA legacy_alter_table = ON")
        for (idx in Schema40.newIndices) raw.execSQL("DROP INDEX IF EXISTS `$idx`")
        for ((table, cols) in Schema40.newColumns) stripColumns(raw, table, cols)
        for ((table, cols) in Schema40.newColumns) {
            val now = raw.rawQuery("PRAGMA table_info($table)", null).use { c ->
                buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
            }
            assertTrue("rewind left ${cols.filter { it in now }} on $table", cols.none { it in now })
        }
    }

    /** Undo version 39: the payment reference on transactions and cashbook. Undoes 40 first. */
    fun undo39(raw: SQLiteDatabase) {
        undo40(raw)
        raw.execSQL("PRAGMA foreign_keys = OFF")
        raw.execSQL("PRAGMA legacy_alter_table = ON")
        for ((table, cols) in Schema39.newColumns) stripColumns(raw, table, cols)
        for ((table, cols) in Schema39.newColumns) {
            val now = raw.rawQuery("PRAGMA table_info($table)", null).use { c ->
                buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
            }
            assertTrue("rewind left ${cols.filter { it in now }} on $table", cols.none { it in now })
        }
    }

    /**
     * Undo version 38: the uid indices on all 27 tables, and the uid column on
     * the 15 tables that gained it there. Undoes 39 first.
     */
    fun undo38(raw: SQLiteDatabase) {
        undo39(raw)
        raw.execSQL("PRAGMA foreign_keys = OFF")
        raw.execSQL("PRAGMA legacy_alter_table = ON")
        for (idx in Schema38.newIndices) raw.execSQL("DROP INDEX IF EXISTS `$idx`")
        for ((table, cols) in Schema38.newColumns) stripColumns(raw, table, cols)
        for ((table, cols) in Schema38.newColumns) {
            val now = raw.rawQuery("PRAGMA table_info($table)", null).use { c ->
                buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
            }
            assertTrue("rewind left ${cols.filter { it in now }} on $table", cols.none { it in now })
        }
    }

    /** Undo version 37: the batch on a stock adjustment. Undoes 38 first. */
    fun undo37(raw: SQLiteDatabase) {
        undo38(raw)
        raw.execSQL("PRAGMA foreign_keys = OFF")
        raw.execSQL("PRAGMA legacy_alter_table = ON")
        for ((table, cols) in Schema37.newColumns) stripColumns(raw, table, cols)
    }

    /**
     * Undo version 36: its three tables (book settings, loyalty, shifts), the
     * products' packs/tax/variants, the sale lines' tax, the audit seal and
     * every uid. Undoes 37 first.
     */
    fun undo36(raw: SQLiteDatabase) {
        undo37(raw)
        raw.execSQL("PRAGMA foreign_keys = OFF")
        raw.execSQL("PRAGMA legacy_alter_table = ON")
        for (t in Schema36.newTables) raw.execSQL("DROP TABLE IF EXISTS $t")
        for ((table, cols) in Schema36.newColumns) stripColumns(raw, table, cols)
        for ((table, cols) in Schema36.newColumns) {
            val now = raw.rawQuery("PRAGMA table_info($table)", null).use { c ->
                buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
            }
            assertTrue("rewind left ${cols.filter { it in now }} on $table", cols.none { it in now })
        }
    }

    /** Undo version 35 (stock adjustments, purchase orders): three tables. Undoes 36 first. */
    fun undo35(raw: SQLiteDatabase) {
        undo36(raw)
        raw.execSQL("PRAGMA foreign_keys = OFF")
        for (t in Schema35.newTables) raw.execSQL("DROP TABLE IF EXISTS $t")
    }

    /** Undo version 34 (staff logins): three columns on staff. Undoes 35 first. */
    fun undo34(raw: SQLiteDatabase) {
        undo35(raw)
        raw.execSQL("PRAGMA foreign_keys = OFF")
        raw.execSQL("PRAGMA legacy_alter_table = ON")
        for ((table, cols) in Schema34.newColumns) stripColumns(raw, table, cols)
    }

    /** Undo version 33 (returns): its two tables. Undoes 34 first. */
    fun undo33(raw: SQLiteDatabase) {
        undo34(raw)
        raw.execSQL("PRAGMA foreign_keys = OFF")
        for (t in Schema33.newTables) raw.execSQL("DROP TABLE IF EXISTS $t")
    }

    /** Undo version 32 (the counter): its four tables and its seven columns. Undoes 33 first. */
    fun undo32(raw: SQLiteDatabase) {
        undo33(raw)
        raw.execSQL("PRAGMA foreign_keys = OFF")
        raw.execSQL("PRAGMA legacy_alter_table = ON")
        for (t in Schema32.newTables) raw.execSQL("DROP TABLE IF EXISTS $t")
        for ((table, cols) in Schema32.newColumns) stripColumns(raw, table, cols)
        for ((table, cols) in Schema32.newColumns) {
            val now = raw.rawQuery("PRAGMA table_info($table)", null).use { c ->
                buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
            }
            assertTrue("rewind left ${cols.filter { it in now }} on $table", cols.none { it in now })
        }
    }
}
