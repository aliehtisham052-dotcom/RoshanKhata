package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-178 and RK-296: a backup file is locked by default, so the help says both cases; the old Drive note says "older". */
class BackupExplainWordsTest {
    @Test
    fun `the help says what a locked file needs`() {
        val en = StringsFiles.text("values", "backup_explain")
        assertTrue(en, en.contains("If the file is not locked") && en.contains("it needs that password and Roshan Khata"))
        assertFalse(en, en.contains("Even years from now"))
        for (f in StringsFiles.folders) assertEquals("$f has its three parts", 3, StringsFiles.text(f, "backup_explain").split("\\n\\n").size)
    }

    @Test
    fun `an old locked Drive backup is called old, and More is in the reader's language`() {
        assertTrue(StringsFiles.text("values", "viewer_drive_locked").startsWith("This older Drive backup is locked"))
        for (f in StringsFiles.folders - "values") {
            val s = StringsFiles.text(f, "viewer_drive_locked")
            assertFalse("$f: $s", s.contains("More"))
            assertTrue("$f: $s", s.contains(StringsFiles.text(f, "more_title")))
        }
    }
}
