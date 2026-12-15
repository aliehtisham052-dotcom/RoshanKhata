package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * BC-1052 / D15-01 (15 Dec 2026): the Plans row's progress bar (phone PlanAdapter, computer RecordsPanes, both read
 * [PlanProgress.percentPaid]) cut a binary quotient with toInt, so 29 paid of 100 (0.28999… x 100 in binary) showed 28. It now
 * rounds half up in exact decimal arithmetic, reads 100 only when nothing is left and 0 only when nothing is paid. Expected values
 * are worked by hand, never read from the code under test. Invented figures.
 */
class PlanPercentTest {

    private fun row(paid: Double, total: Double) =
        PlanProgress(1, 1, "Imran Seeds", total, null, paid, null, null, false)

    @Test fun `the pairs the old bar showed one low now round to their own percent`() {
        assertEquals(29, PlanProgress.percentOf(29.0, 100.0))
        assertEquals(57, PlanProgress.percentOf(57.0, 100.0))
        assertEquals(29, PlanProgress.percentOf(580.0, 2_000.0))
        assertEquals(58, PlanProgress.percentOf(58.0, 100.0))
        assertEquals("the row reads the same function", 29, row(29.0, 100.0).percentPaid)
        // Every whole-percent pair of seven common totals: k% of the total is k, never k - 1 (the old bar missed 21 of them).
        for (total in listOf(100.0, 200.0, 500.0, 1_000.0, 2_000.0, 5_000.0, 10_000.0)) for (k in 1..99) {
            val paid = java.math.BigDecimal.valueOf(total).multiply(java.math.BigDecimal(k)).divide(java.math.BigDecimal(100)).toDouble()
            assertEquals("$paid of $total", k, PlanProgress.percentOf(paid, total))
        }
    }

    @Test fun `thirds round half up`() {
        assertEquals("1/3 is 33.33…", 33, PlanProgress.percentOf(1.0, 3.0))
        assertEquals("2/3 is 66.66…, rounds up", 67, PlanProgress.percentOf(2.0, 3.0))
        assertEquals("1,000.10 of 3,000.30 is a third", 33, PlanProgress.percentOf(1_000.10, 3_000.30))
        assertEquals("2,000.20 of 3,000.30 is two thirds", 67, PlanProgress.percentOf(2_000.20, 3_000.30))
        assertEquals("one half exactly: 0.5 percent rounds up", 1, PlanProgress.percentOf(1.0, 200.0))
        assertEquals("12.5 percent rounds up", 13, PlanProgress.percentOf(125.0, 1_000.0))
    }

    @Test fun `the ends`() {
        assertEquals("nothing paid", 0, PlanProgress.percentOf(0.0, 6_000.60))
        assertEquals("paid in full", 100, PlanProgress.percentOf(6_000.60, 6_000.60))
        assertEquals("1,250.10 + 2,500.20 is 3,750.2999… in binary: paid up all the same", 100, PlanProgress.percentOf(1_250.10 + 2_500.20, 3_750.30))
        assertEquals("paid more than agreed", 100, PlanProgress.percentOf(450.50, 400.0))
        assertEquals("a residue under half a paisa left is nothing left", 100, PlanProgress.percentOf(99.996, 100.0))
        assertEquals("99.6% paid, 0.40 left: never a full bar", 99, PlanProgress.percentOf(99.6, 100.0))
        assertEquals("0.1% paid: never an empty bar", 1, PlanProgress.percentOf(1.0, 1_000.0))
        assertEquals("a residue under half a paisa paid is nothing paid", 0, PlanProgress.percentOf(0.004, 100.0))
        assertEquals("no total", 0, PlanProgress.percentOf(50.0, 0.0))
        assertEquals("a minus total", 0, PlanProgress.percentOf(50.0, -10.0))
        assertEquals("a minus paid", 0, PlanProgress.percentOf(-5.0, 100.0))
        assertEquals("not a number", 0, PlanProgress.percentOf(Double.NaN, 100.0))
    }
}
