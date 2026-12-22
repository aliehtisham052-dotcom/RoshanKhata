package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** H2-01, H2-02: the import says which column was the balance and shows the end of the file too. */
class ImportPreviewTest {

    @Test
    fun `the first six and the last three, none twice`() {
        assertEquals((1..6).toList() to listOf(18, 19, 20), previewEnds((1..20).toList()))
        assertEquals((1..6).toList() to listOf(7, 8), previewEnds((1..8).toList()))
        assertEquals(listOf(1, 2) to emptyList<Int>(), previewEnds(listOf(1, 2)))
    }

    @Test
    fun `the column and what was left out are said`() {
        val t = DeskSource.text("ImportCsv.kt")
        for (w in listOf("import_balance_from", "import_balance_sides", "import_total_rows", "import_twice", "import_in_bin", "import_suppliers", "import_last_rows", "import_ask_kind", "import_same_name"))
            assertTrue(w, t.contains("W.$w"))
        assertTrue("not brought in before customers or suppliers is answered", t.contains("(!asks || chosen != null)"))
        assertTrue("settled is not in debt's red", t.contains("Money.isZero(r.balance) -> c.ink"))
        assertTrue("an import undone (on the phone, then restored here) does not hold its own file back",
            DeskSource.of("Main.kt").contains("CsvImport.incoming(read.rows, known, dao.partiesHoldingImport())"))
    }
}
