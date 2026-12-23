package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-293 and RK-295: the dismiss button is not the act's word, and help names the real screen and button. */
class StringsQuoteRealButtonsTest {
    @Test
    fun `the way out of a void is not the word void`() {
        for (f in listOf("values", "values-b+ur+Latn", "values-ur", "values-ar", "values-fa")) {
            val out = StringsFiles.text(f, "cancel").lowercase()
            for (act in listOf("pos_void", "pos_void_return")) {
                assertFalse("$f: '$out' stands inside '${StringsFiles.text(f, act)}'", StringsFiles.text(f, act).lowercase().contains(out))
            }
        }
    }

    @Test
    fun `the restore answer names the restore button`() {
        for (f in listOf("values-b+ur+Latn", "values-ur", "values-fa", "values-sd")) {
            assertTrue(f, StringsFiles.text(f, "faq_a_restore").contains(StringsFiles.text(f, "drive_restore").removePrefix("\\u200F")))   // the unseen direction mark is no part of the label
        }
        for (f in listOf("values-b+ur+Latn", "values-ur", "values-sd")) for (k in listOf("faq_a_backup", "faq_a_restore")) {
            assertTrue("$f $k", StringsFiles.text(f, k).contains(StringsFiles.text(f, "backup_restore")))
        }
    }
}
