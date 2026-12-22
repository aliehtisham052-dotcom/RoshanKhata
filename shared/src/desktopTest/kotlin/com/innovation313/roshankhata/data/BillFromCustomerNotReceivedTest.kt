package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Goods bought from a customer on a bill are not money he handed over (A-12, 22 Dec 2026). */
class BillFromCustomerNotReceivedTest {

    @Test
    fun `a 400 bill from a man who owes 1,000`() = moneyBook { dao, _ ->
        val p = dao.party("Kamran Test")
        dao.gave(p, 1_000.0)
        dao.insertSupplierBill(LedgerEntry(partyId = p, amount = 400.0, isGiven = false, entryNumber = "", timestamp = MONEY_DAY),
            SupplierBill(partyId = p, totalAmount = 400.0, billDate = MONEY_DAY), listOf(BillItem(billId = 0, productName = "Demo Bag", quantity = 4.0, rate = 100.0)))
        assertEquals("he owes 600", 600.0, dao.liveBalance(p), 0.0)
        assertEquals("and paid nothing", 0.0, dao.customerReceivedBetween(MONEY_DAY - 1, MONEY_DAY + 1), 0.0)
        assertEquals(0, dao.customerReceivedByPartyBetween(MONEY_DAY - 1, MONEY_DAY + 1).size)
        dao.got(p, 250.0, method = PaymentMethod.CASH)
        assertEquals("a payment still is one", 250.0, dao.customerReceivedBetween(MONEY_DAY - 1, MONEY_DAY + 1), 0.0)
        assertEquals(listOf(250.0), dao.customerReceivedByPartyBetween(MONEY_DAY - 1, MONEY_DAY + 1).map { it.total })
    }
}
