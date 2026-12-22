package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** B-02 (22 Dec 2026): no backup takes the good one's place, or is called done, before it has been read back. */
class BackupReadBackTest {
    private val drive = AppSource.text("data/DriveBackup.kt")

    @Test fun `a refused copy is never uploaded`() {
        val backup = AppSource.body(drive, "suspend fun backup(")
        assertTrue(AppSource.inOrder(backup, "Backup.readsBack(file)", "BackupMarks.readBack(", "if (!good) return@withContext Result.failure(Unreadable())", "driveFor(context, accountName)", ".update(existingId"))
    }

    @Test fun `the file backup is read back before it is saved to Downloads`() {
        val now = AppSource.body(AppSource.text("BackupActivity.kt"), "private fun createBackupNow()")
        assertTrue(AppSource.inOrder(now, "Backup.readsBack(it)", "if (!readable) { p.delete(); return@let null }", "Backup.saveToDownloads("))
    }

    @Test fun `a file cut short does not read back`() {
        val file = File.createTempFile("rk-cut", ".txt")
        try {
            file.writeText("{\"format\": \"RoshanKhata\", \"entries\": [")
            assertFalse(Backup.readsBack(file))
        } finally { file.delete() }
    }
}
