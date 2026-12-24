package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-3111 (R2a-13, decided 23 Dec 2026): the khata asks whenever an entry leaves him over his limit, as the counter does. Limit 10,000. */
class OverLimitAsksEveryTimeTest {
    private fun asks(owes: Double, amount: Double, given: Boolean = true, paidNow: Boolean = false): Boolean {
        val adds = EntryEffect.onBalance(amount, given, paidNow, if (paidNow) RateType.CASH else RateType.CREDIT)
        return CreditLimit.asks(adds, owes + adds, 10_000.0)
    }

    @Test fun `over already is asked again, and what lowers the debt never`() {
        assertTrue("past it", asks(9_000.0, 2_000.0))
        assertTrue("over already", asks(10_500.0, 50_000.0))
        assertFalse("at the limit is not over", asks(9_000.0, 1_000.0))
        assertFalse("a payment", asks(12_000.0, 500.0, given = false))
        assertFalse("paid on the spot adds nothing", asks(12_000.0, 500.0, paidNow = true))
        assertFalse("the shop owes him", asks(-500.0, 2_000.0))
        assertFalse("no limit set", CreditLimit.asks(5_000.0, 90_000.0, null))
    }

    @Test fun `the counter says the same of a credit sale`() {
        for ((owes, amount) in listOf(9_000.0 to 2_000.0, 10_500.0 to 50_000.0, 9_000.0 to 1_000.0, -500.0 to 2_000.0)) {
            val draft = CounterDraft().apply { setParty(1L, "Hina Test"); addFree("Demo Bag").rate = amount.toString() }
            assertEquals("$owes + $amount", draft.creditOver(owes, 10_000.0) != null, asks(owes, amount))
        }
    }
}
