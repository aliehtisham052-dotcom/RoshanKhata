package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** H3-04 (22 Dec 2026): a "last backup" stamped by a clock that ran ahead counts as due, not as fresh until that day. */
class BackupLastInFutureTest {
    private val week = 7L * 24 * 60 * 60 * 1000

    @Test fun `a last time in the future is due`() {
        assertTrue(DeviceClock.elapsed(last = 2_000 * week, now = 1_000 * week) > week)
    }

    @Test fun `a past one is its age`() {
        assertEquals(5L, DeviceClock.elapsed(last = 10, now = 15))
        assertEquals(0L, DeviceClock.elapsed(last = 10, now = 10))
    }

    /** The phone's files are not compiled in this module: held by reading them. */
    @Test fun `the phone asks the one rule wherever it asks whether a backup is due`() {
        val app = generateSequence(File(".").absoluteFile) { it.parentFile }
            .map { File(it, "app/src/main/java/com/innovation313/roshankhata/data") }.firstOrNull { it.isDirectory }
        assumeTrue("the phone's sources are not beside this module", app != null)
        for (name in listOf("DriveBackup.kt", "BackupReminder.kt", "BackupAge.kt")) {
            val text = File(app, name).readText()
            assertTrue("$name asks DeviceClock.elapsed", text.contains("DeviceClock.elapsed("))
            assertTrue("$name subtracts the last backup from the clock itself", !Regex("""(now|currentTimeMillis\(\)) - last\b""").containsMatchIn(text))
        }
    }
}
