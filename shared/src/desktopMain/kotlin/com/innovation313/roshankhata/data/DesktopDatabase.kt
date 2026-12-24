package com.innovation313.roshankhata.data

import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.execSQL
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import java.io.File

/**
 * The computer's book: the same Room database as the phone (KhataDatabase,
 * its schema number is there), in one SQLite file. SQLite itself comes bundled with the app
 * (BundledSQLiteDriver), so nothing has to be installed on the computer.
 *
 * A new file starts at the current schema. The computer's first books were
 * written at 31 (18 Oct 2026), so every step from there is migrated here,
 * with the same SQL the phone runs (the shared Schema lists): a book the
 * owner already keeps must open on the next version, never be rebuilt.
 * A phone's book arrives through a backup (BackupCodec).
 */
object DesktopDatabase {

    /** 31 → 32: the counter (POS Phase 1, 21 Oct 2026). */
    private val MIGRATION_31_32 = object : Migration(31, 32) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema32.statements) connection.execSQL(sql)
        }
    }

    /** 32 → 33: returns (POS Phase 3, 21 Oct 2026). */
    private val MIGRATION_32_33 = object : Migration(32, 33) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema33.statements) connection.execSQL(sql)
        }
    }

    /** 33 → 34: staff logins (POS Phase 5, 21 Oct 2026). */
    private val MIGRATION_33_34 = object : Migration(33, 34) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema34.statements) connection.execSQL(sql)
        }
    }

    /** 34 → 35: stock adjustments and purchase orders (POS Phase 6, 21 Oct 2026). */
    private val MIGRATION_34_35 = object : Migration(34, 35) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema35.statements) connection.execSQL(sql)
        }
    }

    /** 35 → 36: the counter's second night — book settings, loyalty, shifts, packs, tax, variants, uids (21 Oct 2026). */
    private val MIGRATION_35_36 = object : Migration(35, 36) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema36.statements) connection.execSQL(sql)
        }
    }

    /** 36 → 37: a stock adjustment's batch (an expired lot written off), the same night. */
    private val MIGRATION_36_37 = object : Migration(36, 37) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema37.statements) connection.execSQL(sql)
        }
    }

    /** 37 → 38: a uid on every row a sync can carry, and an index on each (live sync, 22 Oct 2026). */
    private val MIGRATION_37_38 = object : Migration(37, 38) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema38.statements) connection.execSQL(sql)
        }
    }

    /** 38 → 39: the payment reference on khata and cashbook rows (28 Oct 2026). */
    private val MIGRATION_38_39 = object : Migration(38, 39) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema39.statements) connection.execSQL(sql)
        }
    }

    /** 39 → 40: the documents — an invoice's kind, status and the document it was made from (29 Oct 2026). */
    private val MIGRATION_39_40 = object : Migration(39, 40) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema40.statements) connection.execSQL(sql)
        }
    }

    /** 40 → 41: indexes only — date windows, entry numbers, the cashbook, the documents (30 Oct 2026). */
    private val MIGRATION_40_41 = object : Migration(40, 41) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema41.statements) connection.execSQL(sql)
        }
    }

    /** 41 → 42: one covering index in place of another — every per-party sum off the index (3 Nov 2026). */
    private val MIGRATION_41_42 = object : Migration(41, 42) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema42.statements) connection.execSQL(sql)
        }
    }

    /** 42 → 43: a party's private note, a cashbook row's and a cheque's picture (4 Nov 2026). */
    private val MIGRATION_42_43 = object : Migration(42, 43) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema43.statements) connection.execSQL(sql)
        }
    }

    /** 43 → 44: the book's seal, Kitab ki Muhar (4 Nov 2026). */
    private val MIGRATION_43_44 = object : Migration(43, 44) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema44.statements) connection.execSQL(sql)
        }
    }

    /** 44 → 45: an entry's kind (an opening balance is no sale) and a product's other names (16 Nov 2026). */
    private val MIGRATION_44_45 = object : Migration(44, 45) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema45.statements) connection.execSQL(sql)
        }
    }

    /** 45 → 46: who wrote a cashbook row, and the held ticket a sale came from (17 Nov 2026). */
    private val MIGRATION_45_46 = object : Migration(45, 46) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema46.statements) connection.execSQL(sql)
        }
    }

    /** 46 → 47: the batch number on an invoice's line (24 Dec 2026). */
    private val MIGRATION_46_47 = object : Migration(46, 47) {
        override fun migrate(connection: SQLiteConnection) {
            for (sql in Schema47.statements) connection.execSQL(sql)
        }
    }

    /** Every migration a computer's book may need, in order. */
    val MIGRATIONS = arrayOf<Migration>(
        MIGRATION_31_32, MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38,
        MIGRATION_38_39, MIGRATION_39_40, MIGRATION_40_41, MIGRATION_41_42, MIGRATION_42_43, MIGRATION_43_44,
        MIGRATION_44_45, MIGRATION_45_46, MIGRATION_46_47
    )

    fun open(file: File): KhataDatabase {
        file.parentFile?.mkdirs()
        return Room.databaseBuilder<KhataDatabase>(name = file.absolutePath)
            .setDriver(ShopDriver(BundledSQLiteDriver()))
            .setQueryCoroutineContext(Dispatchers.IO)
            .addMigrations(*MIGRATIONS)
            // Run by Room for the first connection of its pool only: what every connection needs is [ShopDriver]'s.
            .addCallback(object : androidx.room.RoomDatabase.Callback() {
                override fun onOpen(connection: androidx.sqlite.SQLiteConnection) {
                    // Units saved as a label ("بوری", "bori") become their key ("bag"), as the phone
                    // does on every open (23 Oct 2026, R02): otherwise stock reads "?" and a product splits.
                    // One read first, then one savepoint kept out of live sync's log (UnitWords.repairStored).
                    val needed: (String) -> Boolean = { sql ->
                        val st = connection.prepare(sql)
                        try { st.step() && st.getLong(0) != 0L } finally { st.close() }
                    }
                    val inTransaction: (() -> Unit) -> Unit = { body ->
                        // A savepoint begins a transaction where there is none and nests where there is one.
                        connection.execSQL("SAVEPOINT rk_units")
                        try {
                            body()
                            connection.execSQL("RELEASE rk_units")
                        } catch (e: Throwable) {
                            runCatching { connection.execSQL("ROLLBACK TO rk_units") }
                            runCatching { connection.execSQL("RELEASE rk_units") }
                            throw e
                        }
                    }
                    UnitWords.repairStored(needed = needed, inTransaction = inTransaction, exec = { sql -> connection.execSQL(sql) })
                    // A book whose sales still name the batches of a bill deleted for good is put right (B-01, 22 Dec 2026).
                    PointerMend.mendStored(needed = needed, inTransaction = inTransaction, exec = { sql -> connection.execSQL(sql) })
                }
            })
            .build()
    }

    /**
     * The settings every connection to the book has (23 Dec 2026, R6b-14, BC-3420). Room keeps a pool: one connection that
     * writes and a few that read, each opened when it is first wanted. Set in onOpen they reached only the first one, a
     * reader when the app begins by reading; and Room itself sets a WAL connection to `synchronous = NORMAL` after it is
     * opened, so setting it at the opening is not enough either. This driver sets them at the opening and answers a later
     * "synchronous = less" with FULL.
     *
     * FULL (8 Nov 2026 review, L133): in WAL mode NORMAL can lose the last commits when the power goes (load-shedding); a
     * shop's sales are worth the extra sync. A larger page cache and temporary tables in memory (21 Oct 2026): SQLite's
     * default 2 MB made every balance list read the file again on a laptop's slow disk. Nothing in the file changes.
     */
    internal class ShopDriver(private val real: SQLiteDriver) : SQLiteDriver {
        override fun open(fileName: String): SQLiteConnection {
            val connection = Kept(real.open(fileName))
            for (sql in EVERY_CONNECTION) runCatching { connection.execSQL(sql) }
            return connection
        }

        private class Kept(private val real: SQLiteConnection) : SQLiteConnection by real {
            override fun prepare(sql: String): SQLiteStatement = real.prepare(if (LESS_SAFE.containsMatchIn(sql)) FULL else sql)
        }
    }

    private const val FULL = "PRAGMA synchronous = FULL"
    private val EVERY_CONNECTION = listOf(FULL, "PRAGMA cache_size = -16000", "PRAGMA temp_store = MEMORY")
    /** A statement that sets `synchronous` (asking for its value has no "="). */
    private val LESS_SAFE = Regex("^\\s*PRAGMA\\s+synchronous\\s*=", RegexOption.IGNORE_CASE)

    /** Where the book lives: %APPDATA%\Roshan Khata on Windows, ~/.roshankhata elsewhere. */
    fun home(): File {
        val appData = System.getenv("APPDATA")
        return if (!appData.isNullOrBlank()) File(appData, "Roshan Khata")
        else File(System.getProperty("user.home"), ".roshankhata")
    }
}
