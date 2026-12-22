package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test

/** H7-08 (22 Dec 2026): an erase that could not take the heirs' copy or the customer pages off the internet says so first. */
class EraseSharingToldTest {
    @Test fun `the erase waits for the answer`() {
        val erase = AppSource.body(AppSource.text("BackupActivity.kt"), "private fun endSharingThenErase(")
        assertTrue(AppSource.inOrder(erase, "Businesses.endSharingEverywhere(", "if (left.isEmpty()) {", "R.string.erase_sharing_left", "R.string.try_again", "R.string.erase_all_button"))
    }

    @Test fun `what is left is told, not swallowed`() {
        val end = AppSource.body(AppSource.text("data/Businesses.kt"), "fun endSharing(context: Context, db: KhataDatabase): Boolean")
        assertTrue(end.contains("offPending()") && end.contains("CustomerLink.GONE"))
    }
}
