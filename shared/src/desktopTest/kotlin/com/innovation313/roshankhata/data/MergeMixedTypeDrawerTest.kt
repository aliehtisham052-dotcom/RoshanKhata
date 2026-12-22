package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** A supplier merged into a customer leaves closed days' cash alone (H4-07, 22 Dec 2026). */
class MergeMixedTypeDrawerTest {

    @Test
    fun `four thousand before, four thousand after`() = moneyBook { dao, _ ->
        val s = dao.party("Nayab Seeds", customer = false)
        val c = dao.party("Nayab Seeds")
        for (a in listOf(20_000.0, 10_000.0)) dao.insertEntryNumbered(LedgerEntry(partyId = s, amount = a, isGiven = false, entryNumber = "", timestamp = MONEY_DAY, paymentMethod = PaymentMethod.CASH))
        dao.got(c, 4_000.0, method = PaymentMethod.CASH)
        suspend fun cashIn() = dao.khataCashBetween(false, MONEY_DAY - 1, MONEY_DAY + 1)
        assertEquals(4_000.0, cashIn(), 0.0)
        dao.mergeParties(listOf(s), c)
        assertEquals(4_000.0, cashIn(), 0.0)
        assertEquals("every rupee followed him", -34_000.0, dao.liveBalance(c), 0.0)
    }
}
