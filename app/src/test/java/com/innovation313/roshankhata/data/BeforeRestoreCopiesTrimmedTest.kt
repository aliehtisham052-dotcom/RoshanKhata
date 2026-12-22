package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test

/** D-16 (22 Dec 2026): going back to a daily copy keeps three of the books it replaced, never one more each time. */
class BeforeRestoreCopiesTrimmedTest {
    private val snaps = AppSource.text("data/Snapshots.kt")

    @Test fun `a good restore trims, after the owner was told and only by a sound copy`() {
        assertTrue(AppSource.inOrder(AppSource.body(snaps, "fun startRestore("), "it.copy(result = result)", "trimAfterRestore()"))
        assertTrue(AppSource.body(snaps, "private fun trimAfterRestore()").contains("if (isHealthy(kept)) trimBeforeRestore(kept, prefix"))
    }

    @Test fun `one rule for both ways a copy is kept, and the copy just made always stays`() {
        val trim = AppSource.body(snaps, "private fun trimBeforeRestore(")
        assertTrue(trim.contains("f.name != kept.name") && trim.contains("?.drop(KEEP_BEFORE_RESTORE - 1)"))
        assertTrue(AppSource.body(snaps, "fun keepNow(").contains("if (healthy) trimBeforeRestore(target, prefix)"))
    }
}
