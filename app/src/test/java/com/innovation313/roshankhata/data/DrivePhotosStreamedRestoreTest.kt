package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** D-04 (22 Dec 2026): what comes from Drive is written to a file as it arrives, never held whole in memory. */
class DrivePhotosStreamedRestoreTest {
    @Test fun `the restores and the helper's phone read from files`() {
        for (screen in listOf("BackupActivity.kt", "ViewerActivity.kt")) {
            val s = AppSource.text(screen)
            assertFalse("$screen reads the photos whole", s.contains("readImagesForBusiness("))
            assertFalse("$screen reads the book whole", s.contains("readForBusiness("))
            assertTrue(s.contains("DriveBackup.readImagesToFile("))
        }
        val download = AppSource.body(AppSource.text("data/DriveBackup.kt"), "private fun download(")
        assertTrue(download.contains("executeMediaAndDownloadTo(out)"))
        assertFalse(download.contains("ByteArrayOutputStream"))
        assertTrue("a phone out of memory leaves no half file", download.contains("catch (e: Throwable)"))
    }

    @Test fun `out of memory over the photos is photos failed, not a crash`() {
        assertTrue(AppSource.text("data/ViewerSync.kt").contains("catch (e: OutOfMemoryError)"))
        assertTrue("runCatching takes an Error too", AppSource.body(AppSource.text("BackupActivity.kt"), "private suspend fun unpackPhotos(").contains("runCatching {"))
    }
}
