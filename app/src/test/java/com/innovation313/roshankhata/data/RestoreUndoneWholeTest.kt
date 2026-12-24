package com.innovation313.roshankhata.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** R3a-19 and R3a-20 on a real book: a wrong restore, undone; and the copy a damaged book is rebuilt from. */
@RunWith(AndroidJUnit4::class)
class RestoreUndoneWholeTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val copies get() = File(context.filesDir, "snapshots")

    @Before fun start() = clear()

    @After fun clear() {
        KhataDatabase.closeActive()
        context.deleteDatabase(Businesses.LEGACY_FILE)
        copies.deleteRecursively()
        PartyPhoto.folder(context).deleteRecursively()
        for (p in listOf("roshan_khata_prefs", "snapshots", "book_recovery", "businesses")) context.getSharedPreferences(p, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun shop(name: String, iban: String?) {
        BusinessProfile.setBusinessName(context, name); BusinessProfile.setBankIban(context, iban)
    }

    private fun photoOf(id: Long) = File(PartyPhoto.folder(context), "party_$id.jpg")

    @Test fun `an undone restore brings back the shop's IBAN and each customer's own photo`() = runBlocking {
        // Another shop's backup: two other people, its own IBAN.
        shop("Demo Seeds", "PK00SEEDS")
        val other = Room.inMemoryDatabaseBuilder(context, KhataDatabase::class.java).build()
        other.khataDao().insertParty(Party(name = "Nadia")); other.khataDao().insertParty(Party(name = "Rashid"))
        val wrong = Backup.parseText(Backup.export(context, other.khataDao())).second!!
        other.close()

        shop("Demo Feed", null)
        val hina = KhataDatabase.get(context).khataDao().insertParty(Party(name = "Hina"))
        photoOf(hina).apply { parentFile!!.mkdirs() }.writeText("hina's face")
        assertTrue(Snapshots.keepNow(context))
        Backup.restore(context, KhataDatabase.get(context).khataDao(), wrong)
        assertEquals("PK00SEEDS", BusinessProfile.bankIban(context))
        assertFalse("not on Nadia's account", photoOf(hina).isFile)

        val kept = Snapshots.list(context).first { it.beforeRestore }
        assertTrue(Snapshots.restore(context, kept) is Snapshots.RestoreResult.Ok)
        assertEquals("Demo Feed", BusinessProfile.businessName(context))
        assertEquals("the blank comes back blank", null, BusinessProfile.bankIban(context))
        assertEquals("hina's face", photoOf(hina).readText())
        assertEquals(listOf("Hina"), KhataDatabase.get(context).khataDao().allPartiesForBackup().map { it.name })
    }

    @Test fun `after a restore the newest copy is of the restored book`() = runBlocking {
        shop("Demo Feed", null)
        val other = Room.inMemoryDatabaseBuilder(context, KhataDatabase::class.java).build()
        other.khataDao().insertParty(Party(name = "Right")); other.khataDao().insertParty(Party(name = "Right too"))
        val right = Backup.parseText(Backup.export(context, other.khataDao())).second!!
        other.close()
        KhataDatabase.get(context).khataDao().insertParty(Party(name = "Wrong"))
        Snapshots.maybeToday(context)
        assertTrue(Snapshots.keepNow(context))
        Thread.sleep(1_100) // the kept copy's name carries whole seconds
        Backup.restore(context, KhataDatabase.get(context).khataDao(), right)
        KhataDatabase.closeActive()
        val live = context.getDatabasePath(Businesses.LEGACY_FILE)
        context.deleteDatabase(Businesses.LEGACY_FILE)
        assertNotNull(Snapshots.rebuildMissingBook(context, live))
        assertEquals("the restored book, not the one it replaced", 2L, Snapshots.ledgerRows(live))
    }

    @Test fun `a copy being kept is not swept, a side file goes with its copy`() {
        copies.mkdirs()
        val young = File(copies, "khata-20270104-143200.db.tmp").apply { writeText("being written") }
        val old = File(copies, "khata-20270103-143200.db.tmp").apply { writeText("left"); setLastModified(System.currentTimeMillis() - 2 * 3_600_000L) }
        val alone = File(copies, "khata-20260101.db.shop").apply { writeText("{}") }
        runBlocking { KhataDatabase.get(context).khataDao().insertParty(Party(name = "Hina")) }
        Snapshots.refreshToday(context)
        assertTrue(young.isFile); assertFalse(old.exists()); assertFalse(alone.exists())
        assertTrue(CopyShop.fileOf(Snapshots.list(context).single { !it.beforeRestore }.file).isFile)
    }

    @Test fun `the good copies of a lost book stay, and thirty are not kept for good`() {
        copies.mkdirs()
        fun copy(day: String, entries: Int) = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(File(copies, "khata-$day.db"), null).use { db ->
            db.execSQL("CREATE TABLE transactions (id INTEGER PRIMARY KEY, isDeleted INTEGER NOT NULL DEFAULT 0)")
            repeat(entries) { db.execSQL("INSERT INTO transactions (isDeleted) VALUES (0)") }
        }
        fun days() = Snapshots.list(context).count { !it.beforeRestore }
        copy("20200101", 40); for (d in 2..9) copy("2020010$d", 1)
        runBlocking { KhataDatabase.get(context).khataDao().insertParty(Party(name = "Hina")) }
        Snapshots.refreshToday(context)
        assertEquals("nothing goes while a copy holds far more", 10, days())
        File(copies, "khata-20200101.db").delete()
        Snapshots.refreshToday(context)
        assertEquals("seven again once it has gone", 7, days())
    }
}
