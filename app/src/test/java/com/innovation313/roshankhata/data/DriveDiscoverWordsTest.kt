package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** P5-02 (22 Dec 2026): Drive not reached is never told as no backup found. */
class DriveDiscoverWordsTest {
    @Test fun `a failed look is said as one, with Try again, before the empty answer`() {
        val look = AppSource.body(AppSource.text("BackupActivity.kt"), "private fun driveDiscover()")
        assertTrue(AppSource.inOrder(look, "if (found == null) {", "R.string.drive_not_reached", "R.string.try_again) { _, _ -> driveDiscover() }", "if (found.isEmpty()) {", "R.string.drive_no_backup"))
        assertFalse(look.contains("isNullOrEmpty()"))
    }
}
