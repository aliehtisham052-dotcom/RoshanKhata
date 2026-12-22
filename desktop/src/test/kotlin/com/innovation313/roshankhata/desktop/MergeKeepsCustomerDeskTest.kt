package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.ui.DuplicateDetector
import org.junit.Assert.assertEquals
import org.junit.Test

/** Of a customer and a supplier only the customer may be the one kept (22 Dec 2026, the audit, H4-07). */
class MergeKeepsCustomerDeskTest {

    private fun one(id: Long, customer: Boolean) = DuplicateDetector.Candidate(id, "Kamran", "0300 1234567", customer, 0.0)

    @Test
    fun `a supplier is never kept over a customer`() {
        assertEquals(listOf(1), keepable(listOf(one(1, false), one(2, true))))
        assertEquals(listOf(0, 2), keepable(listOf(one(1, true), one(2, false), one(3, true))))
    }

    @Test
    fun `a group of one kind keeps whichever the owner picks`() {
        assertEquals(listOf(0, 1), keepable(listOf(one(1, true), one(2, true))))
        assertEquals(listOf(0, 1), keepable(listOf(one(1, false), one(2, false))))
    }
}
