package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.ReportFacts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** H5-07: a problem report says the app's own state and nothing of the book. */
class ReportHasNoBookDataTest {

    @Test fun `the seven lines, and no others`() {
        val lines = ReportFacts.text(46, 300L * 1024 * 1024, "ur-Latn", "AGRI", 0L, true, 1_204).lines()
        assertEquals(listOf("Book format", "Free storage", "App language", "Shop type", "Last backup", "Live sync", "Entries"),
            lines.map { it.substringBefore(':') })
        assertEquals("Free storage: 300 MB", lines[1])
        assertEquals("Last backup: never", lines[4])
        assertEquals("Live sync: on", lines[5])
        assertEquals("Entries: 1204", lines[6])
    }

    @Test fun `a shop type in the owner's own words never goes`() {
        val text = ReportFacts.text(46, null, "en", "Kamran's shop 0300 1234567", 0L, null)
        assertFalse(text.contains("Kamran") || text.contains("0300"))
        assertTrue(text.contains("Shop type: OTHER") && text.contains("Live sync: not known"))
    }

    @Test fun `the report reads no row of the book, only how many entries it has`() {
        val src = BatchSource.code("data/ProblemReport.kt")
        assertEquals(1, Regex("khataDao\\(\\)").findAll(src).count())
        assertTrue(src.contains("khataDao().totalEntryCount()"))
        for (never in listOf("COUNT(", "businessName", "otherTradeName", "phone(")) assertFalse(never, src.contains(never))
    }
}
