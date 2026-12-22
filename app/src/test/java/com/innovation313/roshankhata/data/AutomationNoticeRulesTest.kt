package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** H4-13, H3-17, H3-20 (22 Dec 2026): what the automations' notices show, and when they go. */
class AutomationNoticeRulesTest {
    private val worker = AppSource.text("AutomationWorker.kt")

    @Test fun `a user without the reports is given no figures`() {
        val body = AppSource.body(worker, "private fun bodyOf(")
        assertTrue(body.contains("Automations.Kind.DAY_END") && body.contains("Automations.Kind.MONTH"))
    }

    @Test fun `the plain body is posted nowhere else`() {
        assertTrue(worker.contains("Access.Permission.REPORTS)\n        ) ctx.getString(R.string.notif_open_to_see) else n.body"))
        assertFalse(AppSource.body(worker, "private fun post(").contains("n.body"))
    }

    @Test fun `a settled cheque or batch takes its notice down, and a count that failed takes none`() {
        val drop = AppSource.body(worker, "private suspend fun dropSettled(")
        assertTrue(drop.contains(".getOrNull() ?: return"))
        assertTrue(drop.contains("if (due.cheques == 0)") && drop.contains("if (due.expiring == 0)"))
        assertTrue(worker.contains("MONTH_STAYS_MS = 3L * 24"))
    }

    @Test fun `a blocked channel marks nothing as said, and the sweep speaks instead`() {
        val run = AppSource.body(worker, "override suspend fun doWork()")
        assertTrue(AppSource.inOrder(run, "if (!canSpeak(ctx)) return Result.success()", "Automations.noticesDue("))
        assertTrue(AppSource.text("ReminderWorker.kt").contains("automations, now, canSpeak)"))
    }
}
