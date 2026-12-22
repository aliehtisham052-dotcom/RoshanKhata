package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** D-01 (22 Dec 2026): the book's own backup is on record before a single photo is sent; the photos go by a job of their own. */
class AutoBackupCutBetweenTextAndPhotosTest {
    private val drive = AppSource.text("data/DriveBackup.kt")

    @Test fun `the time, the signature and the count are written with the upload, whatever stops the run after it`() {
        val run = AppSource.body(drive, "private suspend fun autoOpenShop(")
        assertTrue(AppSource.inOrder(run, "withContext(kotlinx.coroutines.NonCancellable) {", "backup(context, account, file", "BackupReminder.recordBackupOf(", "rememberSignature(", "rememberCount(", "AutoBackup.photosNext(context)"))
        assertFalse("no photo is packed or sent in this run", run.contains("BackupImages.pack(") || run.contains("backupImages("))
    }

    @Test fun `the photos have their own unique job, kept while it runs, on a network that is not paid for`() {
        val next = AppSource.body(AppSource.text("data/AutoBackup.kt"), "fun photosNext(")
        assertTrue(next.contains("NetworkType.UNMETERED"))
        assertTrue(next.contains("enqueueUniqueWork(PHOTOS_WORK, ExistingWorkPolicy.KEEP"))
    }
}
