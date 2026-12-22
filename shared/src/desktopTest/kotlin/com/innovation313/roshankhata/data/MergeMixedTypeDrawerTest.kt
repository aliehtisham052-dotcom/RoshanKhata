package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A supplier is never merged into a customer, so closed days' cash and both accounts stay (H4-07; the owner, 22 Dec 2026). */
class MergeMixedTypeDrawerTest {

    @Test
    fun `four thousand before, four thousand after`() = moneyBook { dao, _ ->
        val s = dao.party("Nayab Seeds", customer = false)
        val c = dao.party("Nayab Seeds")
        for (a in listOf(20_000.0, 10_000.0)) dao.insertEntryNumbered(LedgerEntry(partyId = s, amount = a, isGiven = false, entryNumber = "", timestamp = MONEY_DAY, paymentMethod = PaymentMethod.CASH))
        dao.got(c, 4_000.0, method = PaymentMethod.CASH)
        suspend fun cashIn() = dao.khataCashBetween(false, MONEY_DAY - 1, MONEY_DAY + 1)
        assertEquals(4_000.0, cashIn(), 0.0)
        assertTrue(runCatching { dao.mergeParties(listOf(s), c) }.isFailure)
        assertEquals(4_000.0, cashIn(), 0.0)
        assertEquals(-4_000.0, dao.liveBalance(c), 0.0)
        assertEquals(-30_000.0, dao.liveBalance(s), 0.0)
    }
}
