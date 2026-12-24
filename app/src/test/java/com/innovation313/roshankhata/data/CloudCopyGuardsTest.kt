package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** R3a-10, 14, 15, 16: what Drive holds is not replaced by less, by another shop, or by half a file. */
class CloudCopyGuardsTest {
    private val drive = AppSource.text("data/DriveBackup.kt")

    @Test fun `one picture never replaces four hundred`() {
        assertTrue(BackupShrink.photosTooFar(there = 400L * 90_000, here = 90_000))
        assertFalse("a few pictures there", BackupShrink.photosTooFar(there = 200_000, here = 0))
        assertFalse(BackupShrink.photosTooFar(there = 36_000_000, here = 20_000_000))
        assertTrue(drive.contains("BackupShrink.photosTooFar(there.getSize() ?: 0L, zip.length())"))
    }

    @Test fun `another shop under the same number keeps its file`() {
        assertTrue(BackupShrink.otherShop("Demo Seeds", "Demo Feed"))
        assertFalse(BackupShrink.otherShop("Demo  Seeds ", "demo seeds"))
        assertFalse("a name not said says nothing", BackupShrink.otherShop(null, "Demo Feed"))
        val up = AppSource.body(drive, "suspend fun backup(")
        assertTrue(AppSource.inOrder(up, "uploadLock.lock()", "BackupShrink.otherShop(", "KEY_NUMBER", "writtenElsewhere(", "uploadLock.unlock()"))
    }

    @Test fun `each export has a folder of its own`() {
        val out = AppSource.body(AppSource.text("data/Backup.kt"), "suspend fun exportToCache(")
        assertTrue(AppSource.inOrder(out, "OWN + java.util.UUID.randomUUID()", "exportToFile(context, dao, File(own,"))
    }
}
