package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Hina owes 9,000 of a 10,000 limit (P1-02, 22 Dec 2026). 2,000 paid on the spot does not take her over it; on credit it does. */
class PaidNowLimitTest {

    private fun over(paidNow: Boolean) = CreditLimit.isOver(9_000.0 + EntryEffect.onBalance(2_000.0, true, paidNow, RateType.CASH), 10_000.0)

    @Test fun `paid now, no question`() = assertEquals(false, over(paidNow = true))
    @Test fun `on credit, the question`() = assertEquals(true, over(paidNow = false))
}
