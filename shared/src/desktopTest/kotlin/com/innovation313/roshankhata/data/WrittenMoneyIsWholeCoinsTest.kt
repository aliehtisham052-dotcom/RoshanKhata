package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** A sum worked out in a box is written to the shop's coin, once, by the book itself (A-05, 22 Dec 2026): 1000/3 was kept with
 * its hidden fractions and a khata paid in full stayed 0.01 open. A quantity is never rounded; a restored row is never touched. */
class WrittenMoneyIsWholeCoinsTest {

    private fun <T> inMoney(sign: String, block: () -> T): T {
        val was = Currency.symbol
        Currency.symbol = sign
        try { return block() } finally { Currency.symbol = was }
    }

    private fun stored(sign: String, typed: Double, expected: Double) = inMoney(sign) {
        moneyBook { dao, _ ->
            val p = dao.party("Kamran Test")
            val seller = dao.party("Nayab Seeds", customer = false)
            val e = dao.gave(p, typed, items = listOf(goods("Demo Bag", 0.125, 10.0)))
            assertEquals(expected, dao.getEntry(e)!!.amount, 0.0)
            assertEquals("a quantity is what was weighed", 0.125, dao.itemsOfEntry(e).single().quantity!!, 0.0)
            dao.updateEntryWithItems(dao.getEntry(e)!!.copy(amount = typed), emptyList())
            assertEquals(expected, dao.getEntry(e)!!.amount, 0.0)
            assertEquals(expected, dao.cashEntryById(dao.insertCashEntryAudited(CashEntry(amount = typed, isIncome = true, category = "Tea")))!!.amount, 0.0)
            val cheque = dao.insertChequeAudited(Cheque(partyId = p, amount = typed, isReceived = true, dueDate = MONEY_DAY))
            assertEquals(expected, dao.getCheque(cheque)!!.amount, 0.0)
            dao.editPendingCheque(dao.getCheque(cheque)!!.copy(amount = typed))
            assertEquals(expected, dao.getCheque(cheque)!!.amount, 0.0)
            val plan = dao.insertPlanAudited(PaymentPlan(partyId = p, totalAmount = typed, installmentAmount = typed))
            assertEquals(expected to expected, dao.getPlan(plan)!!.let { it.totalAmount to it.installmentAmount })
            dao.insertSupplierBill(LedgerEntry(partyId = seller, amount = typed, isGiven = false, entryNumber = ""), SupplierBill(partyId = seller, totalAmount = typed), emptyList())
            assertEquals(expected, dao.allBillsForBackup().single().totalAmount, 0.0)
            assertEquals(-expected, dao.liveBalance(seller), 0.0)
            val worker = dao.saveStaffIfNameFree(Staff(name = "Test Worker", monthlySalary = typed))!!
            assertEquals(expected, dao.staffById(worker)!!.monthlySalary, 0.0)
            assertEquals(expected, dao.staffPaymentById(dao.insertStaffPaymentAudited(StaffPayment(staffId = worker, amount = typed, kind = StaffMath.ADVANCE)))!!.amount, 0.0)
        }
    }

    @Test fun `rupees keep two decimals`() = stored("Rs", 1000.0 / 3, 333.33)
    @Test fun `rupiah keep none`() = stored("Rp", 100000.0 / 3, 33_333.0)
    @Test fun `dinars keep three`() = stored("KWD", 10.0 / 3, 3.333)

    @Test
    fun `three bills of a third each, paid, leave nothing owed`() = moneyBook { dao, _ ->
        val p = dao.party("Kamran Test")
        repeat(3) { dao.gave(p, 1000.0 / 3) }
        repeat(3) { dao.got(p, 333.33) }
        assertEquals("0.00", "%.2f".format(java.util.Locale.ROOT, dao.liveBalance(p)))
        assertEquals(0.0, dao.liveBalance(p), 1e-9)
    }

    @Test
    fun `a restored row is written as it is`() = moneyBook { dao, _ ->
        val p = dao.party("Kamran Test")
        dao.restoreEntries(listOf(LedgerEntry(id = 5, partyId = p, amount = 1000.0 / 3, isGiven = true, entryNumber = "RK-000005")))
        assertEquals(1000.0 / 3, dao.getEntry(5)!!.amount, 0.0)
    }
}
