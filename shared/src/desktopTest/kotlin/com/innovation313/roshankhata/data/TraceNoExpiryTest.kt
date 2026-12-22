package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** A traced batch with no expiry says so, and says when it was bought and how much (P3-09, 22 Dec 2026): it was dated 1 Jan 1970. */
class TraceNoExpiryTest {

    @Test
    fun `no expiry, the bill's day and what came`() = moneyBook { dao, _ ->
        val s = dao.party("Nayab Seeds", customer = false)
        dao.insertSupplierBill(null, SupplierBill(partyId = s, billNumber = "N-9", totalAmount = 100.0, billDate = MONEY_DAY, isPaidInFull = true), listOf(
            BillItem(billId = 0, productName = "Demo Spray", batchNumber = "B_77", quantity = 12.0, unit = "bottle", rate = 5.0),
            BillItem(billId = 0, productName = "Demo Seed", batchNumber = "BX77", quantity = 1.0, rate = 40.0, expiryDate = MONEY_DAY + 5)))
        val row = dao.traceBatch("B_77").single()
        assertEquals(listOf<Any?>(null, MONEY_DAY, 12.0, "bottle", "Nayab Seeds", "N-9"), listOf(row.expiryDate, row.billDate, row.quantity, row.unit, row.partyName, row.billNumber))
        assertEquals("Urdu digits find it", 2, dao.traceBatch("\u06F7\u06F7").size)
        assertEquals("a sign is a letter here", 0, dao.traceBatch("%").size)
        assertEquals(MONEY_DAY + 5, dao.traceBatch("BX").single().expiryDate)
    }
}
