package com.innovation313.roshankhata

import androidx.room.Room
import androidx.room.util.TableInfo
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.MIGRATION_28_29
import com.innovation313.roshankhata.data.MIGRATION_33_34
import com.innovation313.roshankhata.data.Schema36
import com.innovation313.roshankhata.data.Schema38
import com.innovation313.roshankhata.data.Schema47
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The v29 migration builds the three staff tables EXACTLY as Room expects them.
 *
 * MigrationChainTest only proves the chain is unbroken, and every other
 * on-device test starts from a fresh install, which Room builds from the
 * entities without running any migration. So a wrong column in the migration
 * would pass all of CI and then crash every phone that updates. This test
 * runs MIGRATION_28_29 on an empty database and compares each table, column
 * by column and index by index, with the table Room creates itself — the same
 * comparison Room makes when it opens a migrated database.
 */
class StaffMigrationOnDeviceTest {

    @Test
    fun migration_tables_match_what_room_builds() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()

        val migrated = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {}
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        ).writableDatabase
        MIGRATION_28_29.migrate(migrated)
        // The counter logins (v34) added role and the PIN hash to staff; the migrated table must carry them too.
        MIGRATION_33_34.migrate(migrated)
        // Schema 36 gave staff_payments a uid; only its own lines of the list apply to these three tables.
        for (sql in Schema36.statements.filter { it.contains("staff_payments") }) migrated.execSQL(sql)
        // Schema 38 gave staff and staff_attendance a uid, and all three an index on it (live sync, 22 Oct 2026).
        for (sql in Schema38.statements.filter { it.contains("`staff") }) migrated.execSQL(sql)
        // Schema 39 (28 Oct 2026) touches transactions and cashbook only, schema 40 (29 Oct 2026) invoices only and
        // schema 41 (30 Oct 2026) adds indexes on those three only, schema 42 (3 Nov 2026) changes one index on
        // transactions and schema 43 (4 Nov 2026) adds a column each to parties, cashbook and cheques: nothing of any
        // of them reaches these three tables.
        // Schema 44 (4 Nov 2026) adds one table of its own, book_seals, and nothing to these three.
        // Schema 45 (16 Nov 2026) adds a column to transactions (entryKind) and one to products (otherNames): nothing to
        // these three, so no line of it belongs here (lesson 32 is about columns ON these tables).
        // Schema 46 (17 Nov 2026) adds cashbook.createdBy and sales.heldUid with its index: nothing to these three either.
        // Schema 47 (24 Dec 2026) gives a worker his commission.
        for (sql in Schema47.statements.filter { it.startsWith("ALTER TABLE staff") }) migrated.execSQL(sql)

        val room = Room.inMemoryDatabaseBuilder(context, KhataDatabase::class.java).build()
        val fresh = room.openHelper.writableDatabase

        for (table in listOf("staff", "staff_attendance", "staff_payments")) {
            assertEquals("table $table", TableInfo.read(fresh, table), TableInfo.read(migrated, table))
        }
        room.close()
        migrated.close()
    }
}
