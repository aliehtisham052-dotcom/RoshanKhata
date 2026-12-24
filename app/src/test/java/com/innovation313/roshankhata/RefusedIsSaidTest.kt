package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What was refused or only partly done is said, never silence or "failed" for what was written (23 Dec 2026, BC-3153 to BC-3156). */
class RefusedIsSaidTest {

    private val root: File = listOf(File("."), File("..")).first { File(it, "shared/src").isDirectory }
    private fun desk(name: String) = File(root, "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/$name").readText()
    private fun body(file: String, name: String) = PhoneSources.body(PhoneSources.kt(file), name)

    @Test fun `a cheque not put back and a picture not removed are said`() {
        assertTrue(body("ChequesActivity.kt", "reopen").contains("R.string.cheque_reopened else R.string.save_failed_not_saved"))
        assertTrue(body("ChequesActivity.kt", "removeChequePhoto").contains("R.string.photo_removed else R.string.save_failed_not_saved"))
    }

    @Test fun `a merge of some says how many, and moves only their pictures, on both`() {
        for (s in listOf(body("DuplicateCustomersActivity.kt", "runMerge"), desk("DuplicatesPane.kt"))) {
            assertTrue(s.contains("check(merged > 0)") || s.contains("check(n > 0)"))
            assertTrue(s.contains("duplicate_merge_some"))
            assertTrue(s.contains("?.isDeleted == true"))
        }
    }

    @Test fun `a reminder that opened nothing is not counted and the round goes on`() {
        val s = body("FollowUpActivity.kt", "showQueueStep")
        assertTrue(s.contains("sendReminder(p, notOpened = {") && s.indexOf("queueOpened--") in 0 until s.indexOf("R.string.followup_queue_skip"))
        assertTrue(body("FollowUpActivity.kt", "sendReminder").contains("notOpened() }"))
    }

    @Test fun `a picture whose form has closed is not the next cheque's`() {
        val s = body("ChequesActivity.kt", "keepPhoto")
        assertTrue(s.indexOf("formsClosed != closedBefore") in 0 until s.indexOf("pendingPhoto = path"))
        assertTrue(PhoneSources.kt("ChequesActivity.kt").contains("formsClosed++"))
    }

    @Test fun `a cheque's delete and its name are one write, on both`() {
        assertTrue(body("ChequesActivity.kt", "confirmDelete").contains("dao.deleteChequeAudited("))
        assertTrue(desk("ChequesPane.kt").contains("dao.deleteChequeAudited("))
    }

    /** The phone asks a cashier's PIN before a cheque is deleted, as the computer does. */
    @Test fun `deleting a cheque is behind the gate`() {
        assertTrue(body("ChequesActivity.kt", "showChequeActions").contains("AccessUi.edit(this, dao) { confirmDelete(cheque) }"))
    }
}
