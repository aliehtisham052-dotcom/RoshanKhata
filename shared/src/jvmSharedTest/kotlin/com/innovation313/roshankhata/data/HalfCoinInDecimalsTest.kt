package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * BC-2791 (23 Dec 2026): a line's cost and its tax are multiplied in decimals, as its price is. As a product of Doubles
 * 0.75 x 10.10 is 7.574999999999999, so the cost of three quarters of a bag was 7.57 and not 7.58; the shop's profit read a coin high.
 */
class HalfCoinInDecimalsTest {

    private fun sold(q: Double, cost: Double) = SoldLine(saleId = 1, timestamp = 0, customerName = null, createdBy = null, taxPercent = null, productId = 1,
        itemName = "Demo Seed", category = null, quantity = q, unit = "bag", rate = 20.0, discount = 0.0, costRate = cost)

    private fun back(q: Double, before: Double, cost: Double) = ReturnedLine(quantity = q, soldQuantity = 0.75, rate = 20.0, discount = 0.0, costRate = cost,
        taxAmount = null, taxIncluded = null, saleSubtotal = null, saleDiscount = null, backBefore = before)

    @Test
    fun `three quarters of a bag cost their half coin`() {
        assertEquals(7.58, sold(0.75, 10.10).cost!!, 0.0)
        assertEquals("the same line, back whole", 7.58, back(0.75, 0.0, 10.10).cost!!, 0.0)
        assertEquals("and back in three parts", 7.58, LineMath.round((0..2).sumOf { back(0.25, it * 0.25, 10.10).cost!! }), 0.0)
    }

    @Test
    fun `a cost is what a price of the same rate would come to`() {
        for (quarter in 1..20) for (coins in 1_000..4_000 step 7) {
            val q = quarter * 0.25; val rate = coins / 100.0
            assertEquals("$q x $rate", LineMath.lineTotal(q, rate)!!, sold(q, rate).cost!!, 0.0)
        }
    }

    /** 850.00 of a ticket of 1,200.00 less 10.00, at 18%: 850 x 1,190 / 1,200 x 18% is 151.725, so 151.73. */
    @Test
    fun `a line's tax keeps its half coin through the ticket's discount`() {
        fun line(rate: Double, inside: Boolean? = null) = SaleItem(saleId = 0, itemName = "Demo Seed", quantity = 1.0, unit = "bag", rate = rate, taxRate = 18.0, taxIncluded = inside)
        assertEquals(151.73, SaleMath.lineTaxes(listOf(line(850.0), line(350.0)), 10.0, null)[0], 0.0)
        for (w in 100..2_000 step 50) for (rest in 50..500 step 75) for (off in 0..90 step 10) for (inside in listOf(true, null)) {
            val exact = BigDecimal(w).multiply(BigDecimal(w + rest - off)).multiply(BigDecimal(18))
                .divide(BigDecimal(w + rest).multiply(BigDecimal(if (inside == true) 118 else 100)), 2, RoundingMode.HALF_UP).toDouble()
            assertEquals("$w beside $rest less $off, inside=$inside", exact, SaleMath.lineTaxes(listOf(line(w.toDouble(), inside), line(rest.toDouble(), inside)), off.toDouble(), null)[0], 0.0)
        }
    }
}
