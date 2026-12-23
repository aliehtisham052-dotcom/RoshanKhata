package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Goods on a khata sale whose own money is not written, or is nought (BC-2623, 23 Dec 2026): Insights and the sales report say one gross.
 * Two bags at 4,500 cost 4,000 each: 1,000. A cup beside them cost 200.
 */
class KhataGoodsWithNoMoneyTest {

    private val from = MONEY_DAY - 1_000
    private val to = MONEY_DAY + 1_000

    private fun sold(amount: Double, gross: Double, net: Double?, items: suspend KhataDao.() -> List<EntryItem>) = moneyBook { dao, _ ->
        dao.gave(dao.party("Hina Test"), amount, items = dao.items())
        val report = SalesReport.compute(dao, from, to)
        assertEquals("Insights", gross, Profit.between(dao, from, to).grossProfit, 0.001)
        assertEquals("the sales report", gross, report.grossProfit, 0.001)
        if (net == null) assertEquals("no net while a cost is not said", null, report.netOrNull) else assertEquals(net, report.netOrNull!!, 0.001)
    }

    private suspend fun KhataDao.bags(rate: Double?) = goods("Demo Bag", 2.0, rate, product("Demo Bag", 4_000.0))
    private suspend fun KhataDao.cup(rate: Double?) = goods("Demo Cup", 1.0, rate, product("Demo Cup", 200.0))

    /** The form has no "free" tick any more: a rate of 0 is how free goods are written, and they cost the shop what they cost. */
    @Test
    fun `a cup at a rate of nought takes its cost off the profit`() = sold(9_000.0, 800.0, 800.0) { listOf(bags(4_500.0), cup(0.0)) }

    @Test
    fun `a cup marked free takes its cost off too`() = sold(9_000.0, 800.0, 800.0) { listOf(bags(4_500.0), cup(null).copy(isBonus = true)) }

    @Test
    fun `a cup with no rate is not said, and the net waits for it`() = sold(9_000.0, 1_000.0, null) { listOf(bags(4_500.0), cup(null)) }

    /** One line of goods and an amount: the amount is the goods', so both pages know the profit (Insights said none before). */
    @Test
    fun `one line with no rate earns the entry's own amount`() = sold(9_000.0, 1_000.0, 1_000.0) { listOf(bags(null)) }

    /** 1,000 for two goods with no rates, costs 8,000 and 200: the sales report said a loss of 8,200, their cost against none of their money. */
    @Test
    fun `two lines with no rate have no profit said`() = sold(1_000.0, 0.0, null) { listOf(bags(null), cup(null)) }
}
