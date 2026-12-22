package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** What an entry does to a balance (RK-081, 22 Dec 2026): a cash sale paid on the spot adds nothing. */
class PaidNowBalanceEffectTest {

    @Test
    fun `each kind of entry`() {
        assertEquals(2_000.0, EntryEffect.onBalance(2_000.0, isGiven = true, paidNow = false, rateType = RateType.CASH), 0.0)
        assertEquals(0.0, EntryEffect.onBalance(2_000.0, isGiven = true, paidNow = true, rateType = RateType.CASH), 0.0)
        assertEquals("the tick counts only on a cash sale", 2_000.0, EntryEffect.onBalance(2_000.0, isGiven = true, paidNow = true, rateType = RateType.CREDIT), 0.0)
        assertEquals(2_000.0, EntryEffect.onBalance(2_000.0, isGiven = true, paidNow = true, rateType = null), 0.0)
        assertEquals(-500.0, EntryEffect.onBalance(500.0, isGiven = false, paidNow = true, rateType = RateType.CASH), 0.0)
    }
}
