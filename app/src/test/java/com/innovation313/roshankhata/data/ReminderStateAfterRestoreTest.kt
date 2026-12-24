package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test

/** H4-18, H4-21 (22 Dec 2026): reminder steps kept by row number do not follow into another shop's book. */
class ReminderStateAfterRestoreTest {
    @Test fun `another book clears the open shop's steps, after the pictures were matched`() {
        val restore = AppSource.body(AppSource.text("data/Backup.kt"), "suspend fun restore(")
        assertTrue(restore.contains("if (!ImageReattach.after(context, dao, before)) forgetReminderSteps(context)"))
        val forget = AppSource.body(AppSource.text("data/Backup.kt"), "internal fun forgetReminderSteps(")
        for (name in listOf("reminder_ladder", "reminder_log", "send_log")) assertTrue(name, forget.contains("\"$name\""))
    }

    @Test fun `a phone that stops being a helper's keeps no trace of the copy`() {
        val mode = AppSource.text("data/ViewerMode.kt")
        assertTrue(AppSource.body(mode, "fun leave(").contains("forgetTraces(ctx)"))
        val forget = AppSource.body(mode, "internal fun forgetTraces(")
        for (name in listOf("reminder_ladder", "reminder_log", "send_log")) assertTrue(name, forget.contains("\"$name\""))
        assertTrue("the poster's and the rate list's keys", forget.contains("Businesses.forgetLeftovers(ctx, VIEWER_ID, VIEWER_FILE)"))
    }
}
