package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test

/** H7-14 (22 Dec 2026): a book that did not change since its last upload is not told that its backup is old. */
class AutoBackupUnchangedTest {
    @Test fun `the same content counts as backed up now`() {
        val run = AppSource.body(AppSource.text("data/DriveBackup.kt"), "private suspend fun autoOpenShop(")
        val same = run.substring(run.indexOf("if (textSame && stands == true) {"), run.indexOf("val result = withContext("))
        assertTrue(same.contains("BackupReminder.recordBackupOf(context, businessId)"))
        val left = AppSource.body(AppSource.text("data/DriveBackup.kt"), "private suspend fun leftShop(")
        assertTrue(AppSource.inOrder(left, "standsOnDrive(context, account, businessId)", "if (stands) {", "BackupReminder.recordBackupOf(", "return AutoResult.Skipped"))
        assertTrue("Drive is asked first (BC-3018)", AppSource.inOrder(run, "standsOnDrive(context, account, businessId)", "if (textSame && stands == null)", "BackupReminder.recordBackupOf("))
        val auth = AppSource.body(AppSource.text("data/DriveAuth.kt"), "fun rememberAccount(")
        assertTrue(AppSource.inOrder(auth, "equals(email, ignoreCase = true)", "DriveBackup.accountChanged(context)", "putString(KEY_ACCOUNT, email)"))
    }
}
