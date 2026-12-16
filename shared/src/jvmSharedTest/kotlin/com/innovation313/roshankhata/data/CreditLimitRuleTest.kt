package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.innovation313.roshankhata.ui.Calc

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

    /**
     * BC-1392 (16 Dec 2026, batch G figures): a figure typed below nought is refused and said, never silently made positive. The computer's
     * amount reader made "-500" 500 (the limit box and every other amount box on both platforms read it); the phone's limit dialog took
     * "-500" and words that are no figure as "no limit" and removed the limit. Invented: Noor Bibi's limit 600.00, the owner types -500.
     */
    @Test fun `a figure typed below nought is refused and said, never flipped`() {
        assertNull(Calc.evalAmount("-500"))
        assertNull(Calc.evalAmount("\u2212500"))          // the pad's own minus
        assertNull(Calc.evalAmount("Rs -500"))
        assertNull(Calc.evalAmount("-500-200"))
        assertNull(Calc.evalAmount("-1,500.50"))
        assertTrue(Calc.typedBelowZero("-500"))
        assertEquals("amount_no_minus", Calc.amountWord("-500"))
        assertEquals("enter_valid_amount", Calc.amountWord("abc"))
        // Still read: a plain figure, a sum, a sum that starts with a minus but comes out above nought, and a sum typed backwards
        // (its difference is shown under the box before Save, as it always was).
        assertEquals(500.0, Calc.evalAmount("500")!!, 0.0)
        assertEquals(1_500.5, Calc.evalAmount("1,500.50")!!, 0.0)
        assertEquals(300.0, Calc.evalAmount("-500+800")!!, 0.0)
        assertFalse(Calc.typedBelowZero("-500+800"))
        assertEquals(27_628.0, Calc.evalAmount("7926-35554")!!, 0.0)
        assertFalse(Calc.typedBelowZero("7926-35554"))
        assertNull(Calc.evalAmount("0"))
        assertNull(Calc.evalAmount("abc"))
    }

    @Test fun `the limit box is one rule on both platforms`() {
        assertEquals(Calc.Limit.BelowZero, Calc.limit("-500"))
        assertEquals(Calc.Limit.BelowZero, Calc.limit("500-700"))           // a sum that comes out below nought is no limit either
        assertEquals(Calc.Limit.Unreadable, Calc.limit("abc"))
        assertEquals(Calc.Limit.None, Calc.limit(""))
        assertEquals(Calc.Limit.None, Calc.limit("   "))
        assertEquals(Calc.Limit.None, Calc.limit(null))
        assertEquals(Calc.Limit.None, Calc.limit("0"))
        assertEquals(Calc.Limit.None, Calc.limit("0.004"))                 // under half a coin: no limit (CreditLimit.of)
        assertEquals(Calc.Limit.Set(600.0), Calc.limit("600"))
        assertEquals(Calc.Limit.Set(1_500.5), Calc.limit("1,500.50"))
        assertEquals(Calc.Limit.Set(800.0), Calc.limit("500+300"))
        // The limit kept is the one the rule reads: Noor Bibi at 600.00 of 600.00 is at it.
        assertEquals(CreditLimit.State.AT, CreditLimit.state(600.00, (Calc.limit("600") as Calc.Limit.Set).value))
    }

    /**
     * BC-1411 (money, 16 Dec 2026): the discount reader and the phone's figure reader (CalcPad.figure, same rule as [Calc.figure]) refuse a
     * figure typed below nought instead of making it positive. Invented: the counter's discount box holds -50 meaning "no discount": before,
     * the ticket was 50.00 less; now the ticket waits with the reason. A percent of the lines is still read ("10%" of 2,500.00 is 250.00).
     */
    @Test fun `a discount or a drawer figure typed below nought is refused`() {
        assertNull(Calc.evalDiscount("-50", 2_500.0))
        assertNull(Calc.evalDiscount("\u221250", 2_500.0))
        assertEquals(250.0, Calc.evalDiscount("10%", 2_500.0)!!, 0.0)
        assertEquals(50.0, Calc.evalDiscount("50", 2_500.0)!!, 0.0)
        assertEquals(0.0, Calc.evalDiscount("0", 2_500.0)!!, 0.0)
        assertNull(Calc.figure("-500"))
        assertEquals(0.0, Calc.figure("0")!!, 0.0)                      // an empty drawer is a true nought
        assertEquals(1_250.5, Calc.figure("1,250.50")!!, 0.0)
        assertEquals(27_628.0, Calc.figure("7926-35554")!!, 0.0)         // a sum typed backwards is its difference, as evalAmount reads it
        assertNull(Calc.figure("abc"))
    }
}
