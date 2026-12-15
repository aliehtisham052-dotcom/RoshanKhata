// BC-1310 and BC-1311 (15 Dec 2026, batch F2): the arithmetic of the one rule for a document's total, without a database. NOT RUN where it was written:
// Invoice.kt is a Room entity file, which the shared harness cannot compile, so CI's :shared:desktopTest is its first run. Every expected figure was
// worked by hand and checked in python's decimal (each step half up to the paisa, as BigDecimal.valueOf does).
package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InvoiceOneRuleDesktopTest {

    private fun item(qty: Double, rate: Double, deleted: Boolean = false) =
        InvoiceItem(invoiceId = 1, itemName = "Seed", quantity = qty, rate = rate, isDeleted = deleted)

    /** 84.25 with 18% tax: tax 15.165 to 15.17, total 99.42 (the old list SQL: 99.41499999999999, shown 99.41). */
    @Test fun `the list's row is the paper's total`() {
        val inv = Invoice(id = 1, customerName = "Ali Traders", taxPercent = 18.0, receivedAmount = 99.41)
        val row = InvoiceWithLines(inv, listOf(item(1.0, 84.25))).summary()
        assertEquals(99.42, row.grandTotal, 0.0)
        assertEquals(inv.totals(listOf(item(1.0, 84.25))).grandTotal, row.grandTotal, 0.0)
        assertEquals("the due 0.01 the due card says", 0.01, inv.totals(listOf(item(1.0, 84.25))).balanceDue, 0.0)
        // 3 x 100.00 less 7.5% (22.50), 17% of 277.50 = 47.175 to 47.18: 324.68 (SQL 324.67); 3 x 19.99 less 5% (3.00), 18% of 56.97 = 10.2546 to 10.25,
        // and 150.00 freight: 217.22 (SQL 217.23).
        assertEquals(324.68, InvoiceWithLines(Invoice(customerName = "Bilal", discountPercent = 7.5, taxPercent = 17.0), listOf(item(3.0, 100.0))).summary().grandTotal, 0.0)
        assertEquals(217.22, InvoiceWithLines(Invoice(customerName = "Shazia", discountPercent = 5.0, taxPercent = 18.0, additionalChargeLabel = "Freight",
            additionalChargeAmount = 150.0), listOf(item(3.0, 19.99))).summary().grandTotal, 0.0)
    }

    /** A relation brings the binned lines of earlier edits too: the row counts and prices the live ones only, as the paper does. */
    @Test fun `only the live lines count`() {
        val row = InvoiceWithLines(Invoice(id = 2, customerName = "Ali"), listOf(item(9.0, 1_000.0, deleted = true), item(2.0, 2_500.25), item(1.0, 0.5, deleted = true)))
            .summary()
        assertEquals(1, row.itemCount)
        assertEquals("2 x 2,500.25", 5_000.50, row.grandTotal, 0.0)
    }

    /**
     * The lines' sum does not hang on the order they are read in (the editor as typed, the paper by id, the list through a relation in no promised order).
     * 2.5 x 88.19, 0.25 x 43.92 and 3 x 98.34 added in binary in one order are 526.4749999999999 (526.47) and in the other 526.475 (526.48); as decimals,
     * 220.475 + 10.98 + 295.02 = 526.475, 526.48 whichever way.
     */
    @Test fun `the subtotal is the same in any order`() {
        val lines = listOf(item(2.5, 88.19), item(0.25, 43.92), item(3.0, 98.34))
        val one = InvoiceMath.subtotalOf(lines)
        assertEquals(526.48, one, 0.0)
        assertEquals(one, InvoiceMath.subtotalOf(lines.reversed()), 0.0)
        assertEquals(one, InvoiceMath.subtotalOf(listOf(lines[1], lines[0], lines[2])), 0.0)
        assertEquals(one, InvoiceMath.totals(lines.reversed(), null, null).grandTotal, 0.0)
    }

    /** One rule for "an invoice made": an invoice that was not cancelled. */
    @Test fun `a cancelled invoice is no invoice made`() {
        fun row(kind: String, status: String) = InvoiceSummary(1, "INV-000001", "Noor Seeds", 0L, 1, 5_000.50, kind, status)
        assertTrue(row(DocKind.INVOICE, DocStatus.OPEN).isInvoiceMade())
        assertTrue(row(DocKind.INVOICE, DocStatus.ACCEPTED).isInvoiceMade())
        assertFalse(row(DocKind.INVOICE, DocStatus.CANCELLED).isInvoiceMade())
        assertFalse("a quotation is not a sale", row(DocKind.QUOTATION, DocStatus.OPEN).isInvoiceMade())
    }

}
