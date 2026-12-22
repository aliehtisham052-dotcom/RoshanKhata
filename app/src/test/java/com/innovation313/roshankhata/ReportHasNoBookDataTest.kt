package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.ReportFacts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** H5-07: a problem report says the app's own state and nothing of the book. */
class ReportHasNoBookDataTest {

    @Test fun `the six lines, and no others`() {
        val lines = ReportFacts.text(46, 300L * 1024 * 1024, "ur-Latn", "AGRI", 0L, true).lines()
        assertEquals(listOf("Book format", "Free storage", "App language", "Shop type", "Last backup", "Live sync"),
            lines.map { it.substringBefore(':') })
        assertEquals("Free storage: 300 MB", lines[1])
        assertEquals("Last backup: never", lines[4])
        assertEquals("Live sync: on", lines[5])
    }

    @Test fun `a shop type in the owner's own words never goes`() {
        val text = ReportFacts.text(46, null, "en", "Kamran's shop 0300 1234567", 0L, null)
        assertFalse(text.contains("Kamran") || text.contains("0300"))
        assertTrue(text.contains("Shop type: OTHER") && text.contains("Live sync: not known"))
    }

    @Test fun `the report reads no row of the book and counts none`() {
        val src = BatchSource.code("data/ProblemReport.kt")
        for (never in listOf("khataDao", "COUNT(", "businessName", "otherTradeName", "phone(")) assertFalse(never, src.contains(never))
    }
}
