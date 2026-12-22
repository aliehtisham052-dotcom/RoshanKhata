package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** Report a problem carries this week's crash, never one from months ago (22 Dec 2026, the audit, H5-11). */
class DeskCrashAgeTest {

    @Test
    fun `a crash older than a week is not sent`() {
        val home = Files.createTempDirectory("rk-crash").toFile()
        try {
            assertNull("nothing ever crashed", CrashLog.latest(home))
            CrashLog.write(home, "Save", IllegalStateException("disk full"))
            val now = System.currentTimeMillis()
            val day = 86_400_000L
            assertTrue(CrashLog.latest(home, now + 6 * day)!!.contains("Save"))
            assertNull(CrashLog.latest(home, now + 8 * day))
            assertNotNull("the log itself is kept", CrashLog.file(home).readText().takeIf { it.contains("Save") })
        } finally { home.deleteRecursively() }
    }
}
