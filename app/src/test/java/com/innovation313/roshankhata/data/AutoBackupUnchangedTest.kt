package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test

/** H7-14 (22 Dec 2026): a book that did not change since its last upload is not told that its backup is old. */
class AutoBackupUnchangedTest {
    @Test fun `the same content counts as backed up now`() {
        val run = AppSource.body(AppSource.text("data/DriveBackup.kt"), "private suspend fun autoOpenShop(")
        val same = run.substring(run.indexOf("if (textSame) {"), run.indexOf("val result = withContext("))
        assertTrue(same.contains("BackupReminder.recordBackupOf(context, businessId)"))
        val left = AppSource.body(AppSource.text("data/DriveBackup.kt"), "private suspend fun leftShop(")
        assertTrue(AppSource.inOrder(left, "if (signature == lastSignature(context, businessId)) {", "BackupReminder.recordBackupOf(", "return AutoResult.Skipped"))
    }
}
