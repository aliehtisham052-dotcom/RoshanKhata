package com.innovation313.roshankhata.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** A figure in a CSV keeps every decimal its currency has (H2-12 and H5-17, 22 Dec 2026). */
class LedgerCsvDecimalsTest {
    private val before = Currency.symbol

    @After fun putBack() { Currency.symbol = before }

    @Test
    fun aDinarKeepsItsFils() {
        Currency.symbol = "KWD"
        assertEquals(3, Currency.decimals())
        assertEquals("12.345", LedgerCsv.plain(12.345))
        assertEquals("1.125", LedgerCsv.plain(1.125))
        assertEquals("7", LedgerCsv.plain(7.0))
    }

    @Test
    fun aRupeeAndACurrencyWithoutDecimalsStayAsTheyWere() {
        for (sign in listOf("Rs", "Rp")) {
            Currency.symbol = sign
            assertEquals("150.50", LedgerCsv.plain(150.5))
            assertEquals("-2000", LedgerCsv.plain(-2000.0))
        }
    }

    @Test
    fun anUntouchedProductFileChangesNothing() {
        Currency.symbol = "KWD"
        val p = Product(name = "Test Oil", nameKey = ProductName.key("Test Oil"), normalisedName = "", salePrice = 1.255, costPrice = 1.005, lowStockLevel = 0.125, barcode = "00123")
        val back = ProductCsv.parse(ProductCsv.text(listOf(p))).single()
        assertEquals(p, ProductCsv.apply(p, back))
    }
}
