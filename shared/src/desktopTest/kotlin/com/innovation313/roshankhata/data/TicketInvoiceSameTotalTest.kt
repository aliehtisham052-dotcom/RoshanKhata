package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.desktopWords
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** An A4 invoice made from a ticket comes to what the ticket came to (A-07, 22 Dec 2026). Two lines of 1.5 x 33.33 are 50.00 each
 * at the counter, 100.00; the paper summed 99.99 and a paid ticket printed a balance of -0.01. */
class TicketInvoiceSameTotalTest {

    private val words = desktopWords(Locale.ENGLISH)

    private fun paper(expected: Double, tax: Double?, vararg lines: Pair<Double, Double>) = moneyBook { dao, _ ->
        val sale = dao.postSale(Sale(subtotal = 0.0, taxPercent = tax, grandTotal = 0.0, paidTotal = 0.0),
            lines.map { (q, r) -> SaleItem(saleId = 0, itemName = "Demo Oil", quantity = q, rate = r) },
            listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = expected)))
        assertEquals("the ticket", expected, dao.getSale(sale)!!.grandTotal, 0.0)
        val id = SaleInvoice.of(dao, sale, words)!!
        val totals = dao.getInvoice(id)!!.totals(dao.invoiceItems(id))
        assertEquals("the paper", expected, totals.grandTotal, 0.0)
        assertEquals("a paid ticket owes nothing", 0.0, totals.balanceDue, 0.0)
    }

    @Test fun `two half coins`() = paper(100.00, null, 1.5 to 33.33, 1.5 to 33.33)

    // 50.00 + 50.00, and 10% on top.
    @Test fun `with tax on top`() = paper(110.00, 10.0, 1.5 to 33.33, 1.5 to 33.33)
    @Test fun `whole coins need nothing added`() = moneyBook { dao, _ ->
        val sale = dao.postSale(Sale(subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0), listOf(SaleItem(saleId = 0, itemName = "Demo Oil", quantity = 2.0, rate = 40.0)),
            listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = 80.0)))
        assertNull(dao.getInvoice(SaleInvoice.of(dao, sale, words)!!)!!.additionalChargeAmount)
    }

    /** The note is kept in the book, sent by sync and backup, and typed over: no unseen direction mark goes into it (BC-2850, 23 Dec 2026). */
    @Test fun `an Urdu shop's invoice keeps a plain note`() {
        val was = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("ur"))
        try {
            moneyBook { dao, _ ->
                val sale = dao.postSale(Sale(subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, note = "Sample Agro"), listOf(SaleItem(saleId = 0, itemName = "Demo Oil", quantity = 2.0, rate = 40.0)),
                    listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = 80.0)))
                assertEquals(dao.getSale(sale)!!.saleNumber + " \u00b7 Sample Agro", dao.getInvoice(SaleInvoice.of(dao, sale, words)!!)!!.note)
            }
        } finally { Locale.setDefault(was) }
    }
}
