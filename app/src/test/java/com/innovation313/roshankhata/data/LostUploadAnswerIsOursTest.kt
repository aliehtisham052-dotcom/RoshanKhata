package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** D-05 (22 Dec 2026): an upload whose answer was lost is this phone's own, told by what was being sent. */
class LostUploadAnswerIsOursTest {
    @Test fun `the same content as the pending upload is ours`() {
        assertTrue(DriveBackup.isOwnLostUpload("0cc175b9c0f1b6a831c399e269772661", "0CC175B9C0F1B6A831C399E269772661"))
    }

    @Test fun `anything else is not`() {
        assertFalse(DriveBackup.isOwnLostUpload("0cc175b9c0f1b6a831c399e269772661", "92eb5ffee6ae2fec3ad71c777531578f"))
        assertFalse("nothing was pending", DriveBackup.isOwnLostUpload(null, "92eb5ffee6ae2fec3ad71c777531578f"))
        assertFalse("nothing pending and nothing said", DriveBackup.isOwnLostUpload("", ""))
        assertFalse(DriveBackup.isOwnLostUpload("0cc175b9c0f1b6a831c399e269772661", null))
    }

    @Test fun `what is sent is noted before it goes, forgotten when it is answered, and a lost one is stood on at once`() {
        val backup = AppSource.body(AppSource.text("data/DriveBackup.kt"), "suspend fun backup(")
        assertTrue(AppSource.inOrder(backup, "if (lost) rememberSeen(", "if (!lost && writtenElsewhere(", "putString(key(businessId, KEY_PENDING_MD5)", ".create(metadata, content)", "remove(key(businessId, KEY_PENDING_MD5))"))
    }
}
