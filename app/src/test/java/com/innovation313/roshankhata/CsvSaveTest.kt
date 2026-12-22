package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** A sales file saved over a longer one holds nothing of the old one, and a failed one does not stay (22 Dec 2026, H2-19). */
class CsvSaveTest {
    private val sales = PhoneSource.kotlin("SalesReportActivity.kt")

    @Test fun `the file is emptied before it is written`() {
        val opened = Regex("openOutputStream\\(([^)]*)\\)").findAll(sales).map { it.groupValues[1] }.toList()
        assertTrue(opened.isNotEmpty() && opened.all { it.endsWith("\"wt\"") })
    }

    @Test fun `a file that failed half way is removed`() {
        assertTrue(PhoneSource.body(sales, "writeCsv").contains("DocumentsContract.deleteDocument(contentResolver, uri)"))
    }
}
