package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A scanned name is not swallowed by a shorter one in the book (22 Dec 2026, H1-06), and the reader's edges (H1-12). */
class BillScanNamesTest {

    @Test
    fun aLongerNameIsAnotherProduct() {
        assertEquals("UREA PHOSPHATE", BillScan.knownName("UREA PHOSPHATE", listOf("Urea", "DAP")))
        assertEquals("UREAPLUS", BillScan.knownName("UREAPLUS", listOf("Urea")))
        // Only a pack or a strength left over: the shop's own name.
        assertEquals("Urea", BillScan.knownName("UREA 50 KG", listOf("Urea")))
        assertEquals("Coragen 20SC", BillScan.knownName("CORAGEN 20 SC 100ML", listOf("Coragen", "Coragen 20SC")))
        assertEquals("Coragen 20SC", BillScan.knownName("CORAGEN", listOf("Coragen 20SC", "Confidor")))
    }

    @Test
    fun twoPacksInTheBookAreNotChosenBetween() {
        assertEquals("POLYTRIN C", BillScan.knownName("POLYTRIN C", listOf("Polytrin C 250 ml", "Polytrin C 1 litre")))
        assertEquals("Polytrin C 250 ml", BillScan.knownName("POLYTRIN C 250 ML", listOf("Polytrin C 250 ml", "Polytrin C 1 litre")))
    }

    @Test
    fun aPrefixIsNotTheSupplier() {
        assertEquals("SHAHEEN AGRO TRADERS", BillScan.knownName("SHAHEEN AGRO TRADERS", listOf("Shah", "Shaheen"), company = true))
        assertEquals("Noor Seeds", BillScan.knownName("NOOR SEEDS (PVT) LTD.", listOf("Noor Seeds"), company = true))
        assertEquals("Noor Seeds Lahore", BillScan.knownName("NOOR SEEDS", listOf("Noor Seeds Lahore"), company = true))
        assertEquals("NOOR SEEDS", BillScan.knownName("NOOR SEEDS", listOf("Noor Seeds Lahore", "Noor Seeds Multan"), company = true))
    }

    @Test
    fun anAddressIsNotALine() {
        assertTrue(BillScan.parseRows(listOf("Shop No 1 Block 2 Street 3")).items.isEmpty())
        assertEquals(1, BillScan.parseRows(listOf("Demo Bag 3 33.33 100")).items.size)
        assertEquals(1, BillScan.parseRows(listOf("Demo Bag 3 333.3 1000")).items.size)
    }

    @Test
    fun aQuantityFarAboveTheRateIsAskedAboutWhenNoHeadingSaysWhich() {
        assertTrue(BillScan.parseRows(listOf("Demo Bag 2,800 10 28,000")).items.single().checkQuantity)
        assertFalse(BillScan.parseRows(listOf("Demo Bag 10 2,800 28,000")).items.single().checkQuantity)
        assertFalse(BillScan.parseRows(listOf("Item Qty Rate Amount", "Demo Bag 2,800 10 28,000")).items.single().checkQuantity)
        BillScan.parseRows(listOf("Item Rate Qty Amount", "Demo Bag 2,800 10 28,000")).items.single().let { assertEquals(10.0 to false, it.quantity to it.checkQuantity) }
    }
}
