package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** The purchase register comes to what the bills came to, less what went back (H5-02, 22 Dec 2026): a bill typed as one total was
 * missing from it, and a bill's freight or discount too. */
class RegisterBillWithoutLinesTest {

    @Test
    fun `every bill is there at its own total`() = moneyBook { dao, _ ->
        val s = dao.party("Nayab Seeds", customer = false)
        suspend fun bill(no: String, total: Double, at: Long, vararg lines: BillItem) = dao.insertSupplierBill(
            LedgerEntry(partyId = s, amount = total, isGiven = false, entryNumber = ""), SupplierBill(partyId = s, billNumber = no, totalAmount = total, billDate = at), lines.toList())
        bill("A", 1_050.0, MONEY_DAY, BillItem(billId = 0, productName = "Demo Bag", quantity = 10.0, rate = 100.0))
        bill("B", 400.0, MONEY_DAY + 1)
        bill("C", 300.0, MONEY_DAY + 2, BillItem(billId = 0, productName = "Demo Oil", quantity = 3.0, rate = 100.0))
        dao.gave(s, 250.0, MONEY_DAY + 3, listOf(goods("Demo Bag", 2.0, 125.0)))
        dao.gave(s, 90.0, MONEY_DAY + 3) // money paid to him: no goods, not here
        val rows = dao.registerPurchases(MONEY_DAY - 1, MONEY_DAY + 9, "Difference", "No items", "Sent back")
        assertEquals(listOf("A Demo Bag 1000.0", "A Difference 50.0", "B No items 400.0", "C Demo Oil 300.0"), rows.dropLast(1).map { "${it.billNumber} ${it.itemName} ${it.lineAmount}" })
        assertEquals("Sent back" to -250.0, rows.last().let { it.itemName to it.lineAmount })
        assertEquals("1,050 + 400 + 300 - 250", 1_500.0, rows.sumOf { it.lineAmount!! }, 0.001)
    }
}
