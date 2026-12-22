package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** H4-01 (22 Dec 2026): nothing the Backup screen starts by itself comes up before its PIN. */
class BackupGateBeforeConnectTest {
    private val screen = AppSource.text("BackupActivity.kt")

    @Test fun `the introduction, the Google sign-in and the automatic-backup question wait for the gate`() {
        val create = AppSource.body(screen, "override fun onCreate(")
        assertTrue(AppSource.inOrder(create, "AccessUi.whenAllowed(this) {", "FeatureIntro.showOnce("))
        assertTrue(AppSource.inOrder(create.substring(create.indexOf("EXTRA_CONNECT, false)")), "afterIntro {", "AccessUi.whenAllowed(this) {", "connectDrive()"))
        val offer = AppSource.body(screen, "private fun offerAutoBackup()")
        assertTrue(offer.contains("AccessUi.whenAllowed(this) { offerAutoBackupNow() }"))
        assertFalse("the question itself is asked nowhere else", offer.contains("MaterialAlertDialogBuilder("))
        assertEquals(2, Regex("offerAutoBackupNow\\(\\)").findAll(screen).count())
    }
}
