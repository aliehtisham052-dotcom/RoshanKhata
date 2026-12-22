package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test

/** P5-24 (22 Dec 2026): a shop that came back without its photos is named. */
class RestoreAllPhotosNoteTest {
    @Test fun `the end names the shops whose photos did not come`() {
        val all = AppSource.body(AppSource.text("BackupActivity.kt"), "private fun restoreAll(")
        assertTrue(AppSource.inOrder(all, "val missing = photos.isFailure ||", "if (missing) noPhotos += p.label", "R.string.restore_photos_missing, noPhotos"))
    }
}
