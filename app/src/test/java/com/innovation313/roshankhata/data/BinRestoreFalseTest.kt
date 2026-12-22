package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** P5-25 (22 Dec 2026): Restored is said only of what came back. */
class BinRestoreFalseTest {
    @Test fun `a customer or an entry that did not come back is told as gone`() {
        val restore = AppSource.body(AppSource.text("RecycleBinActivity.kt"), "private fun restore(item: BinItem)")
        assertTrue(restore.contains("else -> R.string.bin_restore_gone"))
        assertEquals("only a true answer has no reason", 1, Regex("-> null").findAll(restore).count())
    }
}
