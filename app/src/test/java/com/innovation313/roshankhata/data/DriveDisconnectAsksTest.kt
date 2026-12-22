package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test

/** P5-46 (22 Dec 2026): Google is disconnected only after a question. */
class DriveDisconnectAsksTest {
    @Test fun `one tap asks, the answer disconnects`() {
        val out = AppSource.body(AppSource.text("BackupActivity.kt"), "private fun driveSignOut()")
        assertTrue(AppSource.inOrder(out, "R.string.drive_disconnect_ask", "setNegativeButton(R.string.cancel, null)", "setPositiveButton(R.string.drive_sign_out) { _, _ -> DriveAuth.disconnect("))
    }
}
