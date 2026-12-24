package com.innovation313.roshankhata.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** R3a-01, 02, 03, 05, 17: shops brought back from Drive, and what is said of a backup. */
@RunWith(AndroidJUnit4::class)
class DriveRestoreOwnNumberTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val screen = AppSource.text("BackupActivity.kt")

    @After fun clear() {
        KhataDatabase.closeActive()
        for (p in listOf("businesses", "backup_reminder", "roshan_khata_prefs")) context.getSharedPreferences(p, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun `a shop brought in as new never takes the number of one still to come`() {
        Businesses.create(context, "Demo Feed")
        val seeds = Businesses.create(context, "Demo Seeds", above = 3L)
        assertTrue("number ${seeds.id}", seeds.id > 3L)
        assertEquals(3L, Businesses.ensure(context, 3L, "Demo Sprays").id)
        assertEquals(setOf("Demo Feed", "Demo Seeds", "Demo Sprays"), Businesses.list(context).mapNotNull { it.name }.toSet())
        val all = AppSource.body(screen, "private fun restoreAll(")
        assertTrue(AppSource.inOrder(all, "above = highest)", "if (!written.add(target.id))", "Snapshots.keepNow(app)", "replaced = true", "if (!replaced) made?.let", "Businesses.takeBack(app, shop, open)"))
    }

    @Test fun `a restore that failed leaves no empty shop, and never takes one with a book`() {
        val made = Businesses.create(context, "Demo Seeds")
        Businesses.switchTo(context, made.id)
        KhataDatabase.get(context).openHelper.writableDatabase
        Businesses.takeBack(context, made.id, back = 1L)
        assertEquals(1L, Businesses.active(context).id)
        assertEquals(listOf(1L), Businesses.list(context).map { it.id })

        val full = Businesses.create(context, "Demo Sprays")
        Businesses.switchTo(context, full.id)
        kotlinx.coroutines.runBlocking { KhataDatabase.get(context).khataDao().insertParty(Party(name = "Hina")) }
        Businesses.takeBack(context, full.id, back = 1L)
        assertTrue(Businesses.list(context).any { it.id == full.id })
    }

    @Test fun `of two files with one number the newest is offered`() {
        fun file(id: Long, at: Long) = DriveBackup.DriveBusiness(id, null, "f$at", at)
        assertEquals(listOf("f9", "f4"), DriveBackup.newestOfEach(listOf(file(1, 5), file(1, 9), file(2, 4))).map { it.backupFileId })
    }

    @Test fun `a file saved on the phone does not put the Drive backup off`() {
        BackupReminder.recordBackupOf(context, 1L)
        assertEquals("never sent to Drive", 0L, DriveBackup.sentAt(context, 1L))
        DriveBackup.rememberSeen(context, 1_000L, 1L)
        assertTrue("a phone from before this rule", DriveBackup.sentAt(context, 1L) > 0L)
        DriveBackup.recordSent(context, 1L)
        assertTrue(DriveBackup.sentAt(context, 1L) > 0L)
    }

    @Test fun `saved is said only when a copy was written, never backed up only when Drive said so`() {
        val now = AppSource.body(screen, "private fun createBackupNow()")
        assertTrue(AppSource.inOrder(now, "AppScope.async(", "Backup.saveToDownloads(", "Backup.writeInternalCopy(", "val saved = downloadPath != null || inside != null", "if (saved) BackupReminder", "if (shareFile == null) {", "motion.failed()"))
        val ui = AppSource.body(screen, "private fun refreshDriveUi()")
        assertTrue(AppSource.inOrder(ui, "R.string.drive_connected_plain", "DriveBackup.lastBackupTime(", "asked.isSuccess -> getString(R.string.drive_connected_never"))
        assertEquals("once, after Drive answered", 1, Regex("drive_connected_never").findAll(ui).count())
    }

    @Test fun `a picked file is read as the app's own copies are`() {
        val parse = AppSource.body(AppSource.text("data/Backup.kt"), "fun parse(context: Context, uri: Uri")
        assertTrue(AppSource.inOrder(parse, "openInputStream(uri)", "parseFile(own, passwords)", "parseStream("))
        assertTrue(AppSource.body(screen, "private fun setupSeal()").isNotEmpty() && screen.contains("R.id.switchSeal)) findViewById<View>(id).isSaveEnabled = false"))
    }
}
