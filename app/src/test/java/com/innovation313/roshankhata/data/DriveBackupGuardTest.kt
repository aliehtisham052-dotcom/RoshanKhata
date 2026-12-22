package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test

/** P5-23 (22 Dec 2026): Back up to Drive now runs once at a time and a full phone does not close the app. */
class DriveBackupGuardTest {
    private val screen = AppSource.text("BackupActivity.kt")

    @Test fun `a second tap does nothing, a failure is said, and the button comes back`() {
        val tap = AppSource.body(screen, "private fun driveBackup(")
        assertTrue(AppSource.inOrder(tap, "if (drivingBackup) return", "drivingBackup = true", "driveBackupNow(name, replaceOtherPhone)", "sayDriveFailed(e)", "} finally {", "drivingBackup = false"))
    }

    @Test fun `the backup is on record before its photos`() {
        val now = AppSource.body(screen, "private suspend fun driveBackupNow(")
        assertTrue(AppSource.inOrder(now, "BackupReminder.recordBackupOf(this, shop)", "DriveBackup.sendPhotos("))
    }
}
