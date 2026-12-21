package com.innovation313.roshankhata.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * 21 Dec 2026 review, M2 (BC-1572): the automatic Drive backup's "book shrank" guard skipped every nightly backup
 * without a word after the owner's own restore or purge. The rule is pure here; the phone's wiring cannot be
 * compiled in this module and is held by reading its sources (a scan proves the line is there, not that Android runs it).
 */
class BackupShrinkTest {

    @Test fun aRestoredSmallerBookIsHeldUntilTheCountIsReset() {
        // 2,400 entries uploaded; a restore of a 1,000-entry copy plus 150 new ones: 1,150 x 2 = 2,300 < 2,400.
        // (The review's own figures, 1,300 after a week, are 2,600 and NOT held: its example was off by 100s.)
        assertTrue(BackupShrink.tooFar(before = 2400, count = 1150))
        assertFalse(BackupShrink.tooFar(before = 2400, count = 1300))
        // After the owner's restore the remembered count is the book's own (DriveBackup.ownerShrank): not held.
        assertFalse(BackupShrink.tooFar(before = 1000, count = 1150))
        // Exactly half is not "below half"; a tiny book is never held.
        assertFalse(BackupShrink.tooFar(before = 2400, count = 1200))
        assertFalse(BackupShrink.tooFar(before = 9, count = 0))
        assertTrue(BackupShrink.tooFar(before = 10, count = 4))
        assertEquals(10, BackupShrink.MIN_COUNT_GUARD)
    }

    @Test fun theBellRowShowsUntilANewerBackup() {
        assertFalse("never held", BackupShrink.shows(shrankAt = 0L, lastBackupAt = 0L))
        assertTrue("held, no backup since", BackupShrink.shows(shrankAt = 2_000L, lastBackupAt = 1_000L))
        assertFalse("backed up since (Back up now)", BackupShrink.shows(shrankAt = 2_000L, lastBackupAt = 3_000L))
    }

    private val app: File? = generateSequence(File(".").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/java/com/innovation313/roshankhata") }.firstOrNull { it.isDirectory }

    private fun text(path: String): String {
        assumeTrue("the phone's sources are not beside this module", app != null)
        return File(app, path).readText().replace("\r\n", "\n")
    }

    private fun body(s: String, start: String, end: String): String {
        val a = s.indexOf(start); assertTrue("missing: $start", a >= 0)
        val b = s.indexOf(end, a + start.length); assertTrue("missing: $end", b > a)
        return s.substring(a, b)
    }

    @Test fun aHeldBackupLeavesABellNote() {
        val drive = text("data/DriveBackup.kt")
        val guard = body(drive, "private fun shrunkTooFar(", "fun rememberCount(")
        assertTrue(guard.contains("BackupShrink.tooFar(before, count)"))
        assertTrue("a skip for shrinking is said in the bell", guard.contains("AlertNotes.backupShrank(context, businessId)"))
        val owner = body(drive, "suspend fun ownerShrank(", "private fun driveFor(")
        assertTrue(owner.contains("rememberCount(context, businessId, dao.totalEntryCount())"))
        assertTrue(owner.contains("AlertNotes.clearShrank(context, businessId)"))
        val bell = text("data/HomeAlerts.kt")
        assertTrue(bell.contains("BackupShrink.shows(AlertNotes.backupShrankAt(context), last)"))
        assertTrue(bell.contains("R.string.na_backup_shrank"))
    }

    @Test fun everyOwnerShrinkResetsTheCount() {
        // Every confirmed restore of a backup goes through Backup.restore (one shop, several shops, a pairing).
        val restore = body(text("data/Backup.kt"), "suspend fun restore(context: Context", "suspend fun liveOn(")
        assertTrue(restore.indexOf("DriveBackup.ownerShrank(context, dao)") > restore.indexOf("BackupCodec.restoreLedger(dao, data, keepAccess)"))
        // A daily copy put back by the owner.
        val snaps = text("data/Snapshots.kt")
        val start = body(snaps, "fun startRestore(", "fun runSeen(")
        assertTrue(start.contains("if (result is RestoreResult.Ok) runCatching { DriveBackup.ownerShrank("))
        // ... but never the rebuild after corruption: that one stays held until the owner reads its notice (C3).
        val rebuild = body(snaps, "fun rebuildMissingBook(", "\n    }\n")
        assertFalse(rebuild.contains("ownerShrank"))
        // The bin: the 30-day sweep, Delete forever and Empty bin.
        val bin = text("RecycleBinActivity.kt")
        assertTrue(body(bin, "private fun purgeExpired()", "private fun binKindsDue(").contains("DriveBackup.ownerShrank("))
        assertTrue(body(bin, "private fun deleteForever(", "private fun confirmEmptyBin()").contains("DriveBackup.ownerShrank("))
        assertTrue(body(bin, "private fun emptyBin()", "withContext(Dispatchers.Main)").contains("DriveBackup.ownerShrank("))
    }
}
