// Plan item 5B, batch B9, domains B and D: F15 (the sales report's cost of a khata sale) and F57 (Insights' profit costs the same line): both read
// Cost.forSale, so one sale has one cost on the two screens (BC-261 fixed the old disagreement the formula book's F14/F15 note describes). Plain
// Kotlin, no book; it needs SalesReport.kt and Profit.kt, which the harness does not build, so CI is its first run. The figures come from the python
// replay of CostRuleFiguresTest (decimal average over the lots dated on or before the sale, six places, half up).
package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CostSameRuleFiguresTest {

    private val day = 24L * 60 * 60 * 1000
    private val today = 1_797_379_200_000L          // 16 Dec 2026, 00:00 UTC
    private fun ago(n: Int) = today - n * day + 10 * 60 * 60 * 1000

    private val urea = Product(id = 1, name = "Urea", nameKey = "urea", normalisedName = "urea", defaultUnit = "bag")
    private val ureaBought = listOf(
        Cost.Dated(10.0, "bag", 4_000.00, ago(50)), Cost.Dated(20.0, "bag", 4_300.50, ago(20)), Cost.Dated(5.0, "bag", 4_500.00, ago(5))
    )

    /** F15: the sales report's khata lines read that same rule: the line's cost rate is what [Cost.forSale] says, for each day. */
    @Test
    fun theSalesReportCostsAKhataSaleByTheSameRule() = runBlocking {
        fun row(entryId: Long, at: Long, qty: Double, rate: Double) = KhataSaleRow(
            entryId = entryId, timestamp = at, amount = qty * rate, partyName = "Ali", createdBy = null, itemName = "Urea",
            quantity = qty, unit = "bag", rate = rate, isBonus = false, productId = 1, category = null
        )
        val rows = listOf(row(1, ago(10), 4.0, 4_500.0), row(2, ago(2), 4.0, 4_500.0))
        val lines = KhataSales.lines(rows) { _ -> KhataSales.Shelf(urea, ureaBought) }
        val byEntry = lines.associateBy { -it.saleId }
        assertEquals(4_200.333333, byEntry.getValue(1).costRate!!, 0.0)
        assertEquals(4_243.142857, byEntry.getValue(2).costRate!!, 0.0)
        assertEquals("4 bags at 4,200.333333", 16_801.33, byEntry.getValue(1).cost!!, 0.0)
        assertEquals("4 bags at 4,243.142857", 16_972.57, byEntry.getValue(2).cost!!, 0.0)
        // F57: Insights' profit reads the same line through Profit.costFor and gets the same rate.
        val bought = ureaBought.mapIndexed { i, d -> Profit.PurchaseLine(i + 1L, 1, d.qty, d.unit, d.rate, d.boughtAt) }
        fun sale(at: Long) = Profit.SaleLine(1, "Urea", 4.0, "bag", 4_500.0, false, null, at, true, productUnit = "bag")
        assertEquals(4_200.333333, Profit.costFor(sale(ago(10)), mapOf(1L to bought))!!, 0.0)
        assertEquals(4_243.142857, Profit.costFor(sale(ago(2)), mapOf(1L to bought))!!, 0.0)
        assertNotNull(Profit.costFor(sale(ago(2)), mapOf(1L to bought)))
        assertNull("no product, no cost", Profit.costFor(sale(ago(2)).copy(productId = null), mapOf(1L to bought)))
    }
}
