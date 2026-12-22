package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-196: "where is my data" names what leaves the device once the owner turns it on. */
class FaqDataWordsTest {
    @Test
    fun `the answer names Heir Access in every language`() {
        val en = StringsFiles.text("values", "faq_a_data")
        assertTrue(en, en.contains("live sync through the internet") && en.contains("a locked copy that we cannot read"))
        for (f in StringsFiles.folders) assertTrue(f, StringsFiles.text(f, "faq_a_data").contains(StringsFiles.text(f, "waris_title")))
    }

    @Test
    fun `about and the photo note name their switches`() {
        val about = StringsFiles.text("values", "about_privacy_body")
        assertTrue(about, about.contains("Only if you turn it on") && about.contains("khata link"))
        for (f in StringsFiles.folders) {
            assertTrue(f, StringsFiles.text(f, "photo_privacy_note").contains(StringsFiles.text(f, "business_profile")))
        }
    }
}
