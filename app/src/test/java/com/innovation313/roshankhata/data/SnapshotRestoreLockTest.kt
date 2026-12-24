package com.innovation313.roshankhata.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * The daily-copy restore after the ANR audit of 2 Dec 2026 (C2), in its final, minimal form: the book is copied and
 * replaced with its lock held, exactly as before (a design that moved the copies out of the lock was dropped the same
 * day after two reviews found ways for it to lose a write), and only these were added on top:
 *
 * - the restore never runs on the main thread: the screen starts it on AppScope's IO and shows its steps;
 * - one restore at a time: a second one while the first holds the lock is refused, never run beside it;
 * - every copy is written out to the disk (fsync) before it takes a name the restore relies on, and each folder after
 *   its rename;
 * - a rollback journal ("-journal") beside the book is moved, copied and cleared exactly as its write-ahead log is (L2):
 *   a stale hot journal never meets the NEW book;
 * - no open of the book or a copy in the restore lets Android's default handler delete a file it finds corrupt.
 *
 * Mostly a SOURCE check (the lock, the main thread and SQLite cannot be watched on the JVM; SnapshotsOnDeviceTest runs
 * the restore itself on the emulator). The "-journal" rules of [SnapshotSwap] run here on plain files.
 */
class SnapshotRestoreLockTest {
    private val root: File = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }

    private fun source(name: String) = File(root, "com/innovation313/roshankhata/$name").readText().replace("\r\n", "\n")

    private val snapshots = source("data/Snapshots.kt")
    private val swapSource = source("data/SnapshotSwap.kt")
    private val holder = source("data/KhataDatabaseAndroid.kt")
    private val screen = source("SnapshotsActivity.kt")

    /** A member function's text, from its declaration to the closing brace at the object's member indent. */
    private fun body(text: String, declaration: String): String {
        val start = text.indexOf(declaration)
        assertTrue("no $declaration", start >= 0)
        val end = text.indexOf("\n    }\n", start)
        assertTrue("$declaration has no end", end > start)
        return text.substring(start, end)
    }

    private fun at(text: String, what: String): Int = text.indexOf(what).also { assertTrue("no $what", it >= 0) }

    // ---- off the main thread ----------------------------------------------------------------------------------

    @Test fun `the screen never runs the restore itself, it starts it on AppScope's IO`() {
        assertFalse("the restore is not the screen's own job", screen.contains("Snapshots.restore("))
        assertTrue(screen.contains("Snapshots.startRestore(this, snapshot)"))
        val start = body(snapshots, "fun startRestore(")
        val launch = at(start, "AppScope.launch(kotlinx.coroutines.Dispatchers.IO)")
        assertTrue("the restore runs inside the IO launch", at(start, "restore(app, snapshot)") > launch)
        // The restored book is opened once there, off the main thread, before any screen asks for it.
        assertTrue(at(start, "KhataDatabase.get(app).openHelper.writableDatabase") > launch)
    }

    @Test fun `the screen shows the steps dialog, follows the process-level run and takes no row tap meanwhile`() {
        assertTrue(screen.contains("RestoreSteps.show("))
        assertTrue("a turned or reopened screen shows the same run", screen.contains("Snapshots.run.collect"))
        assertTrue(screen.contains("if (!Snapshots.restoring && Snapshots.run.value == null) confirm(s)"))
        assertTrue(screen.contains("if (Snapshots.restoring || Snapshots.run.value != null) return"))
        // The words that name the steps, how a failed one reads (BC-2879), and the end.
        val strings = File(root.parentFile, "res/values/strings.xml").readText()
        for (key in listOf("snapshot_restoring", "restore_step_checked", "restore_step_kept", "restore_step_kept_why",
            "restore_step_replaced", "restore_step_checked_failed", "restore_step_kept_failed", "restore_step_replaced_failed", "restore_not_done", "snapshot_restore_failed", "snapshot_restored_title",
            "snapshot_restored_body", "snapshot_unhealthy_title", "snapshot_unhealthy_body")) {
            assertTrue("R.string.$key is used", screen.contains("R.string.$key"))
            assertTrue("$key exists", strings.contains("name=\"$key\""))
        }
    }

    @Test fun `anything thrown by the restore, an Error included, ends it as Failed and is written down`() {
        val start = body(snapshots, "fun startRestore(")
        val caught = start.substringAfter("} catch (e: Throwable) {").substringBefore("\n            }")
        assertTrue(caught.contains("CrashLog.record(app, e)"))
        assertTrue(caught.contains("RestoreResult.Failed"))
        // The screen crosses the running step and says the existing not-done words for every result but Ok/unhealthy.
        val end = screen.substringAfter("else -> {")
        assertTrue(end.contains("shown.failRunning()"))
        assertTrue(end.contains("R.string.restore_not_done"))
    }

    // ---- one at a time ------------------------------------------------------------------------------------------

    @Test fun `a second restore while one holds the lock is refused, never run beside it`() {
        val restore = body(snapshots, "fun restore(context: Context, snapshot: Snapshot")
        val tryLock = at(restore, "if (!restoreLock.tryLock()) return RestoreResult.Failed")
        val work = at(restore, "restoreAlone(context, snapshot, onStep)")
        assertTrue("the lock is tried before any work", tryLock < work)
        assertTrue("let go on every way out", restore.substringAfter("} finally {").contains("restoreLock.unlock()"))
        assertFalse("never waits behind another restore", restore.contains("restoreLock.lock()"))
        val start = body(snapshots, "fun startRestore(")
        assertTrue("one run shown at a time", start.contains("if (runState.value != null) return false"))
    }

    // ---- the swap as at a0e50b3, under the book's lock ----------------------------------------------------------

    @Test fun `under the lock the book is kept, its keys read, the copy folded, then the ordered swap`() {
        val work = body(snapshots, "private fun restoreAlone(")
        val checked = at(work, "onStep(Step.CHECKED)")
        assertTrue("the chosen copy is checked before the book is touched", at(work, "isHealthy(snapshot.file)") < checked)
        assertTrue(at(work, "swapIn(context, live,") > at(work, "KhataDatabase.whileClosed {") && at(work, "KhataDatabase.whileClosed {") > checked)
        val under = body(snapshots, "private fun swapIn(")
        val keep = at(under, "live.inputStream().use { i -> keepTmp.outputStream()")
        val kept = at(under, "onStep(Step.KEPT)")
        val access = at(under, "readAccess(live)")
        val fold = at(under, "foldedCopy(snapshot.file, tmp)")
        val swap = at(under, "SnapshotSwap.swap(live, tmp)")
        val keys = at(under, "keepAccess(live, here)")
        assertTrue("keep -> keys -> fold -> swap -> keys back", keep < kept && kept < access && access < fold && fold < swap && swap < keys)
        // The abandoned keep-by-move design is gone everywhere.
        for (gone in listOf("waitClosed", "keepAndSwap", "recoverKept", "KEPT_MARK", "keepByMove", "sweepNext", "restoring-next", "fun probe(")) {
            assertFalse("$gone in Snapshots.kt", snapshots.contains(gone))
            assertFalse("$gone in SnapshotSwap.kt", swapSource.contains(gone))
            assertFalse("$gone in KhataDatabaseAndroid.kt", holder.contains(gone))
        }
        val check = File(root.absoluteFile.parentFile.parentFile.parentFile.parentFile, "scripts/check_main_thread.py")
        if (check.isFile) assertFalse("no sleep allowance left for a wait that is gone", check.readText().contains("SnapshotSwap.kt"))
    }

    // ---- durability -------------------------------------------------------------------------------------------

    @Test fun `every copy is synced before its rename and each folder after it`() {
        assertTrue(body(swapSource, "fun syncFile(").contains("FileOutputStream(f, true).use { it.fd.sync() }"))
        assertTrue("never creates a missing file", body(swapSource, "fun syncFile(").contains("if (!f.isFile) return"))
        val dirSync = body(snapshots, "private fun syncDir(")
        assertTrue(dirSync.contains("android.system.Os.open(dir.path, android.system.OsConstants.O_RDONLY, 0)"))
        assertTrue(dirSync.contains("android.system.Os.fsync(fd)"))
        assertTrue(dirSync.contains("android.system.Os.close(fd)"))
        assertTrue("never throws", dirSync.contains("runCatching"))

        val fold = body(snapshots, "private fun foldedCopy(")
        assertTrue("the folded copy is synced before it is handed on", at(fold, "SnapshotSwap.syncFile(tmp)") < fold.lastIndexOf("true"))

        val under = body(snapshots, "private fun swapIn(")
        val logSync = at(under, "SnapshotSwap.syncFile(to)")
        val keepSync = at(under, "SnapshotSwap.syncFile(keepTmp)")
        val keepName = at(under, "keepTmp.renameTo(keep)")
        val keepDir = at(under, "syncDir(dir)")
        assertTrue("the kept copy's logs and file are written out before it takes its name", logSync < keepName && keepSync < keepName)
        assertTrue("the kept name is on the disk before the book is replaced", keepName < keepDir && keepDir < at(under, "SnapshotSwap.swap(live, tmp)"))

        val work = body(snapshots, "private fun restoreAlone(")
        val outside = at(work, "syncDir(live.parentFile)")
        assertTrue("the last rename is made durable after the lock is let go", outside > at(work, "KhataDatabase.whileClosed {"))
        assertTrue("before the screen is told it is replaced", outside < at(work, "onStep(Step.REPLACED)"))

        val rebuild = body(snapshots, "fun rebuildMissingBook(")
        assertTrue(at(rebuild, "syncDir(live.parentFile)") > at(rebuild, "tmp.renameTo(live)"))
    }

    // ---- the rollback journal (L2) ---------------------------------------------------------------------------

    @Test fun `the journal is handled wherever the log is`() {
        assertEquals(listOf("-wal", "-journal"), SnapshotSwap.LOGS)
        val fold = body(snapshots, "private fun foldedCopy(")
        assertTrue("an earlier run's journal is cleared beside the copy", fold.contains("for (side in SnapshotSwap.LOGS + \"-shm\") File(tmp.path + side).delete()"))
        assertTrue("the copy's own journal comes with it", fold.contains("for (side in SnapshotSwap.LOGS) {"))
        val under = body(snapshots, "private fun swapIn(")
        assertTrue("the kept copy takes the book's journal too", under.contains("SnapshotSwap.LOGS.map { File(live.path + it) to File(keep.path + it) }"))
        val rebuild = body(snapshots, "fun rebuildMissingBook(")
        assertTrue(rebuild.contains("for (side in SnapshotSwap.LOGS + \"-shm\") File(live.parentFile, live.name + side).delete()"))
    }

    // ---- no open deletes a file --------------------------------------------------------------------------------

    @Test fun `no open in the restore can let Android delete a file it finds corrupt`() {
        assertTrue(snapshots.contains("private val KEEP_ON_ERROR = android.database.DatabaseErrorHandler { }"))
        for (fn in listOf("private fun readAccess(", "private fun keepAccess(", "private fun foldedCopy(", "private fun userVersionOf(", "private fun isHealthy(")) {
            val text = body(snapshots, fn)
            val opens = Regex("openDatabase\\(").findAll(text).count()
            val kept = Regex("KEEP_ON_ERROR").findAll(text).count()
            assertTrue("$fn opens a file", opens > 0)
            assertEquals("$fn: every open has the do-nothing handler", opens, kept)
        }
    }

    // ---- SnapshotSwap's journal, on plain files ---------------------------------------------------------------

    private lateinit var dir: File
    private lateinit var live: File
    private lateinit var tmp: File
    private lateinit var wal: File
    private lateinit var journal: File

    @Before fun setUp() {
        dir = Files.createTempDirectory("rk-journal").toFile()
        live = File(dir, "khata.db").also { it.writeText("old book") }
        tmp = File(dir, "khata.db.restoring").also { it.writeText("copy") }
        wal = File(dir, "khata.db-wal")
        journal = File(dir, "khata.db-journal").also { it.writeText("old pages") }
    }

    @After fun tearDown() { dir.deleteRecursively() }

    @Test fun `a hot journal of the old book never meets the new book`() {
        var seen = false
        val ok = SnapshotSwap.swap(live, tmp) { from, to ->
            if (from == tmp) {
                assertFalse("no journal beside the book at the rename", journal.exists())
                assertEquals("kept aside until the rename", "old pages", File(journal.path + ".old").readText())
                seen = true
            }
            from.renameTo(to)
        }
        assertTrue(ok && seen)
        assertEquals("copy", live.readText())
        assertFalse(journal.exists())
        assertFalse(File(journal.path + ".old").exists())
    }

    @Test fun `a rename that fails or throws puts the journal and the log back`() {
        wal.writeText("old writes")
        assertFalse(SnapshotSwap.swap(live, tmp) { from, to -> if (from == tmp) false else from.renameTo(to) })
        assertEquals("old pages", journal.readText())
        assertEquals("old writes", wal.readText())
        assertEquals("old book", live.readText())
        try {
            SnapshotSwap.swap(live, tmp) { from, to -> if (from == tmp) throw java.io.IOException("disk") else from.renameTo(to) }
            org.junit.Assert.fail("the failure is not hidden")
        } catch (_: java.io.IOException) {}
        assertEquals("old pages", journal.readText())
        assertEquals("old writes", wal.readText())
        assertFalse(File(journal.path + ".old").exists())
        assertFalse(File(wal.path + ".old").exists())
    }

    @Test fun `a journal that cannot be moved aside leaves the book and its log alone`() {
        wal.writeText("old writes")
        assertFalse(SnapshotSwap.swap(live, tmp) { from, to -> if (from == journal) false else from.renameTo(to) })
        assertEquals("old book", live.readText())
        assertEquals("the log moved first is put back", "old writes", wal.readText())
        assertEquals("old pages", journal.readText())
        assertTrue(tmp.exists())
    }

    @Test fun `a run killed inside the swap gets its journal back, or drops it once replaced`() {
        journal.renameTo(File(journal.path + ".old"))
        SnapshotSwap.recover(live)
        assertEquals("the copy still waits: put back", "old pages", journal.readText())

        journal.renameTo(File(journal.path + ".old"))
        tmp.delete()
        live.writeText("copy")
        SnapshotSwap.recover(live)
        assertFalse("replaced: the old journal goes", File(journal.path + ".old").exists())
        assertFalse(journal.exists())
    }

    @Test fun `syncFile keeps a file's bytes and never makes a missing one`() {
        SnapshotSwap.syncFile(live)
        assertEquals("old book", live.readText())
        val missing = File(dir, "none.db")
        SnapshotSwap.syncFile(missing)
        assertFalse(missing.exists())
    }
}
