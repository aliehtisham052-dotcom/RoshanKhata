package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Goods on an entry mean the same whichever page saved them (A-03, 22 Dec 2026): never a loan, and no way of paying on goods
 * that came back. The entry page put goods on a cash payment and the drawer still counted 500 that was not there. */
class EntryRulesInDaoTest {

    @Test
    fun `goods added to a cash payment take it out of the drawer`() = moneyBook { dao, _ ->
        val buyer = dao.party("Kamran Test")
        val id = dao.got(buyer, 500.0, method = PaymentMethod.CASH)
        assertEquals(500.0, dao.khataCashBetween(false, MONEY_DAY - 1, MONEY_DAY + 1), 0.0)
        dao.updateEntryWithItems(dao.getEntry(id)!!, listOf(goods("Demo Bag", 1.0, 500.0)))
        assertNull(dao.getEntry(id)!!.paymentMethod)
        assertEquals("goods, not cash", 0.0, dao.khataCashBetween(false, MONEY_DAY - 1, MONEY_DAY + 1), 0.0)
        assertEquals("nor money received", 0.0, dao.customerReceivedBetween(MONEY_DAY - 1, MONEY_DAY + 1), 0.0)
        assertEquals("his balance is the same", -500.0, dao.liveBalance(buyer), 0.0)
    }

    @Test
    fun `goods and a loan do not go together, new or edited`() = moneyBook { dao, _ ->
        val buyer = dao.party("Kamran Test")
        val loan = LedgerEntry(partyId = buyer, amount = 1_000.0, isGiven = true, entryNumber = "", timestamp = MONEY_DAY, isQarzeHasna = true)
        val plain = dao.insertEntryWithItems(loan, emptyList())
        assertTrue("a loan of money stays one", dao.getEntry(plain)!!.isQarzeHasna)
        dao.updateEntryWithItems(dao.getEntry(plain)!!, listOf(goods("Demo Bag", 10.0, 100.0)))
        assertFalse(dao.getEntry(plain)!!.isQarzeHasna)
        assertFalse(dao.getEntry(dao.insertEntryWithItems(loan, listOf(goods("Demo Bag", 10.0, 100.0))))!!.isQarzeHasna)
    }

    @Test
    fun `goods sent back to a supplier were not paid in cash, a payment to him was`() = moneyBook { dao, _ ->
        val seller = dao.party("Nayab Seeds", customer = false)
        val row = LedgerEntry(partyId = seller, amount = 900.0, isGiven = true, entryNumber = "", timestamp = MONEY_DAY, paymentMethod = PaymentMethod.CASH)
        assertNull(dao.getEntry(dao.insertEntryWithItems(row, listOf(goods("Demo Bag", 9.0, 100.0))))!!.paymentMethod)
        assertEquals(PaymentMethod.CASH, dao.getEntry(dao.insertEntryWithItems(row, emptyList()))!!.paymentMethod)
    }
}
