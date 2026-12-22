package com.innovation313.roshankhata.data

import android.app.ApplicationExitInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * H5-07 (22 Dec 2026): a freeze or a system kill ran no crash handler and left no record. CrashLog.noteExits keeps the
 * ANR, native-crash and low-memory exits newer than the last one noted, as reason, time and importance only.
 * Invented times only.
 */
class ExitReasonNoteTest {
    private fun row(reason: Int, time: Long) = CrashLog.ExitRow(reason, time, 100)

    @Test
    fun onlyAFreezeANativeCrashAndALowMemoryKillAreNoted() {
        val rows = listOf(
            row(ApplicationExitInfo.REASON_ANR, 1_000), row(ApplicationExitInfo.REASON_CRASH_NATIVE, 2_000),
            row(ApplicationExitInfo.REASON_LOW_MEMORY, 3_000), row(ApplicationExitInfo.REASON_USER_REQUESTED, 4_000),
            row(ApplicationExitInfo.REASON_EXIT_SELF, 5_000), row(ApplicationExitInfo.REASON_CRASH, 6_000)
        )
        assertEquals(listOf(1_000L, 2_000L, 3_000L), CrashLog.toNote(rows, 0L).map { it.time })
    }

    @Test
    fun anExitAlreadyNotedIsNotNotedAgain() {
        val rows = listOf(row(ApplicationExitInfo.REASON_ANR, 1_000), row(ApplicationExitInfo.REASON_ANR, 9_000))
        assertEquals(listOf(9_000L), CrashLog.toNote(rows, 1_000L).map { it.time })
        assertTrue(CrashLog.toNote(rows, 9_000L).isEmpty())
    }

    @Test
    fun theNoteHoldsReasonTimeAndImportanceAndNothingElse() {
        val text = CrashLog.exitText(CrashLog.ExitRow(ApplicationExitInfo.REASON_ANR, 1_700_000_000_000L, 125))
        val lines = text.trim().lines()
        assertEquals(3, lines.size)
        assertEquals("Exit: ANR", lines[0])
        assertTrue(lines[1].startsWith("Time: 20"))
        assertEquals("Importance: 125", lines[2])
        assertFalse(text.contains("at com."))
    }
}
