package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-196: the helper's copy is sent open on purpose (BackupProtection.Way.HELPER_FILE), and both places say so. */
class HelperCopyWordsTest {
    @Test
    fun `the screen warns that the helper's file is not locked`() {
        assertFalse("still open by rule", BackupProtectionRule.helperLocked())
        val en = StringsFiles.text("values", "viewer_share_body")
        assertTrue(en, en.contains("This file is not locked") && en.contains("only to your helper"))
        assertTrue(StringsFiles.text("values", "backup_prot_explain").contains("the helper\\'s copy are not locked"))
        for (f in StringsFiles.folders) assertTrue(f, StringsFiles.text(f, "viewer_share_body").length > 120)
    }

    /** Read from the source: the rule itself lives in a file the plain harness does not compile. */
    private object BackupProtectionRule {
        fun helperLocked(): Boolean {
            val src = java.io.File(StringsFiles.root, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/BackupProtection.kt").readText()
            return !src.contains("HELPER_FILE(true, false)")
        }
    }
}
