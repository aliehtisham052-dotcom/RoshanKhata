package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.words.W
import org.junit.Assert.assertEquals
import org.junit.Test

/** RK-225: a failed backup is not headed "Backup saved". */
class BackupResultTitleTest {

    @Test
    fun `the title says what happened`() {
        assertEquals(W.backup_done_title, BackupSaid(true, "D:/x.txt").title)
        assertEquals(W.save_backup, BackupSaid(false, "The backup could not be created.").title)
    }
}
