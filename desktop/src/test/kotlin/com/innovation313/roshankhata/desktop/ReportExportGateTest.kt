package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every report that leaves the book asks the export right and is written in Who did what, the sheet as the file (22 Dec 2026,
 * the audit: the register's, the dues' and the sales report's PDFs asked nothing).
 */
class ReportExportGateTest {

    private val pages = listOf("ReportPane.kt", "RegisterPane.kt", "AgingPane.kt", "SalesReportPane.kt")

    private fun source(name: String): String {
        val rel = "src/main/kotlin/com/innovation313/roshankhata/desktop/$name"
        return listOf(File(rel), File("desktop/$rel")).first { it.isFile }.readText().replace("\r\n", "\n")
    }

    @Test
    fun `each sheet is shown only from inside exportSheet`() {
        for (page in pages) {
            val src = source(page)
            val shows = Regex("""StatementPrint\.show\(""").findAll(src).map { it.range.first }.toList()
            assertTrue("$page prints a sheet", shows.isNotEmpty())
            for (at in shows) {
                val door = src.lastIndexOf("exportSheet(dao,", at)
                assertTrue("$page: a sheet shown with no gate", door >= 0 && !src.substring(door, at).contains("FluentButton("))
            }
        }
    }

    @Test
    fun `each file asks too and is written down`() {
        for (page in pages - "RegisterPane.kt") {
            val src = source(page)
            val export = src.substring(src.indexOf("fun exportCsv("))
            assertTrue(page, export.substringBefore("\n    }\n").contains("Permission.EXPORT"))
            assertEquals("$page: one audit row", 1, Regex("""AuditAction\.EXPORT""").findAll(src).count())
        }
    }
}
