package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-295 (X2a-21, X2b-28): a translated card says its months in its own language. */
class LocalMonthNamesTest {
    @Test
    fun `no English month in a translated card`() {
        val months = Regex("(?<![A-Za-z])(January|February|March|April|May|June|July|August|October|December)(?![A-Za-z])")
        val left = (StringsFiles.folders - "values" - "values-b+ur+Latn" - "values-in").flatMap { f ->
            StringsFiles.all(f).filterKeys { it.startsWith("hudhud_kn_") }.filterValues { months.containsMatchIn(it) }.keys.map { "$f $it" }
        }
        assertEquals(emptyList<String>(), left)
        assertTrue(StringsFiles.text("values-in", "hudhud_kn_k610_ex").contains("15 Juni"))
        assertTrue(StringsFiles.text("values-hi", "hudhud_kn_k610_ex").contains("15 जून"))
    }
}
