package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** P5-45 (22 Dec 2026): a bin of hundreds of rows asks each name once and redraws only what changed. */
class BinManyRowsTest {
    @Test fun `a name is asked for once a reading`() {
        val watch = AppSource.body(AppSource.text("RecycleBinActivity.kt"), "private fun observeBin()")
        assertEquals("only inside nameOf", 1, Regex("dao\\.getPartyName\\(").findAll(watch).count())
    }

    @Test fun `rows are told apart by kind and number`() {
        val same = com.innovation313.roshankhata.ui.BinAdapter.SAME
        val entry = com.innovation313.roshankhata.ui.BinItem.DeletedEntry(5, "Kamran", 700.0, true, "RK-000005", 1)
        val cheque = com.innovation313.roshankhata.ui.BinItem.DeletedCheque(5, "Kamran", 700.0, true, "123", 1)
        assertFalse(same.areItemsTheSame(entry, cheque))
        assertTrue(same.areItemsTheSame(entry, entry.copy(amount = 800.0)))
        assertFalse(same.areContentsTheSame(entry, entry.copy(amount = 800.0)))
    }

    @Test fun `the saved backups are listed off the main thread`() {
        assertTrue(AppSource.body(AppSource.text("BackupActivity.kt"), "private fun showRestoreOptions()").contains("withContext(Dispatchers.IO) { Backup.internalBackups(applicationContext)"))
    }
}
