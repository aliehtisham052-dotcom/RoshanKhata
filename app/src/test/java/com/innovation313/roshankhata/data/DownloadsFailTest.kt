package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** H2-20 (22 Dec 2026): a save to Downloads that fails leaves no hidden part behind. */
class DownloadsFailTest {
    @Test fun `the row made for the file is deleted in the catch`() {
        for (path in listOf("data/Downloads.kt", "data/Backup.kt")) {
            val s = AppSource.text(path)
            val made = Regex("resolver\\.insert\\(").findAll(s).count()
            assertTrue(made > 0)
            assertEquals(path, made, Regex("pending\\?\\.let \\{ runCatching \\{ context\\.contentResolver\\.delete\\(it, null, null\\) \\} \\}").findAll(s).count())
            assertEquals("a stream that did not open goes to the catch", made, Regex("throw java\\.io\\.IOException\\(\"no way to write the download\"\\)").findAll(s).count())
        }
    }

    @Test fun `the notice shows no file name on the lock screen`() {
        val done = AppSource.body(AppSource.text("data/Downloads.kt"), "private fun notifyDone(")
        assertTrue(done.contains("VISIBILITY_PRIVATE"))
        val face = done.substring(done.indexOf(".setPublicVersion("))
        assertFalse(face.substring(0, face.indexOf(".build()")).contains("setContentTitle(name)"))
    }
}
