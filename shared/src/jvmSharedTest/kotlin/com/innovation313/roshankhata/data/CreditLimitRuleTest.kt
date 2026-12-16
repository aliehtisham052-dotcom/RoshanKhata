package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * D28 (decided 16 Dec 2026, batch F3, on the owner's delegation) and BC-1370: the ONE rule for a customer's credit limit, [CreditLimit], read by
 * the phone's party list badge, the assistant's account and limit cards, the entry form's warning (phone and computer) and the counter's PIN.
 * At the limit is "at the limit", not over; over is more than half a coin beyond. The percent used is two decimals, half up, and never says
 * 100.00 unless he is at the limit. Plain Kotlin: no book. Invented: Noor Bibi, limit 600.00, owes 600.00 (the list said "over", the card
 * room 0.00); Ali Raza owes 1,100.05 of 3,000.00 (the card said 36.66833333333333%). Python (decimals): 36.67; 2,999.85 of 3,000.00 is
 * 99.995, two decimals alone 100.00 (the rule says 99.99); 500.01 of 500.00 is 100.002 (the rule says 100.01).
 */
class CreditLimitRuleTest {

    @Test fun `at the limit is at and not over, over is past it by more than half a coin`() {
        assertEquals(CreditLimit.State.AT, CreditLimit.state(600.00, 600.00))
        assertFalse(CreditLimit.isOver(600.00, 600.00))
        assertEquals(CreditLimit.State.AT, CreditLimit.state(600.004, 600.00))
        assertEquals(CreditLimit.State.OVER, CreditLimit.state(600.01, 600.00))
        assertTrue(CreditLimit.isOver(600.01, 600.00))
        assertEquals(CreditLimit.State.NEAR, CreditLimit.state(599.99, 600.00))
        assertEquals(CreditLimit.State.NEAR, CreditLimit.state(540.00, 600.00))
        assertEquals(CreditLimit.State.UNDER, CreditLimit.state(539.99, 600.00))
        assertEquals(CreditLimit.State.UNDER, CreditLimit.state(-45.50, 600.00))
    }

    @Test fun `no limit, a nought limit or one under half a coin is no limit`() {
        assertEquals(CreditLimit.State.NONE, CreditLimit.state(9_999.0, null))
        assertEquals(CreditLimit.State.NONE, CreditLimit.state(9_999.0, 0.0))
        assertEquals(CreditLimit.State.NONE, CreditLimit.state(9_999.0, 0.004))
        assertNull(CreditLimit.of(0.0))
        assertEquals(0.01, CreditLimit.of(0.01)!!, 0.0)
        assertFalse(CreditLimit.isOver(9_999.0, null))
        assertNull(CreditLimit.usedPercent(100.0, null))
    }

    @Test fun `the percent used is two decimals half up and never contradicts at or over`() {
        assertEquals(36.67, CreditLimit.usedPercent(1_100.05, 3_000.00)!!, 0.0)
        assertEquals(99.99, CreditLimit.usedPercent(2_999.85, 3_000.00)!!, 0.0)
        assertEquals(100.0, CreditLimit.usedPercent(600.00, 600.00)!!, 0.0)
        assertEquals(100.01, CreditLimit.usedPercent(500.01, 500.00)!!, 0.0)
        assertEquals(120.0, CreditLimit.usedPercent(600.00, 500.00)!!, 0.0)
        assertEquals(0.0, CreditLimit.usedPercent(-45.50, 800.00)!!, 0.0)
        assertEquals(0.0, CreditLimit.usedPercent(0.0, 800.00)!!, 0.0)
    }
}
