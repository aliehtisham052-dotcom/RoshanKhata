package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tax is worked out in decimals and rounded once (A-10, 22 Dec 2026): 15% of 4.10 is 0.615, which is 0.62; in binary it was 0.61. */
class TaxHalfCoinTest {

    private fun inMoney(sign: String, block: () -> Unit) {
        val was = Currency.symbol
        Currency.symbol = sign
        try { block() } finally { Currency.symbol = was }
    }

    private fun line(rate: Double, own: Double? = null, inside: Boolean? = null) = SaleItem(saleId = 0, itemName = "Demo Oil", quantity = 1.0, rate = rate, taxRate = own, taxIncluded = inside)

    @Test
    fun `a half coin goes up on the ticket and on the invoice`() {
        assertEquals(0.62, SaleMath.totals(listOf(line(4.10)), taxPercent = 15.0).tax, 0.0)
        assertEquals("a line's own rate", 0.62, SaleMath.totals(listOf(line(4.10, 15.0))).tax, 0.0)
        assertEquals(listOf(0.62), SaleMath.lineTaxes(listOf(line(4.10)), 0.0, 15.0))
        val invoice = InvoiceMath.totals(listOf(InvoiceItem(invoiceId = 0, itemName = "Demo Oil", quantity = 1.0, rate = 4.10)), null, 15.0)
        assertEquals(0.62 to 4.72, invoice.taxAmount to invoice.grandTotal)
        assertEquals("a percent off", 0.62, InvoiceMath.totals(listOf(InvoiceItem(invoiceId = 0, itemName = "Demo Oil", quantity = 1.0, rate = 4.10)), 15.0, null).discountAmount, 0.0)
    }

    @Test
    fun `a dinar's third decimal`() = inMoney("KWD") { assertEquals(0.015, SaleMath.totals(listOf(line(0.290)), taxPercent = 5.0).tax, 0.0) }

    // 1,180 holds 180 at 18%; 4.10 at 15% inside holds 4.10 x 15 / 115 = 0.5347...
    @Test
    fun `tax inside a price`() = assertEquals(listOf(180.0, 0.53), SaleMath.lineTaxes(listOf(line(1_180.0, 18.0, true), line(4.10, 15.0, true)), 0.0, null))
}
