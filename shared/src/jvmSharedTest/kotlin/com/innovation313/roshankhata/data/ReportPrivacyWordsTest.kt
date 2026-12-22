package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-177: the notice over a report names everything the report carries (ReportProblemActivity, ReportProblem.kt). */
class ReportPrivacyWordsTest {
    @Test
    fun `the notice names the crash record and no longer says only`() {
        val phone = StringsFiles.text("values", "report_privacy")
        assertTrue(phone, phone.contains("crash record") && phone.contains("live sync notes"))
        val pc = StringsFiles.text("values", "report_pc_privacy")
        assertTrue(pc, pc.contains("crash record") && pc.contains("Java"))
        for (s in listOf(phone, pc)) assertFalse(s, s.contains("Only the app version"))
        // Every language names the version, the model and the record: the sentence is as long as the others say it is.
        for (f in StringsFiles.folders) for (k in listOf("report_privacy", "report_pc_privacy")) {
            assertFalse("$f $k keeps the old 'only'", Regex("NEVER sent|sirf app|صرف ایپ|رڳو ايپ|صرف ايپ|فقط نسخه|Hanya versi|सिर्फ़ ऐप|শুধু অ্যাপের").containsMatchIn(StringsFiles.text(f, k)))
        }
    }
}
