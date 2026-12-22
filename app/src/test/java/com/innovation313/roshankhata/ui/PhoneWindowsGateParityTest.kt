package com.innovation313.roshankhata.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * RK-033 (22 Dec 2026): a page the computer locks is locked on the phone by the same permission. On 25 Oct 2026 the register
 * was locked on the computer alone, and stayed open on the phone for two months. Both tables are read from the source, as
 * neither module sees the other.
 */
class PhoneWindowsGateParityTest {

    /** The computer's page, and the phone's screen or screens that show the same. */
    private val same = mapOf(
        "STAFF" to listOf("StaffActivity"),
        "SHOP" to listOf("BusinessSettingsActivity", "InvoiceSettingsActivity"),
        "DAILY" to listOf("BackupActivity", "SnapshotsActivity"),
        "DUPLICATES" to listOf("DuplicateCustomersActivity"),
        "SALES" to listOf("SalesReportActivity"),
        "INSIGHTS" to listOf("InsightsActivity", "LapsedActivity"),
        "CASHFLOW" to listOf("CashFlowActivity"),
        "ZAKAT" to listOf("ZakatActivity"),
        "REPORT" to listOf("LedgerReportActivity"),
        "REGISTER" to listOf("RegisterReportActivity"),
        "BUY_RATES" to listOf("SupplierRatesActivity"),
        "AUDIT" to listOf("AuditActivity"),
        "AGING" to listOf("AgingActivity")
    )

    /** Locked on the computer as a page; on the phone the action itself asks (Products > Stock value). */
    private val askedInside = setOf("INVENTORY")

    private fun read(rel: String): String =
        generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, rel) }.first { it.isFile }.readText()

    private fun uncommented(s: String) = s.lines().joinToString("\n") { it.substringBefore("//") }

    private val phone: Map<String, String> by lazy {
        val table = read("app/src/main/java/com/innovation313/roshankhata/ui/AccessUi.kt").substringAfter("private val SCREENS = mapOf(").substringBefore("\n    )")
        Regex(""""(\w+)" to Access\.Permission\.(\w+)""").findAll(table).associate { it.groupValues[1] to it.groupValues[2] }
    }

    private val computer: Map<String, String> by lazy {
        val body = uncommented(read("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/Gate.kt"))
            .substringAfter("fun Section.need(): Access.Permission? = when (this) {").substringBefore("else -> null")
        Regex("""((?:Section\.\w+[\s,]*)+)->\s*Access\.Permission\.(\w+)""").findAll(body).flatMap { m ->
            Regex("""Section\.(\w+)""").findAll(m.groupValues[1]).map { it.groupValues[1] to m.groupValues[2] }
        }.toMap()
    }

    @Test fun `every page the computer locks is locked by the same permission on the phone`() {
        assertTrue("Gate.kt was not read: $computer", computer.size >= 13)
        for ((section, permission) in computer - askedInside) {
            val screens = same[section]
            assertTrue("$section is locked on the computer: name its phone screen here", screens != null)
            for (s in screens!!) assertEquals("$section and $s", permission, phone[s])
        }
        assertEquals("no longer locked on the computer", emptySet<String>(), same.keys - computer.keys)
    }
}
