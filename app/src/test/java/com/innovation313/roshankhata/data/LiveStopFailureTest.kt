package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test

/** P5-22, W4-08 (22 Dec 2026): live sync is shown as off only when the book says it is. */
class LiveStopFailureTest {
    private val screen = AppSource.text("BackupActivity.kt")

    @Test fun `stopping reads the book back`() {
        val stop = AppSource.body(screen, "private fun stopLive()")
        assertTrue(AppSource.inOrder(stop, "LiveSync.disable(sql)", "LiveSync.identity(sql) == null", "if (stopped) showLive(LiveRunner.Status.Off) else {", "R.string.save_failed_not_saved"))
    }

    @Test fun `what the other devices have not taken yet is said before it is let go`() {
        val ask = AppSource.body(screen, "private fun confirmLiveStop()")
        assertTrue(AppSource.inOrder(ask, "LiveSync.state(", "R.plurals.live_changes_waiting", "R.string.live_stop_confirm", "stopLive()"))
    }

    @Test fun `the relay switch shows what the book holds after the write`() {
        val relay = AppSource.body(screen, "private fun setRelay(")
        assertTrue(AppSource.inOrder(relay, "dao.setSetting(", "dao.settingValue(", "showRelay(now)", "if (now != on)"))
    }

    @Test fun `the seal switch and a device's removal say when they failed`() {
        assertTrue(AppSource.body(screen, "private fun setSealOff()").contains("R.string.save_failed_not_saved"))
        assertTrue(AppSource.body(AppSource.text("LiveDevicesActivity.kt"), "private fun confirmRemove(").contains("R.string.save_failed_not_saved"))
    }

    @Test fun `a book that could not be read is not shown as live sync off`() {
        val refresh = AppSource.body(AppSource.text("LiveDevicesActivity.kt"), "private fun refresh()")
        assertTrue(refresh.contains("if (read == null) { showFailed(); return@launch }"))
    }
}
