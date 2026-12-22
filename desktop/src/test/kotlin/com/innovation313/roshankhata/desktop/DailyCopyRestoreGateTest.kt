package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.BackupCodec
import com.innovation313.roshankhata.data.RestoreCheck
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Restore stands off until the copy is read, its loss counted and, when something goes, ticked (22 Dec 2026, the audit). */
class DailyCopyRestoreGateTest {

    private val ready = CopyRead.Ready(BackupCodec.ParsedBackup(parties = emptyList(), entries = emptyList(), cheques = emptyList(), cash = emptyList()))
    private val refused = CopyRead.Refused(BackupCodec.ImportResult.Failed(BackupCodec.ImportResult.Why.LOCKED))

    @Test
    fun `a copy still being read, or not read, is never restored`() {
        for (agreed in listOf(false, true)) {
            assertFalse(mayRestore(CopyRead.Reading, RestoreCheck.UNKNOWN, agreed))
            assertFalse(mayRestore(refused, RestoreCheck.UNKNOWN, agreed))
        }
    }

    @Test
    fun `a read one waits for its loss and the tick`() {
        assertFalse("the loss is not counted yet", mayRestore(ready, null, true))
        assertFalse(mayRestore(ready, RestoreCheck.UNKNOWN, false))
        assertTrue(mayRestore(ready, RestoreCheck.UNKNOWN, true))
    }
}
