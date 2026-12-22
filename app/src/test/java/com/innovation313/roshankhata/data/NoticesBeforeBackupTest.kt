package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** D-06 (22 Dec 2026): the day's cheque, plan and expiry notices never wait for an upload. */
class NoticesBeforeBackupTest {
    @Test fun `the sweep gives its notices, then asks for the backup as a job of its own`() {
        val work = AppSource.body(AppSource.text("ReminderWorker.kt"), "override suspend fun doWork()")
        assertTrue(AppSource.inOrder(work, "sweep(ctx, dao, businessId)", "} finally {", "AutoBackup.daily(ctx)"))
        assertFalse("no upload inside the sweep", work.contains("autoBackupIfDue("))
    }

    @Test fun `the daily backup is one job, kept, with a network`() {
        val daily = AppSource.body(AppSource.text("data/AutoBackup.kt"), "fun daily(")
        assertTrue(daily.contains("DailyBackupWorker") && daily.contains("ExistingWorkPolicy.KEEP") && daily.contains("NetworkType.CONNECTED"))
    }
}
