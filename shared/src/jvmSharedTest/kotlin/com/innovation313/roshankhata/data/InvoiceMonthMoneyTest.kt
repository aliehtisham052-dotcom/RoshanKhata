// BC-1302 (D15-19, fixed 16 Dec 2026, engine batch E side): the computer's Documents page summed this month's invoice money from the month
// start with no upper bound, so an invoice post-dated into next month counted. Its money is now InvoiceSummary.monthMoney: the invoices made,
// dated in this month so far (MonthWindow). Plain Kotlin (the rows are list rows, no Room); the page over a real book is
// AnswerFiguresInsightsTest#theMonthIsTheMonthStartUpToNowOnThePageTheCardsAndTheDocumentsPage (CI).
package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class InvoiceMonthMoneyTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun at(y: Int, m: Int, d: Int, h: Int = 0, ms: Long = 0L): Long =
        Calendar.getInstance(utc).apply { clear(); set(y, m - 1, d, h, 0, 0) }.timeInMillis + ms

    private fun row(id: Long, at: Long, total: Double, kind: String = DocKind.INVOICE, status: String = DocStatus.OPEN) =
        InvoiceSummary(id, "INV-$id", "Invented Customer $id", at, 1, total, kind, status)

    /**
     * Invented, read on 10 March 2027 at noon: 1,200.50 on 4 March and 333.33 at the first moment of March are this month's; 800.00 dated
     * 25 March, 3,000.00 dated 5 April, a cancelled 999.99, a quotation of 450.00 and 444.44 at the last millisecond of February are not.
     * Expected (python): 1,533.83. Before the fix the page (no upper bound, cancelled already out) said 5,333.83.
     */
    @Test
    fun thisMonthsInvoiceMoneyIsTheInvoicesMadeUpToNow() {
        val now = at(2027, 3, 10, 12)
        val rows = listOf(
            row(1, at(2027, 3, 4, 10), 1_200.50),
            row(2, at(2027, 3, 25, 10), 800.0),
            row(3, at(2027, 4, 5, 10), 3_000.0),
            row(4, at(2027, 3, 9, 10), 999.99, status = DocStatus.CANCELLED),
            row(5, at(2027, 3, 9, 11), 450.0, kind = DocKind.QUOTATION),
            row(6, at(2027, 3, 1), 333.33),
            row(7, at(2027, 3, 1) - 1, 444.44)
        )
        assertEquals(1_533.83, InvoiceSummary.monthMoney(rows, now, utc), 0.0)
        // On 5 April the April invoice is April's, and March's are not.
        assertEquals(3_000.0, InvoiceSummary.monthMoney(rows, at(2027, 4, 5, 10), utc), 0.0)
        // The sum is decimal: ten invoices of 0.10 are 1.00, not 0.9999999999999999.
        assertEquals(1.0, InvoiceSummary.moneyOf((1L..10L).map { row(it, now, 0.10) }), 0.0)
    }
}
