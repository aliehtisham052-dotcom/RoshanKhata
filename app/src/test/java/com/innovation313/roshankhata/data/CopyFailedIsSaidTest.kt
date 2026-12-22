package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** D-10 (22 Dec 2026): a daily copy that could not be made is noted for the bell, with why, and forgotten with the next good one. */
class CopyFailedIsSaidTest {
    private val today = AppSource.body(AppSource.text("data/Snapshots.kt"), "fun maybeToday(")

    @Test fun `a copy not written is noted with its reason, a good one clears it`() {
        assertTrue(AppSource.inOrder(today, "if (!copyWhole(database, source, target)) {", "BackupMarks.copyFailed(context, business.id, whyNoCopy(source, dir))", "return", "BackupMarks.copyMade(context, business.id)"))
        assertTrue("one that throws is noted too", today.contains("if (!made) runCatching { BackupMarks.copyFailed(context, business.id, BackupMarks.WHY_OTHER) }"))
    }

    @Test fun `today's copy is not dropped by the rotation`() {
        assertTrue(today.contains("DeviceClock.copiesToDrop("))
        assertTrue("a book that shrank keeps more, as before", today.contains("if (shrunk) KEEP_SHRUNK else KEEP"))
    }

    @Test fun `the reasons are the names of sentences`() {
        assertEquals("copy_failed_space", BackupMarks.WHY_SPACE)
        assertEquals("copy_failed_other", BackupMarks.WHY_OTHER)
    }
}
