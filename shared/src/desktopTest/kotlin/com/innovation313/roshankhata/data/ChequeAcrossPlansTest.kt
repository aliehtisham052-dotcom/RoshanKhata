package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** One cheque pays one plan's worth (A-11, 22 Dec 2026): 800 against two plans of 1,000 was taken off both, and 2,000 coming in
 * read 1,200. */
class ChequeAcrossPlansTest {

    private fun plan(left: Double, due: Long?) = CashFlow.Plan(7, "Kamran Test", left, null, due)
    private fun coming(cheque: Double, vararg plans: CashFlow.Plan) =
        CashFlow.items(plans.toList(), listOf(CashFlow.Cheque(7, "Kamran Test", cheque, 500, true)), emptyList(), emptyList(), emptyMap()).first

    @Test
    fun `an 800 cheque and two plans of 1,000`() {
        val items = coming(800.0, plan(1_000.0, 2_000), plan(1_000.0, 1_000))
        assertEquals(2_000.0, items.sumOf { it.amount }, 0.0)
        assertEquals("the plan due first is the one it pays", listOf(1_000L to 200.0, 2_000L to 1_000.0), items.filter { it.kind == CashFlow.Kind.PLAN }.map { it.date to it.amount })
    }

    @Test
    fun `a cheque larger than one plan goes on to the next`() {
        val items = coming(1_300.0, plan(1_000.0, 1_000), plan(1_000.0, 2_000))
        assertEquals(listOf(700.0), items.filter { it.kind == CashFlow.Kind.PLAN }.map { it.amount })
        assertEquals(2_000.0, items.sumOf { it.amount }, 0.0)
    }

    @Test
    fun `what is due on the thirtieth day is in the next thirty`() {
        val today = DayMath.startOfDay(MONEY_DAY)
        val last = DaySpans.dayStartAfter(today, 31) - 1
        val items = listOf(CashFlow.Item(last, 7, "Kamran Test", 500.0, CashFlow.Kind.HARVEST), CashFlow.Item(last + 1, 7, "Kamran Test", 90.0, CashFlow.Kind.HARVEST))
        assertEquals(500.0, CashFlow.outlook(items, 0, today, 30).coming, 0.0)
    }
}
