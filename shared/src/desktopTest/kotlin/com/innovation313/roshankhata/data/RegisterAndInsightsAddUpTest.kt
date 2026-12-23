package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

/**
 * "Sale" means two things (BC-2508, 23 Dec 2026): Sale Insights counts every "I gave" to a customer, the register only what had goods. The
 * owner's choice (23 Dec 2026): Insights names both parts beside each other, the register keeps its own total and says what it left out, and the register's total plus that part is Insights' total. Invented names and figures.
 */
class RegisterAndInsightsAddUpTest {
    private val from = MONEY_DAY - 1_000
    private val to = MONEY_DAY + 1_000

    private suspend fun register(dao: KhataDao) = dao.registerSales(from, to, "difference", "walk-in").sumOf { it.amount }
    private suspend fun addsUp(dao: KhataDao, count: Int, left: Double, register: Double) {
        val out = dao.amountOnlySalesBetween(from, to + 1)
        assertEquals("entries left out", count, out.count)
        assertEquals("their sum", left, out.total, 0.001)
        assertEquals("the register", register, register(dao), 0.001)
        assertEquals("the two make Insights' total", dao.salesTotalBetween(from, to + 1), register(dao) + out.total, 0.001)
    }

    @Test fun `every kind of entry a book has`() = moneyBook { dao, _ ->
        addsUp(dao, 0, 0.0, 0.0)
        assertFalse(dao.amountOnlySalesBetween(from, to + 1).any)
        val him = dao.party("Kamran Test"); val supplier = dao.party("Test Supplier Co.", customer = false); val gone = dao.party("Gone Test")
        val oil = dao.product("Demo Oil", 60.0)
        // Only amounts: two, the second on the register's very last moment.
        dao.gave(him, 2_000.0); dao.gave(him, 350.5, at = to)
        assertTrue("a register that says 0 says what it left out", dao.amountOnlySalesBetween(from, to + 1).any)
        addsUp(dao, 2, 2_350.5, 0.0)
        // Goods: one line written at a discount, two lines with a difference, a line with no quantity but a product.
        dao.gave(him, 90.0, items = listOf(goods("Demo Oil", 1.0, 100.0, oil)))
        dao.gave(him, 280.0, items = listOf(goods("Demo Oil", 1.0, 100.0, oil), goods("Demo Tea", 2.0, 100.0)))
        dao.gave(him, 40.0, items = listOf(EntryItem(entryId = 0, itemName = "Demo Oil", quantity = null, unit = null, rate = null, productId = oil)))
        addsUp(dao, 2, 2_350.5, 410.0)
        // A name with neither quantity nor product is an amount; two such names are in the register as their difference row.
        fun name(s: String) = EntryItem(entryId = 0, itemName = s, quantity = null, unit = null, rate = null)
        dao.gave(him, 15.0, items = listOf(name("something")))
        dao.gave(him, 25.0, items = listOf(name("this"), name("that")))
        addsUp(dao, 3, 2_365.5, 435.0)
        // In neither: a loan, an opening balance, a supplier's, money that came in, goods brought back, a binned entry, a binned account.
        dao.insertEntry(LedgerEntry(partyId = him, amount = 7_000.0, isGiven = true, entryNumber = "T-1", timestamp = MONEY_DAY, isQarzeHasna = true))
        dao.insertEntry(LedgerEntry(partyId = him, amount = 8_000.0, isGiven = true, entryNumber = "T-2", timestamp = MONEY_DAY, entryKind = EntryKind.OPENING))
        dao.gave(supplier, 9_000.0); dao.got(him, 500.0); dao.got(him, 100.0, items = listOf(goods("Demo Oil", 1.0, 100.0, oil)))
        dao.softDeleteEntry(dao.gave(him, 60.0)); dao.gave(gone, 70.0); dao.softDeleteParties(listOf(gone))
        dao.gave(him, 80.0, at = from - 1); dao.gave(him, 80.0, at = to + 1)
        addsUp(dao, 3, 2_365.5, 435.0)
    }

    @Test fun `counter tickets, their tax and discount, and a return paid back in cash`() = moneyBook { dao, _ ->
        val him = dao.party("Kamran Test"); val oil = dao.product("Demo Oil", 60.0)
        suspend fun ticket(who: Long?, paid: Double): Long = dao.postSale(
            Sale(partyId = who, customerName = who?.let { "Kamran Test" }, timestamp = MONEY_DAY, subtotal = 0.0, discountAmount = 50.0, taxPercent = 10.0, grandTotal = 0.0, paidTotal = 0.0),
            listOf(SaleItem(saleId = 0, productId = oil, itemName = "Demo Oil", quantity = 3.0, unit = "bag", rate = 100.0, costRate = 60.0),
                SaleItem(saleId = 0, itemName = "Demo Tea", quantity = 1.0, unit = "bag", rate = 50.0)),
            if (paid > 0.0) listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = paid)) else emptyList())
        // 350 less 50, and 10% on top: 330 each, one walk-in and one on his khata.
        val walkIn = ticket(null, 330.0); val his = ticket(him, 100.0)
        dao.gave(him, 1_000.0)
        addsUp(dao, 1, 1_000.0, 660.0)
        for ((sale, who) in listOf(walkIn to null, his to him)) {
            val line = dao.saleItems(sale).first { it.itemName == "Demo Oil" }
            val back = LineMath.round(ReturnMath.paidRate(dao.getSale(sale)!!, line))   // 100 less its share of the 50, and its 10%: 94.29
            dao.postReturn(SaleReturn(saleId = sale, partyId = who, total = 0.0, refundMethod = PaymentMethod.CASH, refundAmount = back, reason = "torn", timestamp = MONEY_DAY + 1),
                listOf(SaleReturnItem(returnId = 0, saleItemId = line.id, productId = oil, itemName = "Demo Oil", quantity = 1.0, unit = "bag", rate = 100.0)))
        }
        // The money handed back is an "I gave" of his with no goods: a refund, no sale, on either page.
        addsUp(dao, 1, 1_000.0, 660.0)
    }

    @Test fun `the Insights page names the part of its own month`() = moneyBook { dao, _ ->
        val him = dao.party("Kamran Test")
        dao.gave(him, 700.0); dao.gave(him, 300.0, items = listOf(goods("Demo Tea", 3.0, 100.0)))
        val page = Insights.thisMonth(dao, MONEY_DAY, TimeZone.getTimeZone("UTC"))
        assertEquals(1_000.0, page.thisMonthTotal, 0.0)
        assertEquals(AmountOnlySales(1, 700.0), page.amountOnly)
        // Two figures with two names (BC-2903): the first is the register's own total, and nothing written without goods is in it.
        assertEquals(300.0, page.goodsSales, 0.0)
        assertEquals(register(dao), page.goodsSales, 0.0)
    }
}
