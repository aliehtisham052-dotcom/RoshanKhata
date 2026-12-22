package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What is a sum of money in a cell and what is not (H2-02, H2-13, H2-15, 22 Dec 2026). */
class AmountTest {

    @Test
    fun aDateIsNotMoney() {
        for (s in listOf("12 May 2026", "31.12.2026", "31/12/2026", "2026-12-31", "12 05 2026", "4500 per bag 50kg", "0300 1234567", "10,20,30"))
            assertNull(s, CsvImport.amount(s, groupDots = false))
    }

    @Test
    fun wordsRoundOneFigureAreStillPassedOver() {
        assertEquals(4500.0, CsvImport.amount("4500 per bag", groupDots = false)!!, 0.0)
        assertEquals(1200.0, CsvImport.amount("1 200", groupDots = false)!!, 0.0)
        assertEquals(1234567.5, CsvImport.amount("1 234 567,5", groupDots = false)!!, 0.0)
        assertEquals(-1250000.0, CsvImport.amount("-12,50,000", groupDots = false)!!, 0.0)
        assertEquals(1250000.75, CsvImport.amount("Rs 12,50,000.75", groupDots = false)!!, 0.0)
    }

    @Test
    fun eFormAndBothSidesOfTheCap() {
        assertEquals(100000.0, CsvImport.amount("1E5", groupDots = false)!!, 0.0)
        assertEquals(-150000.0, CsvImport.amount("-1.5E+5", groupDots = false)!!, 0.0)
        assertNull(CsvImport.amount("9E99", groupDots = false))
        assertNull(CsvImport.amount("-5000000000000", groupDots = false))
        assertNull(CsvImport.amount("5000000000000", groupDots = false))
    }
}
