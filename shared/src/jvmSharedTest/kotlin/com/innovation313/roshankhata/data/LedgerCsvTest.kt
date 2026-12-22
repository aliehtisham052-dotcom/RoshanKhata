package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The accountant's CSV, as Excel needs it, on both phone and computer. */
class LedgerCsvTest {

    private fun e(id: Long, name: String, amount: Double, given: Boolean, note: String?, at: Long) =
        EntryWithParty(id, 1, name, amount, given, note, "RK-$id", at)

    @Test
    fun `BOM, quoted cells, CRLF, oldest first, bare figures`() {
        val text = LedgerCsv.text(
            listOf(
                e(2, "Bilal", 500.5, false, "cash, \"part\"", 2_000_000_000_000),
                e(1, "علی", 1550.0, true, null, 1_000_000_000_000)
            ),
            LedgerCsvWords
        )
        assertTrue(text.startsWith("﻿\"date_label\",\"name\""))
        val lines = text.removePrefix("﻿").split("\r\n")
        assertEquals(4, lines.size) // header, two rows, and the empty after the last CRLF
        assertTrue(lines[1].contains("\"علی\",\"\",\"1550\",\"\",\"RK-1\",\"customer\",\"\",\"\""))
        assertTrue(lines[2].endsWith("\"Bilal\",\"cash, \"\"part\"\"\",\"\",\"500.50\",\"RK-2\",\"customer\",\"\",\"\""))
    }

    /** The owner, 22 Dec 2026 (H2-21): four more columns, at the end, so a sheet made for the old file keeps working. */
    @Test
    fun `entry number, whose account, how paid and the opening mark come last`() {
        val rows = listOf(
            e(3, "Kamran", 900.0, true, "x", 1_000).copy(entryKind = EntryKind.OPENING),
            e(4, "Nayab Seeds", 50.0, false, null, 2_000).copy(isCustomer = false, paymentMethod = PaymentMethod.CASH)
        )
        val lines = LedgerCsv.text(rows, LedgerCsvWords).removePrefix("﻿").split("\r\n").map { l -> l.split(",") }
        assertEquals(listOf("date_label", "name", "note_label", "i_gave", "i_got", "hudhud_l_entry_no", "customer / supplier", "hudhud_l_entry_paid", "pdf_stmt_opening"), lines[0].map { it.trim('"') })
        assertEquals(listOf("RK-3", "customer", "", "pdf_stmt_opening"), lines[1].takeLast(4).map { it.trim('"') })
        assertEquals(listOf("RK-4", "supplier", "payment_method_cash", ""), lines[2].takeLast(4).map { it.trim('"') })
    }
}

/** Each word is its own key. */
internal object LedgerCsvWords : com.innovation313.roshankhata.words.Words {
    override fun text(name: String, vararg args: Any): String = name
    override fun plural(name: String, count: Int, vararg args: Any): String = name
    override fun list(name: String): List<String> = emptyList()
}
