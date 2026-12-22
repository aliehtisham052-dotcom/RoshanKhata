package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** H3-19 (22 Dec 2026): a backup notice carries its shop. */
class BackupNoticeShopTest {
    @Test fun `each notice about the open shop's backup opens that shop and names it when there are several`() {
        val worker = AppSource.text("ReminderWorker.kt")
        val job = worker.substring(worker.indexOf("class DailyBackupWorker"))
        assertEquals(2, Regex("business = businessId").findAll(job).count())
        assertEquals(2, Regex("ReminderWorker\\.ofShop\\(ctx, businessId, ").findAll(job).count())
        assertTrue(AppSource.body(worker, "internal suspend fun nudge(").contains("business = openId"))
    }
}
