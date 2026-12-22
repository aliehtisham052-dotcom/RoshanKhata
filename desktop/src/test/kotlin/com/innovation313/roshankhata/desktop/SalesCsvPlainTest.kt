package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The sales report's Excel file carries plain figures ([com.innovation313.roshankhata.screens.reportCells], whose own cells
 * the shared tests hold), and the page and the sheet the money words: "Rs 1,250" in a file added up to nought (22 Dec 2026).
 */
class SalesCsvPlainTest {

    @Test
    fun `the file is written from the plain cells and the sheet from the page's rows`() {
        val rel = "src/main/kotlin/com/innovation313/roshankhata/desktop/SalesReportPane.kt"
        val src = listOf(File(rel), File("desktop/$rel")).first { it.isFile }.readText()
        assertTrue(src.contains("val cells = r?.let { reportCells(it, view) }"))
        assertTrue(src.contains("cells?.let { exportCsv(it) }"))
        assertTrue(src.contains("val table = r?.let { reportRows(it, view) }"))
    }
}
