package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * BC-1310 and BC-1311 (15 Dec 2026, batch F2): a document's total is worked by one rule, [InvoiceMath], on every list and card, and a cancelled invoice is
 * counted nowhere a count or a total of invoices is shown. The readers held on their text; this file runs in the shared harness. The arithmetic is held
 * by InvoiceOneRuleDesktopTest (Invoice.kt is a Room entity file, so it runs in CI) and the real-database tests by AnswerFiguresInvoiceTest (Room, CI).
 */
class InvoiceOneRuleTest {

    // ------------------------------------------------------------------------------------- the readers, held on their text

    private fun file(rel: String): String {
        val f = generateSequence(File(".").absoluteFile) { it.parentFile }.map { File(it, rel) }.first { it.isFile }
        return f.readText().replace("\r\n", "\n")
    }

    private val data = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data"

    /** No second copy of the totals rule in SQL; every list reads the documents with their lines and makes the row by [InvoiceWithLines.summary]. */
    @Test fun `every list reads the one rule`() {
        val dao = file("$data/KhataDao.kt")
        for (copy in listOf("discountPercent, 0) / 100", "taxPercent, 0) / 100", "SUM(li.quantity * li.rate)", "AS grandTotal FROM")) {
            assertFalse("no SQL copy of the total: $copy", dao.contains(copy))
        }
        for (name in listOf("observeInvoices", "observeInvoicePage", "observeDocPage", "observeInvoicesFrom")) {
            val fn = Regex("""fun $name\(([^)]*)\): Flow<List<InvoiceSummary>> =\s*(\w+)\(""").find(dao) ?: error("$name is not a mapped reader")
            val reader = fn.groupValues[2]
            assertTrue("$name reads $reader with its lines", Regex("""fun $reader\([^)]*\): Flow<List<InvoiceWithLines>>""").containsMatchIn(dao))
            assertTrue("$name makes each row by summary()", dao.substring(fn.range.last, dao.indexOf('\n', fn.range.last)).contains("rows.map { it.summary() }"))
        }
        assertTrue(file("$data/Invoice.kt").contains("invoice.totals(live).grandTotal"))
        assertTrue("the phone's list", file("app/src/main/java/com/innovation313/roshankhata/InvoicesActivity.kt").contains("dao.observeDocPage(kind, limit)"))
        assertTrue("the computer's list", file("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/RecordsPanes.kt").contains("dao.observeDocPage(kind, invoiceLimit)"))
    }

    /** Every count and total of invoices made asks [InvoiceSummary.isInvoiceMade]; the Documents count leaves a cancelled document out. */
    @Test fun `every count of invoices leaves a cancelled one out`() {
        val dao = file("$data/KhataDao.kt")
        val count = Regex("""@Query\("([^"]*)"\)\s*fun observeDocCount""").find(dao)!!.groupValues[1]
        assertTrue(count, count.contains("status <> 'CANCELLED'"))
        val facts = file("$data/AnswerFacts.kt")
        val invoices = facts.substringAfter("Hudhud.Thing.INVOICES -> {").substringBefore("Hudhud.Thing.BILLS ->")
        assertTrue(invoices.contains("it.isInvoiceMade()"))
        assertTrue("the activity card", Regex("""observeInvoicesFrom\(from\)\.first\(\)\.count \{ it\.invoiceDate < to && it\.isInvoiceMade\(\) \}""").containsMatchIn(facts))
        assertTrue("the last-invoice card", facts.substringAfter("private suspend fun lastInvoice(").substringBefore("val twins").contains("it.isInvoiceMade()"))
        assertFalse("no reader of invoices made filters on the kind alone", facts.contains("it.kind == DocKind.INVOICE"))
        val page = file("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/RecordsPanes.kt")
        // The computer's month money reads the one shared rule (BC-1302 moved it there): invoices made, inside the month so far.
        assertTrue("the computer's month money", page.contains("InvoiceSummary.monthMoney(thisMonth)"))
        val invoiceKt = file("$data/Invoice.kt")
        assertTrue("monthMoney counts invoices made only", invoiceKt.substringAfter("fun monthMoney(").substringBefore("\n    }").contains("it.isInvoiceMade() && MonthWindow.inThisMonth("))
    }
}
