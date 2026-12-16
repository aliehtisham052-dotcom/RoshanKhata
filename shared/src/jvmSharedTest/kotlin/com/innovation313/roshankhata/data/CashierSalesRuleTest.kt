package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * BC-1371 (16 Dec 2026, batch F3): the ONE rule for a cashier's sales, [CashierSales.merge], read by the assistant's "Sales by cashier" card
 * through [SalesReport.cashierTotals]; the Sales report's cashier rows group by the same [CashierSales.key]. Plain Kotlin: no book; the DAO's
 * part is held by AnswerFiguresStockCostTest (CI). Invented: Sana rang a walk-in ticket of 570.75 and wrote a khata sale of 1,200.00 for Ali
 * Raza; the owner rang 2 tickets of 2,550.00 and wrote a khata sale of 333.33. Python (decimals): Sana 2 sales of 1,770.75, the owner 3 of
 * 2,883.33, the day 4,654.08; the old card (tickets alone) said Sana 570.75.
 */
class CashierSalesRuleTest {

    @Test fun `a cashier's khata sales are added to his tickets, each sale once`() {
        val rows = CashierSales.merge(
            listOf(CashierTotal("Sana", 1, 570.75), CashierTotal(null, 2, 2_550.00)),
            listOf("Sana" to 1_200.00, null to 333.33)
        )
        assertEquals(listOf(CashierTotal(null, 3, 2_883.33), CashierTotal("Sana", 2, 1_770.75)), rows)
        assertEquals(4_654.08, Money.round(rows.sumOf { it.total }), 0.0)
    }

    @Test fun `a person with only khata sales has a row, and a blank or padded name is one person`() {
        val rows = CashierSales.merge(listOf(CashierTotal("Imran", 1, 100.10)), listOf("Imran " to 0.20, "Bushra" to 99.99, "" to 5.00, "  " to 5.00))
        assertEquals(listOf(CashierTotal("Imran", 2, 100.30), CashierTotal("Bushra", 1, 99.99), CashierTotal(null, 2, 10.00)), rows)
    }

    @Test fun `the owner is the empty key, and equal totals are ordered by name`() {
        assertEquals("", CashierSales.key(null))
        assertEquals("", CashierSales.key("   "))
        assertEquals("Sana", CashierSales.key(" Sana "))
        val rows = CashierSales.merge(emptyList(), listOf("Zubair" to 50.0, "Ahmed" to 50.0, null to 50.0))
        assertEquals(listOf(null, "Ahmed", "Zubair"), rows.map { it.cashier })
        assertEquals(emptyList<CashierTotal>(), CashierSales.merge(emptyList(), emptyList()))
    }
}
