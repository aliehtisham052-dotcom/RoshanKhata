package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.Party
import com.innovation313.roshankhata.data.Snapshots
import com.innovation313.roshankhata.data.whileClosed
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The copy the phone keeps before a restore is the whole book, newest writes
 * included, and checks out on its own (22 Oct 2026, the review: it was the
 * file copied as it lay, whether or not the log had been folded into it).
 */
@RunWith(AndroidJUnit4::class)
class SnapshotsOnDeviceTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun theCopyKeptBeforeARestoreHoldsTheNewestWrites(): Unit = runBlocking {
        val dao = KhataDatabase.get(context).khataDao()
        val name = "Snapshot check " + System.nanoTime()
        val id = dao.insertParty(Party(name = name))
        try {
            assertTrue("kept", Snapshots.keepNow(context))
            val kept = Snapshots.list(context).first { it.beforeRestore }
            try {
                assertFalse("no log left beside the copy", File(kept.file.path + "-wal").exists())
                SQLiteDatabase.openDatabase(kept.file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                    db.rawQuery("PRAGMA quick_check", null).use { c ->
                        assertTrue(c.moveToFirst())
                        assertEquals("ok", c.getString(0))
                    }
                    db.rawQuery("SELECT COUNT(*) FROM parties WHERE name = ?", arrayOf(name)).use { c ->
                        assertTrue(c.moveToFirst())
                        assertEquals("the newest write is in the copy", 1, c.getInt(0))
                    }
                }
            } finally {
                kept.file.delete()
            }
        } finally {
            dao.softDeleteParty(id)
            dao.purgeParty(id)
        }
        Unit
    }

    /**
     * A copy kept with its own log (a damaged book's, or a before-restore copy whose close could
     * not fold) comes back WITH the writes in that log (23 Oct 2026, review R07: the file was
     * copied alone and the book came back older than the copy chosen).
     */
    @Test
    fun aCopyWithItsOwnLogIsRestoredWithTheLog(): Unit = runBlocking {
        val before = "Wal restore " + System.nanoTime()
        val after = before + " (in the log)"
        val id = KhataDatabase.get(context).khataDao().insertParty(Party(name = before))
        val made = mutableListOf<File>()
        try {
            assertTrue("kept", Snapshots.keepNow(context))
            val base = Snapshots.list(context).first { it.beforeRestore }.file
            made += base
            // The copy with a write that lives only in its log: opened in WAL mode, no automatic
            // checkpoint, one change, and the file and its log copied while it is still open.
            val chosen = File(base.parentFile, base.name.removeSuffix(".db") + "-77.db")
            made += chosen
            val db = SQLiteDatabase.openDatabase(
                base.path, null, SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING
            )
            try {
                db.rawQuery("PRAGMA wal_autocheckpoint=0", null).use { it.moveToFirst() }
                db.execSQL("UPDATE parties SET name = ? WHERE id = ?", arrayOf<Any>(after, id))
                val wal = File(base.path + "-wal")
                assertTrue("the change is in the log", wal.isFile && wal.length() > 0)
                base.copyTo(chosen, overwrite = true)
                wal.copyTo(File(chosen.path + "-wal"), overwrite = true)
            } finally {
                db.close()
            }
            val snapshot = Snapshots.Snapshot(chosen, System.currentTimeMillis(), chosen.length(), beforeRestore = true)
            val result = Snapshots.restore(context, snapshot)
            assertTrue("restored", result is Snapshots.RestoreResult.Ok)
            val party = KhataDatabase.get(context).khataDao().getParty(id)
            assertEquals("the log's write came back with the copy", after, party?.name)
        } finally {
            val dao = KhataDatabase.get(context).khataDao()
            dao.softDeleteParty(id)
            dao.purgeParty(id)
            for (f in made) { f.delete(); File(f.path + "-wal").delete(); File(f.path + "-shm").delete() }
        }
        Unit
    }

    /**
     * The daily-copy restore as it stands after the ANR audit of 2 Dec 2026 (C2): the copy it keeps is the book as it
     * was replaced, its newest write included, and checks out on its own; the book is then the chosen copy; its steps
     * are said in order; nothing of the swap is left beside the book.
     */
    @Test
    fun aRestoreKeepsTheBookAsItWasReplaced(): Unit = runBlocking {
        val older = "Restore keep " + System.nanoTime()
        val newer = "$older (after the copy)"
        val oldId = KhataDatabase.get(context).khataDao().insertParty(Party(name = older))
        val made = mutableListOf<File>()
        try {
            assertTrue("kept", Snapshots.keepNow(context))
            val chosen = Snapshots.list(context).first { it.beforeRestore }
            made += chosen.file
            val newId = KhataDatabase.get(context).khataDao().insertParty(Party(name = newer))
            val before = keptPaths()

            val steps = mutableListOf<Snapshots.Step>()
            val result = Snapshots.restore(context, chosen) { steps += it }
            assertTrue("restored", result is Snapshots.RestoreResult.Ok)
            assertEquals(listOf(Snapshots.Step.CHECKED, Snapshots.Step.KEPT, Snapshots.Step.REPLACED), steps)

            val kept = Snapshots.list(context).filter { it.beforeRestore && it.file.path !in before }
            assertEquals("one copy kept by the restore", 1, kept.size)
            made += kept[0].file
            assertEquals("ok", quickCheck(kept[0].file))
            assertTrue("the write made after the chosen copy is in the copy kept", names(kept[0].file, newer).contains(newer))
            assertNull("the book is the chosen copy", KhataDatabase.get(context).khataDao().getParty(newId))
            val live = liveBook()
            for (side in listOf(".restoring", "-wal.old", "-journal.old")) assertFalse("$side left", File(live.path + side).exists())
        } finally {
            val dao = KhataDatabase.get(context).khataDao()
            dao.softDeleteParty(oldId)
            dao.purgeParty(oldId)
            dropMade(made)
        }
        Unit
    }

    private fun liveBook(): File = context.getDatabasePath(com.innovation313.roshankhata.data.Businesses.active(context).file)

    private fun keptPaths(): Set<String> = Snapshots.list(context).filter { it.beforeRestore }.map { it.file.path }.toSet()

    private fun names(file: File, like: String): Set<String> =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT name FROM parties WHERE name LIKE ?", arrayOf("$like%")).use { c ->
                val out = HashSet<String>()
                while (c.moveToNext()) out += c.getString(0)
                out
            }
        }

    private fun quickCheck(file: File): String =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("PRAGMA quick_check", null).use { c -> if (c.moveToFirst()) c.getString(0) else "" }
        }

    private fun dropNamed(like: String) {
        KhataDatabase.get(context).openHelper.writableDatabase.execSQL("DELETE FROM parties WHERE name LIKE ?", arrayOf<Any?>("$like%"))
    }

    private fun dropMade(made: List<File>) {
        for (f in made) for (side in listOf("", "-wal", "-journal", "-shm")) File(f.path + side).delete()
    }

    /**
     * The screen's way in (C2): the main thread only starts the restore — it runs on the app's IO scope — and a second
     * start while one is shown is refused. The steps arrive in order and the end is kept until it is seen.
     */
    @Test
    fun aRestoreStartedFromTheScreenRunsOffTheMainThreadAndASecondIsRefused(): Unit = runBlocking {
        val made = mutableListOf<File>()
        try {
            assertTrue(Snapshots.keepNow(context))
            val chosen = Snapshots.list(context).first { it.beforeRestore }
            made += chosen.file
            val before = keptPaths()
            var first = false
            var second = true
            var took = Long.MAX_VALUE
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                val t0 = SystemClock.uptimeMillis()
                first = Snapshots.startRestore(context, chosen)
                second = Snapshots.startRestore(context, chosen)
                took = SystemClock.uptimeMillis() - t0
            }
            assertTrue("started", first)
            assertFalse("a second start is refused", second)
            assertTrue("the main thread only starts it ($took ms)", took < 200)
            val end = SystemClock.uptimeMillis() + 60_000
            while (Snapshots.run.value?.result == null && SystemClock.uptimeMillis() < end) Thread.sleep(20)
            val run = Snapshots.run.value
            assertTrue("ended Ok: $run", run?.result is Snapshots.RestoreResult.Ok)
            assertEquals(listOf(Snapshots.Step.CHECKED, Snapshots.Step.KEPT, Snapshots.Step.REPLACED), run?.reached)
            Snapshots.runSeen()
            assertNull(Snapshots.run.value)
            made += Snapshots.list(context).filter { it.beforeRestore && it.file.path !in before }.map { it.file }
        } finally {
            Snapshots.runSeen()
            dropMade(made)
        }
        Unit
    }

    /**
     * Two restores at once (C2, the single-flight lock): while the first holds the restore lock a second is refused at
     * once (Failed, the book untouched by it), never run beside the first. The first ends Ok, the book passes
     * quick_check and is exactly the chosen copy, and one copy was kept.
     */
    @Test
    fun twoRestoresStartedTogetherOneRunsTheOtherIsRefused(): Unit = runBlocking {
        val tag = "Two restores " + System.nanoTime() + " "
        val made = mutableListOf<File>()
        try {
            KhataDatabase.get(context).khataDao().insertParty(Party(name = tag + "A"))
            assertTrue(Snapshots.keepNow(context))
            val a = Snapshots.list(context).first { it.beforeRestore }
            made += a.file
            Thread.sleep(1100) // a name of its own, to the second
            KhataDatabase.get(context).khataDao().insertParty(Party(name = tag + "B"))
            assertTrue(Snapshots.keepNow(context))
            val b = Snapshots.list(context).first { it.beforeRestore && it.file != a.file }
            made += b.file
            val before = keptPaths()

            val firstHolds = CountDownLatch(1)
            val secondTried = CountDownLatch(1)
            val firstResult = ConcurrentLinkedQueue<Snapshots.RestoreResult>()
            val first = Thread {
                firstResult += Snapshots.restore(context, a) { step ->
                    if (step == Snapshots.Step.CHECKED) { firstHolds.countDown(); secondTried.await(30, TimeUnit.SECONDS) }
                }
            }.apply { start() }
            assertTrue("the first restore started", firstHolds.await(30, TimeUnit.SECONDS))
            val second = Snapshots.restore(context, b)
            secondTried.countDown()
            first.join(60_000)
            assertTrue("the second is refused while the first runs: $second", second is Snapshots.RestoreResult.Failed)
            assertTrue("the first restored: $firstResult", firstResult.singleOrNull() is Snapshots.RestoreResult.Ok)
            val kept = Snapshots.list(context).filter { it.beforeRestore && it.file.path !in before }
            made += kept.map { it.file }
            assertEquals("one copy kept, by the first", 1, kept.size)
            KhataDatabase.get(context).openHelper.writableDatabase // the book opens
            val live = liveBook()
            assertEquals("the book is the first's copy", setOf(tag + "A"), names(live, tag))
            assertEquals("ok", quickCheck(live))
            assertFalse(File(live.path + ".restoring").exists())
        } finally {
            dropNamed(tag)
            dropMade(made)
        }
        Unit
    }

    /**
     * A writer saves one party after another through the app's own door (KhataDatabase.get each time) while a restore
     * runs, the book copied under its lock (C2). No save that returned is lost: on Ok each is in the copy kept (which
     * passes quick_check) or in the restored book, and every save that returned before the keep is in the kept copy;
     * on a refused restore each is in the book.
     */
    @Test
    fun everySaveThatReturnedIsKeptNoneIsLost(): Unit = runBlocking {
        val tag = "Writer " + System.nanoTime() + " "
        val made = mutableListOf<File>()
        try {
            assertTrue("kept", Snapshots.keepNow(context))
            val chosen = Snapshots.list(context).first { it.beforeRestore }
            made += chosen.file
            val before = keptPaths()

            val saved = ConcurrentLinkedQueue<Pair<String, Long>>()
            val stop = AtomicBoolean(false)
            val writer = Thread {
                var n = 0
                while (!stop.get()) {
                    val name = tag + n++
                    try {
                        runBlocking { KhataDatabase.get(context).khataDao().insertParty(Party(name = name)) }
                        saved += name to SystemClock.elapsedRealtimeNanos()
                    } catch (_: Throwable) {
                        // The book closed under this save: it did not return, so nothing was promised.
                    }
                }
            }.apply { start() }
            Thread.sleep(200)
            var keptAt = Long.MAX_VALUE
            val result = try {
                Snapshots.restore(context, chosen) { if (it == Snapshots.Step.KEPT) keptAt = SystemClock.elapsedRealtimeNanos() }
            } finally {
                Thread.sleep(100)
                stop.set(true)
                writer.join()
            }
            assertTrue("the writer saved before the restore", saved.isNotEmpty())
            val all = saved.map { it.first }.toSet()
            val book = names(liveBook(), tag)
            if (result is Snapshots.RestoreResult.Ok) {
                val kept = Snapshots.list(context).filter { it.beforeRestore && it.file.path !in before }
                assertEquals("one copy kept by the restore", 1, kept.size)
                made += kept[0].file
                assertEquals("ok", quickCheck(kept[0].file))
                val inKept = names(kept[0].file, tag)
                val beforeKeep = saved.filter { it.second < keptAt }.map { it.first }.toSet()
                assertTrue("every save before the keep is in the kept copy: missing ${beforeKeep - inKept}", inKept.containsAll(beforeKeep))
                assertTrue("no save is lost: missing ${all - inKept - book}", (inKept + book).containsAll(all))
            } else {
                assertEquals("a refused restore leaves the book with every save", all, book.intersect(all))
            }
        } finally {
            dropNamed(tag)
            dropMade(made)
        }
        Unit
    }

    /**
     * L2 (2 Dec 2026): a rollback journal beside the book goes with the book it belongs to — copied beside the kept copy
     * and moved aside, then dropped, by the swap — and never stays beside the restored book, where SQLite would roll it
     * into the new file. The journal here is 512 zero bytes: never hot (its first byte is 0), so nothing is rolled.
     */
    @Test
    fun aJournalBesideTheBookNeverMeetsTheRestoredBook(): Unit = runBlocking {
        val made = mutableListOf<File>()
        val live = liveBook()
        val journal = File(live.path + "-journal")
        try {
            assertTrue(Snapshots.keepNow(context))
            val chosen = Snapshots.list(context).first { it.beforeRestore }
            made += chosen.file
            val before = keptPaths()
            val result = Snapshots.restore(context, chosen) { step ->
                // After the check, before the book's lock: the journal is there when the book is kept and replaced.
                if (step == Snapshots.Step.CHECKED) journal.writeBytes(ByteArray(512))
            }
            assertTrue("restored", result is Snapshots.RestoreResult.Ok)
            assertFalse("no journal beside the restored book", journal.exists())
            assertFalse(File(journal.path + ".old").exists())
            val kept = Snapshots.list(context).filter { it.beforeRestore && it.file.path !in before }
            assertEquals(1, kept.size)
            made += kept[0].file
            assertEquals("the journal went with the kept copy", 512L, File(kept[0].file.path + "-journal").length())
            assertEquals("ok", quickCheck(kept[0].file))
            KhataDatabase.get(context).openHelper.writableDatabase // the restored book opens
            assertEquals("ok", quickCheck(live))
        } finally {
            KhataDatabase.whileClosed { if (journal.isFile && journal.length() == 512L) journal.delete() }
            dropMade(made)
        }
        Unit
    }
}
