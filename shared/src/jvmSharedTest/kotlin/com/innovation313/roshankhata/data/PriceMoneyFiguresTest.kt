package com.innovation313.roshankhata.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Plan item 5B, batch B9: the figures that belong to no table and no screen, held to numbers worked out in python with decimals, never by hand
 * and never read from the code: F52 (the money contract: [Money.round], [Money.minor], [Money.same], [Money.percentOf], half a coin is nothing) and
 * F66 to F69 (the price formulas of [PriceMath], the ones the assistant's worked example and its profit "why" read). Invented figures: the goods of
 * the invented shop (a bag of Urea at 4,200.33 cost sold at 4,500.00). A pure rule: it runs in the shared harness, no database.
 */
class PriceMoneyFiguresTest {

    private var kept: String = "Rs"

    @Before
    fun rupees() {
        kept = Currency.symbol
        Currency.symbol = "Rs"
    }

    @After
    fun back() {
        Currency.symbol = kept
    }

    /** F52: the decimal text of the number is rounded half up to the shop's decimals, the way a person rounds; a tie is never sent to the even digit. */
    @Test
    fun theMoneyContractRoundsTheDecimalTextHalfUpToTheShopsCoin() {
        // python Decimal(repr(x)).quantize(..., ROUND_HALF_UP)
        assertEquals(1.01, Money.round(1.005, 2), 0.0)
        assertEquals(2.68, Money.round(2.675, 2), 0.0)
        assertEquals(0.29, Money.round(0.285, 2), 0.0)
        assertEquals(1234.57, Money.round(1234.565, 2), 0.0)
        assertEquals("away from nought: a tie of a negative is the bigger size", -1.01, Money.round(-1.005, 2), 0.0)
        assertEquals("a shop with no decimals", 1.0, Money.round(0.5, 0), 0.0)
        assertEquals(3.0, Money.round(2.5, 0), 0.0)
        assertEquals("a shop with three decimals", 1.001, Money.round(1.0005, 3), 0.0)
        assertEquals("0.1 + 0.2 is 0.3 to the coin", 0.3, Money.round(0.1 + 0.2, 2), 0.0)
        assertTrue(Money.round(Double.NaN).isNaN())
        assertEquals(Double.POSITIVE_INFINITY, Money.round(Double.POSITIVE_INFINITY), 0.0)
        // the smallest coin as a whole number, and two sums are the same amount when these agree
        assertEquals(123_457L, Money.minor(1234.565, 2))
        assertEquals(101L, Money.minor(1.005, 2))
        assertEquals(-101L, Money.minor(-1.005, 2))
        assertTrue(Money.same(0.1 + 0.2, 0.3))
        assertFalse(Money.same(0.30, 0.31))
        // a percent of a base, worked in decimals and rounded once: 10% of 333.30 is 33.33, of 333.35 is 33.335 so 33.34
        assertEquals(33.33, Money.percentOf(333.3, 10.0, 2), 0.0)
        assertEquals(33.34, Money.percentOf(333.35, 10.0, 2), 0.0)
        assertEquals(125.0, Money.percentOf(1_000.0, 12.5, 2), 0.0)
    }

    /** F52: half the coin is the line, and nothing under it is an amount owed: 0.005 is a debt, 0.0049 is a settled account. */
    @Test
    fun halfACoinIsTheLineBetweenNothingAndAnAmount() {
        assertEquals(0.005, Money.halfCoin, 0.0)
        assertTrue(Money.isPositive(0.005))
        assertFalse(Money.isPositive(0.0049))
        assertTrue(Money.isNegative(-0.005))
        assertFalse(Money.isNegative(-0.0049))
        assertTrue(Money.isZero(0.0049))
        assertTrue(Money.isZero(-0.0049))
        assertTrue("residue of 0.1 + 0.2 - 0.3 is nothing", Money.isZero(0.1 + 0.2 - 0.3))
        assertTrue(Money.isNotZero(0.005))
    }

    /** F66 and F67: the margin is the share of the sale price, the markup the share of the cost; both worked in decimals (python, 16 digits). */
    @Test
    fun marginAndMarkupAreTheProfitOverTheSalePriceAndOverTheCost() {
        // Urea: cost 4,200.33, sold at 4,500.00: profit 299.67
        assertEquals(6.659333333333333, PriceMath.marginPercent(4_200.33, 4_500.00)!!, 1e-12)
        assertEquals(7.134439436901386, PriceMath.markupPercent(4_200.33, 4_500.00)!!, 1e-12)
        assertEquals(299.67, PriceMath.profit(4_200.33, 4_500.00)!!, 0.0)
        // Seed: cost 3,987.65, sold at 4,200.50: profit 212.85
        assertEquals(5.067253898345435, PriceMath.marginPercent(3_987.65, 4_200.50)!!, 1e-12)
        assertEquals(5.337730242122553, PriceMath.markupPercent(3_987.65, 4_200.50)!!, 1e-12)
        assertEquals(212.85, PriceMath.profit(3_987.65, 4_200.50)!!, 0.0)
        // Spray: cost 850.00, sold at 1,100.00
        assertEquals(22.72727272727273, PriceMath.marginPercent(850.0, 1_100.0)!!, 1e-12)
        assertEquals(29.41176470588235, PriceMath.markupPercent(850.0, 1_100.0)!!, 1e-12)
        // shown to two decimals, half up, as the cards write it (python quantize)
        assertEquals(6.66, Money.round(PriceMath.marginPercent(4_200.33, 4_500.00)!!, 2), 0.0)
        assertEquals(7.13, Money.round(PriceMath.markupPercent(4_200.33, 4_500.00)!!, 2), 0.0)
        assertEquals(5.07, Money.round(PriceMath.marginPercent(3_987.65, 4_200.50)!!, 2), 0.0)
        assertEquals(22.73, Money.round(PriceMath.marginPercent(850.0, 1_100.0)!!, 2), 0.0)
        assertEquals(29.41, Money.round(PriceMath.markupPercent(850.0, 1_100.0)!!, 2), 0.0)
        // a loss: sold at 800.00 what cost 1,000.00
        assertEquals(-25.0, PriceMath.marginPercent(1_000.0, 800.0)!!, 1e-12)
        assertEquals(-20.0, PriceMath.markupPercent(1_000.0, 800.0)!!, 1e-12)
        assertEquals(-200.0, PriceMath.profit(1_000.0, 800.0)!!, 0.0)
        // no margin on a sale at nothing, no markup on a cost of nothing, no figure for a negative or an infinite one
        assertNull(PriceMath.marginPercent(100.0, 0.0))
        assertNull(PriceMath.markupPercent(0.0, 100.0))
        assertNull(PriceMath.marginPercent(-1.0, 100.0))
        assertNull(PriceMath.markupPercent(100.0, Double.POSITIVE_INFINITY))
    }

    /** F68 and F69: what one unit leaves, and the whole units to sell to cover the fixed costs, a part of a unit rounded UP. */
    @Test
    fun contributionAndBreakEvenAreWhatOneUnitLeavesAndHowManyCoverTheFixedCosts() {
        assertEquals(299.67, PriceMath.contribution(4_500.0, 4_200.33)!!, 0.0)
        // 45,000.00 of fixed costs over 299.67 a bag: 150.1651816998699, so 151 whole bags
        val bags = PriceMath.breakEvenUnits(45_000.0, 4_500.0, 4_200.33)!!
        assertEquals(150.1651816998699, bags.exact, 1e-12)
        assertEquals(151L, bags.whole)
        // 18,000 over 80 is exactly 225: no part of a unit, so no extra one
        val exact = PriceMath.breakEvenUnits(18_000.0, 100.0, 20.0)!!
        assertEquals(225.0, exact.exact, 0.0)
        assertEquals(225L, exact.whole)
        // 1,000 over 30 is 33.33: 34
        assertEquals(34L, PriceMath.breakEvenUnits(1_000.0, 100.0, 70.0)!!.whole)
        // 250,000.50 over 250.00 is 1,000.002: 1,001 (a part of a unit is not sold)
        val spray = PriceMath.breakEvenUnits(250_000.50, 1_100.0, 850.0)!!
        assertEquals(1_000.002, spray.exact, 1e-9)
        assertEquals(1_001L, spray.whole)
        // never breaks even at or under the variable cost; the loss per unit is kept as a negative contribution
        assertNull(PriceMath.breakEvenUnits(1_000.0, 70.0, 70.0))
        assertNull(PriceMath.breakEvenUnits(1_000.0, 60.0, 70.0))
        assertEquals(-10.0, PriceMath.contribution(60.0, 70.0)!!, 0.0)
        assertNotNull(PriceMath.breakEvenUnits(0.0, 100.0, 70.0))
        assertEquals(0L, PriceMath.breakEvenUnits(0.0, 100.0, 70.0)!!.whole)
    }
}
