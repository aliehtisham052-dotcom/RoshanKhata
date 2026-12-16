// Plan item 5B, batch B9, domains B and D: F45 (a ticket's money shared over its lines), F55 (the unit contract: packs and other units),
// F56 (the cost of one unit of a product) and F57 (the cost of one sold line, the one rule, here through Cost.forSale). F15 and F57 through the
// two screens' own readers are in CostSameRuleFiguresTest; F16 (a counter line's cost rate) is the same rule through `Counter.costOf`, tested
// with a book in AnswerFiguresStockCostTest. Plain Kotlin, no book, no Room.
//
// The figures were NOT worked out by hand and NOT read from the code under test: a separate python replay (fractions for the largest-remainder
// split, decimals for the average cost, half up to the stated places) was run over these invented rows and its numbers are written here.
package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CostRuleFiguresTest {

    private val day = 24L * 60 * 60 * 1000
    private val today = 1_797_379_200_000L          // 16 Dec 2026, 00:00 UTC
    private fun ago(n: Int) = today - n * day + 10 * 60 * 60 * 1000

    // ------------------------------------------------------------------------------------------------ F45

    /** Three lines of 1,000.00 less a ticket discount of 100.00: 2,900.00 in coins is 290,000; 96,666.67 each is 96,667, 96,667 and 96,666: the lines add up to the ticket. */
    @Test
    fun aTicketsMoneyIsCutOverItsLinesByTheLargestRemainderAndAddsUpToTheTicket() {
        assertEquals(listOf(96_667L, 96_667L, 96_666L), TicketSpread.split(290_000, listOf(100_000, 100_000, 100_000)))
        assertEquals("a tie goes to the earlier line", listOf(34L, 33L, 33L), TicketSpread.split(100, listOf(1, 1, 1)))
        assertEquals(listOf(333L, 333L, 334L), TicketSpread.split(1_000, listOf(333, 333, 334)))
        assertEquals("one coin over four equal lines: the first line takes it", listOf(1L, 0L, 0L, 0L), TicketSpread.split(1, listOf(5, 5, 5, 5)))
        val weights = listOf(12_050L, 3_000L, 999L, 40_001L, 7L)
        assertEquals(listOf(11_677L, 2_907L, 968L, 38_762L, 7L), TicketSpread.split(54_321, weights))
        assertEquals("the shares add up to the ticket, to the coin", 54_321L, TicketSpread.split(54_321, weights).sum())
        assertEquals(listOf(0L, 0L), TicketSpread.split(0, listOf(3, 4)))

        // Ali's ticket: 2 x 1,000.00, 1 x 333.33 and 3 x 250.10 is 3,083.63; Rs 150.05 off leaves 2,933.58, shared by what each line is worth.
        val lines = listOf(200_000L, 33_333L, 75_030L)
        val shares = TicketSpread.shares(lines.sum() - 15_005, lines)!!
        assertEquals(listOf(190_268L, 31_711L, 71_379L), shares)
        assertEquals(293_358L, shares.sum())
        assertEquals("a share as a figure of the shop's coin", 1_902.68, TicketSpread.figure(shares[0], 2), 0.0)
        assertNull("nothing to share over", TicketSpread.shares(100, listOf(0, 0)))
        assertNull("a negative weight is no sound ticket", TicketSpread.shares(100, listOf(5, -1)))
        assertNull(TicketSpread.shares(-1, listOf(5)))
        assertNull(TicketSpread.shares(100, emptyList()))
    }

    /** A khata entry over its goods: an amount under the goods is a discount cut over them; an amount over leaves each its worth and the rest as one line. */
    @Test
    fun aKhataEntryIsCutOverItsGoodsOrLeavesTheRestOnALineOfNoItem() {
        val worths = listOf(50_000L, 30_000L, 20_000L)
        val under = TicketSpread.cut(90_000, worths)
        assertEquals(listOf(45_000L, 27_000L, 18_000L), under.shares); assertEquals(0L, under.rest); assertTrue(under.discounted)
        val over = TicketSpread.cut(130_000, worths)
        assertEquals(worths, over.shares); assertEquals(30_000L, over.rest); assertFalse(over.discounted)
        val exact = TicketSpread.cut(100_000, worths)
        assertEquals(worths, exact.shares); assertEquals(0L, exact.rest); assertFalse(exact.discounted)
    }

    // ------------------------------------------------------------------------------------------------ the invented products

    private fun product(
        id: Long, name: String, unit: String?, cost: Double? = null, packUnit: String? = null, packSize: Double? = null,
        salePrice: Double? = null, packPrice: Double? = null
    ) = Product(
        id = id, name = name, nameKey = name.lowercase(), normalisedName = name.lowercase(), defaultUnit = unit,
        costPrice = cost, packUnit = packUnit, packSize = packSize, salePrice = salePrice, packPrice = packPrice
    )

    /** Urea in bags, no cost written: its cost is the average of what was bought. */
    private val urea = product(1, "Urea", "bag")
    private val ureaBought = listOf(
        Cost.Dated(10.0, "bag", 4_000.00, ago(50)), Cost.Dated(20.0, "bag", 4_300.50, ago(20)), Cost.Dated(5.0, "bag", 4_500.00, ago(5))
    )

    /** Maize seed counted in kg, also bought in a bag of 20 kg. */
    private val seed = product(2, "Maize Hybrid", "kg", packUnit = "bag", packSize = 20.0, salePrice = 190.0, packPrice = 3_700.0)

    /** A spray whose cost the owner wrote: nothing else is read. */
    private val spray = product(3, "Karate 1L", "bottle", cost = 850.00)

    // ------------------------------------------------------------------------------------------------ F55

    /** The unit contract: one stated pack, nothing guessed; a unit is the same unit in any case or language; a quantity keeps six places. */
    @Test
    fun aPackIsTheOnlyConversionAndAMixedUnitIsNeverGuessed() {
        assertEquals("2.5 bags are 50 kg", 50.0, Units.toBase(seed, 2.5, "bag").first, 0.0)
        assertEquals("kg", Units.toBase(seed, 2.5, "bag").second)
        assertEquals("a line in the own unit is as written", 7.0, Units.toBase(seed, 7.0, "kg").first, 0.0)
        assertEquals("50 kg are 2.5 bags", 2.5, Units.fromBase(seed, 50.0, "bag"), 0.0)
        assertEquals("a bag of 20 kg has the factor 20", 20.0, Units.factor(seed, "bag"), 0.0)
        assertEquals("any other unit has the factor 1: it is left as written", 1.0, Units.factor(seed, "litre"), 0.0)
        assertTrue(Units.isPack(seed, "Bag"))
        assertFalse("a product with no pack has none", Units.hasPack(urea))
        assertTrue("KG and kg are one unit", Units.agree("KG", "kg"))
        assertFalse("a kilo is not a bag", Units.agree("kg", "bag"))
        assertTrue("a missing unit disagrees with nothing", Units.agree(null, "bag"))
        assertEquals("a quantity keeps six places, half up", 0.123457, Units.roundQty(0.1234565), 0.0)
        assertEquals(0.123456, Units.roundQty(0.1234564), 0.0)
        // The rate of a bag: the pack price where one is set (3,700.00), else the unit's rate times the size (190 x 20 = 3,800.00).
        assertEquals(3_700.0, Units.rateFor(seed, "bag", 190.0), 0.0)
        assertEquals(190.0, Units.rateFor(seed, "kg", 190.0), 0.0)
        assertEquals(3_800.0, Units.rateFor(product(4, "Bone meal", "kg", packUnit = "bag", packSize = 20.0), "bag", 190.0), 0.0)
    }

    // ------------------------------------------------------------------------------------------------ F56

    /** The cost of one unit: the owner's own figure, else the weighted average of every purchase, else the newest rate that can be said. */
    @Test
    fun theCostOfOneUnitIsTheOwnersFigureElseTheWeightedAverageElseTheNewestRate() {
        // Urea: (10 x 4,000.00 + 20 x 4,300.50 + 5 x 4,500.00) / 35 = 148,510.00 / 35 = 4,243.142857 to six places.
        val purchases = ureaBought.map { it.asPurchase() }
        assertEquals(4_243.142857, Cost.roundRate(Cost.average(urea, purchases)!!), 0.0)
        assertEquals("the owner's cost beats every purchase", 850.0, Cost.rule(spray, { purchases }, { purchases })!!, 0.0)
        assertEquals(4_243.142857, Cost.roundRate(Cost.rule(urea, { purchases }, { purchases })!!), 0.0)
        // Seed: 2 bags at 3,000.00 (40 kg) and 100 kg at 160.00: (6,000 + 16,000) / 140 kg = 157.142857 a kg, and 3,142.857143 a bag.
        val seedBought = listOf(Cost.Purchase(2.0, "bag", 3_000.00), Cost.Purchase(100.0, "kg", 160.00))
        val perKg = Cost.average(seed, seedBought)!!
        assertEquals(157.142857, Cost.roundRate(perKg), 0.0)
        assertEquals("a sale in kg", 157.142857, Cost.forUnit(seed, "kg", perKg)!!, 0.0)
        assertEquals("a sale in the bag costs its size times the kilo's", 3_142.857143, Cost.forUnit(seed, "bag", perKg)!!, 0.0)
        assertNull("a line in a unit that does not convert has no cost, never the kilo's", Cost.forUnit(seed, "litre", perKg))
        assertNull("nothing known", Cost.forUnit(seed, "kg", null))
        // Only the bag purchase: 6,000.00 / 40 kg = 150.00 a kg, and the newest-rate step says the same through the pack (3,000.00 / 20).
        assertEquals(150.0, Cost.average(seed, seedBought.take(1))!!, 0.0)
        assertEquals(150.0, Cost.lastInOwnUnit(seed, seedBought.take(1))!!, 0.0)
        // A product that names no unit of its own and is bought in two units has no average: bags and kilos are never averaged together.
        val loose = product(5, "Loose feed", null)
        assertNull(Cost.average(loose, listOf(Cost.Purchase(10.0, "bag", 100.0), Cost.Purchase(10.0, "kg", 5.0))))
        // A purchase in a carton the app cannot turn into bottles is left out, not guessed.
        val bottle = product(6, "Spray B", "bottle")
        assertNull(Cost.average(bottle, listOf(Cost.Purchase(2.0, "carton", 4_800.0))))
        assertNull(Cost.lastInOwnUnit(bottle, listOf(Cost.Purchase(2.0, "carton", 4_800.0))))
        // A line with no quantity or a negative rate is not counted.
        assertEquals(100.0, Cost.average(bottle, listOf(Cost.Purchase(0.0, "bottle", 9_999.0), Cost.Purchase(3.0, "bottle", -1.0), Cost.Purchase(4.0, "bottle", 100.0)))!!, 0.0)
        // The money of a quantity is one product rounded once: 0.1 kg at 0.35 is 0.04 (not 0.03); a shelf below nothing is worth nothing.
        assertEquals(0.04, Cost.value(0.1, 0.35), 0.0)
        assertEquals("12.5 bags at 4,243.142857", 53_039.29, Cost.value(12.5, 4_243.142857), 0.0)
        assertEquals(0.0, Cost.value(-3.0, 4_243.142857), 0.0)
    }

    // ------------------------------------------------------------------------------------------------ F57 and F15

    /** One sold line costs what the rule says on the day of the sale: only purchases on or before it, whatever the report asking. */
    @Test
    fun aSoldLinesCostIsTheRuleOnTheDayOfTheSale() {
        // The lots were bought 50, 20 and 5 days ago; a sale reads only the lots dated on or before its own day.
        assertEquals("sold 10 days ago: (40,000 + 86,010) / 30 = 4,200.333333", 4_200.333333, Cost.forSale(urea, ago(10), "bag", ureaBought)!!, 0.0)
        assertEquals("sold 2 days ago: all three lots, 4,243.142857", 4_243.142857, Cost.forSale(urea, ago(2), "bag", ureaBought)!!, 0.0)
        assertEquals("sold 30 days ago: only the first lot, 4,000.00", 4_000.0, Cost.forSale(urea, ago(30), "bag", ureaBought)!!, 0.0)
        assertNull("sold before anything was bought: nobody can know", Cost.forSale(urea, ago(60), "bag", ureaBought))
        assertEquals("the owner's figure needs no purchase", 850.0, Cost.forSale(spray, ago(60), "bottle", emptyList())!!, 0.0)
        assertNull("a unit the cost is not per", Cost.forSale(urea, ago(2), "kg", ureaBought))
    }
}
