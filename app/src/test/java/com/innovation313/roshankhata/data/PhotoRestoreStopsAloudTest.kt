package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** H2-25 (22 Dec 2026): photos past the size limit stop the unpacking aloud, and no good picture is lost to a half one. */
class PhotoRestoreStopsAloudTest {
    @Test fun `the archive that is too large ends in StoppedEarly, its paths mended first`() {
        val zip = AppSource.body(AppSource.text("data/BackupImages.kt"), "private suspend fun restoreZip(")
        assertTrue(AppSource.inOrder(zip, "PhotoArchive.putInPlace(zin, target", "if (size == null) { stopped = true; break }", "remapBillPhotoPaths(context, dao)", "if (stopped) throw StoppedEarly(written)"))
        assertFalse("never straight over the old picture", zip.contains("FileOutputStream(target)"))
    }

    @Test fun `the restore says that photos are missing`() {
        assertTrue(AppSource.body(AppSource.text("BackupActivity.kt"), "private fun doRestore(").contains("unpackFailed -> getString(R.string.restore_photos_missing"))
    }
}
