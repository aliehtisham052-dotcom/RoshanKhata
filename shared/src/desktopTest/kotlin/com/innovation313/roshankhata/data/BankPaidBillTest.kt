package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A supplier's bill paid as it came by bank, wallet or cheque: its payment is the bill's, and never a sale. Invented names and sums. */
class BankPaidBillTest {
    private val from = MONEY_DAY - 1_000
    private val to = MONEY_DAY + 1_000

    /** The two khata rows of a 30,000 bill: what it owes, and its payment. */
    private suspend fun bill(dao: KhataDao, who: Long): Pair<Long, Long> {
        dao.insertSupplierBill(
            LedgerEntry(partyId = who, amount = 30_000.0, isGiven = false, entryNumber = "", timestamp = MONEY_DAY),
            SupplierBill(partyId = who, billNumber = "B-7", totalAmount = 30_000.0, billDate = MONEY_DAY, isPaidInFull = true),
            listOf(BillItem(billId = 0, productName = "Demo Bag", quantity = 10.0, unit = "bag", rate = 3_000.0)), paidBy = PaymentMethod.BANK
        )
        val owed = dao.allBillsForBackup().single().ledgerEntryId!!
        return owed to dao.getEntry(owed)!!.pairedEntryId!!
    }

    /** BC-3101 (R2a-27): 30,000 bought from Akram, a customer, stood as 30,000 sold to him. */
    @Test fun `what is paid for goods bought from a customer is no sale`() = moneyBook { dao, _ ->
        val akram = dao.party("Akram Test"); dao.gave(akram, 700.0)
        val (_, pay) = bill(dao, akram)
        assertEquals(EntryKind.SUPPLIER, dao.getEntry(pay)!!.entryKind)
        assertEquals("only the 700 was sold", 700.0, dao.salesTotalBetween(from, to), 0.0)
        assertEquals(1, dao.salesCountBetween(from, to))
        assertEquals("the bill is paid: he owes his 700", 700.0, dao.liveBalance(akram), 0.0)
        // Edited, the payment follows the bill and is still none.
        val b = dao.allBillsForBackup().single()
        dao.editSupplierBill(b.copy(totalAmount = 31_000.0), null)
        assertEquals(700.0, dao.salesTotalBetween(from, to), 0.0); assertEquals(700.0, dao.liveBalance(akram), 0.0)
        // Made a supplier: his 700 stays a sale, the payment stays none.
        dao.changePartyType(akram, toCustomer = false)
        assertEquals(700.0, dao.salesTotalBetween(from, to), 0.0)
    }

    /** An older book's payment, written before the mark: a type change must not make a sale of it for good. */
    @Test fun `an unmarked payment is not marked sold as he is made a supplier`() = moneyBook { dao, db ->
        val akram = dao.party("Akram Test")
        val (_, pay) = bill(dao, akram)
        dao.updateEntry(dao.getEntry(pay)!!.copy(entryKind = EntryKind.NORMAL))
        dao.changePartyType(akram, toCustomer = false)
        assertEquals(EntryKind.NORMAL, dao.getEntry(pay)!!.entryKind)
        assertEquals(0.0, dao.salesTotalBetween(from, to), 0.0)
    }

    @Test fun `a supplier's own bill is written as before`() = moneyBook { dao, _ ->
        val (_, pay) = bill(dao, dao.party("Nayab Seeds", customer = false))
        assertEquals(EntryKind.NORMAL, dao.getEntry(pay)!!.entryKind)
    }

    /** BC-3102 (R2a-28): the payment was "its own" entry; deleted alone, the shop owed 30,000 on a bill marked paid. */
    @Test fun `both rows are the bill's, and neither goes alone`() = moneyBook { dao, _ ->
        val s = dao.party("Nayab Seeds", customer = false)
        val (owed, pay) = bill(dao, s)
        val own = dao.gave(s, 50.0)
        assertEquals(listOf("bill", "bill", null), listOf(owed, pay, own).map { dao.entryOwner(it) })
        assertEquals("both are left where they are", 2, dao.softDeleteOwnEntries(listOf(owed, pay, own)))
        assertFalse(dao.getEntry(pay)!!.isDeleted)
        assertEquals(0.0, dao.liveBalance(s), 0.0)
        // The bill gone, its rows went with it and are no one's.
        dao.deleteSupplierBill(dao.allBillsForBackup().single().id)
        assertTrue(dao.getEntry(pay)!!.isDeleted && dao.getEntry(owed)!!.isDeleted)
        assertNull(dao.entryOwner(pay))
    }

    @Test fun `a cash sale's two halves are still his own to change`() = moneyBook { dao, _ ->
        val sale = dao.gave(dao.party("Hina Test"), 600.0); val got = dao.recordCashForSale(sale)!!
        assertNull(dao.entryOwner(sale)); assertNull(dao.entryOwner(got))
    }
}
