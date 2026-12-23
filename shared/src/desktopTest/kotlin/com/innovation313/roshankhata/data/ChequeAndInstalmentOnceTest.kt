package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** A cheque already given is this instalment, not one more beside it (BC-2501, 23 Dec 2026). */
class ChequeAndInstalmentOnceTest {

    private fun plan(left: Double, each: Double?, due: Long) = CashFlow.Plan(7, "Kamran Test", left, each, due)
    private fun items(cheque: Double, vararg plans: CashFlow.Plan) =
        CashFlow.items(plans.toList(), listOf(CashFlow.Cheque(7, "Kamran Test", cheque, 500, true)), emptyList(), emptyList(), emptyMap()).first
    private fun plans(items: List<CashFlow.Item>) = items.filter { it.kind == CashFlow.Kind.PLAN }.map { it.date to it.amount }

    @Test
    fun `a cheque for the instalment leaves nothing of it`() {
        val all = items(2_000.0, plan(10_000.0, 2_000.0, 1_000))
        assertEquals(emptyList<Pair<Long, Double>>(), plans(all))
        assertEquals("2,000 is coming in, not 4,000", 2_000.0, all.sumOf { it.amount }, 0.0)
    }

    @Test
    fun `a smaller cheque leaves the rest of the instalment`() =
        assertEquals(listOf(1_000L to 1_500.0), plans(items(500.0, plan(10_000.0, 2_000.0, 1_000))))

    @Test
    fun `cheques for three instalments of one plan do not touch another plan`() =
        assertEquals(listOf(2_000L to 700.0), plans(items(6_000.0, plan(10_000.0, 2_000.0, 1_000), plan(5_000.0, 700.0, 2_000))))

    @Test
    fun `another customer's cheque is not his`() {
        val other = CashFlow.items(listOf(plan(10_000.0, 2_000.0, 1_000)), listOf(CashFlow.Cheque(8, "Hina Test", 2_000.0, 500, true)), emptyList(), emptyList(), emptyMap()).first
        assertEquals(listOf(1_000L to 2_000.0), plans(other))
    }
}
