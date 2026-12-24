package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.screens.CountDraft
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A shelf is as it was COUNTED, less what was sold since (BC-3422, R6b-06; phone and computer, one rule): oil counted at ten
 * as the book has it, two sold at eleven and Save at noon wrote +2, and the book said 10 where 8 stand. Invented goods.
 */
class CountWhileSellingTest {
    private fun book(body: suspend (KhataDao, Long) -> Unit) = moneyBook { dao, _ ->
        val oil = dao.product("Oil", unit = "bottle")
        dao.adjustStock(oil, 10.0, AdjustReason.OTHER, null)
        body(dao, oil)
    }

    private suspend fun KhataDao.sell(id: Long, n: Double) {
        postSale(Sale(subtotal = n * 500, grandTotal = n * 500, paidTotal = n * 500),
            listOf(SaleItem(saleId = 0, productId = id, itemName = "Oil", quantity = n, unit = "bottle", rate = 500.0)),
            listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = n * 500)))
    }

    private suspend fun KhataDao.onHand(id: Long) = Stock.of(this).first { it.productId == id }.onHand

    private suspend fun KhataDao.now(d: CountDraft) = Stock.of(this).let { d.update(it, StockCount.moved(this, it)) }

    private suspend fun KhataDao.save(d: CountDraft) = recordCount(d.counts(), null, movedThen = d.movedThen())

    @Test
    fun `what is sold after the shelf was counted stays sold`() = book { dao, oil ->
        val d = CountDraft.open(dao)
        d.lines.single().counted = "10"
        dao.sell(oil, 2.0)
        dao.now(d)
        assertEquals("the book beside the count is that of its moment", 10.0, d.lines.single().book!!, 0.0)
        assertEquals("nothing was wrong on the shelf", 0, dao.save(d))
        assertEquals(8.0, dao.onHand(oil)!!, 0.0)
    }

    @Test
    fun `a real shortage is written once, and what came in since stays`() = book { dao, oil ->
        val d = CountDraft.open(dao)
        dao.sell(oil, 1.0)
        dao.now(d)
        assertEquals("a shelf not counted yet shows the book of now", 9.0, d.lines.single().book!!, 0.0)
        d.lines.single().counted = "7"          // two are missing
        dao.sell(oil, 3.0)
        dao.adjustStock(oil, 5.0, AdjustReason.OTHER, null)
        assertEquals(1, dao.save(d))
        assertEquals("7 counted, 3 sold, 5 came in", 9.0, dao.onHand(oil)!!, 0.0)
        val row = dao.allAdjustmentsForBackup().single { it.reason == AdjustReason.COUNT }
        assertEquals(listOf(-2.0, 9.0, 7.0), listOf(row.quantity, row.bookQty, row.countedQty))
    }

    @Test
    fun `two people counting one shelf correct it once`() = book { dao, oil ->
        val a = CountDraft.open(dao); val b = CountDraft.open(dao)
        a.lines.single().counted = "8"; b.lines.single().counted = "8"
        assertEquals(1, dao.save(a))
        dao.sell(oil, 1.0)
        assertEquals(0, dao.save(b))
        assertEquals(7.0, dao.onHand(oil)!!, 0.0)
    }

    @Test
    fun `the moment of the count comes back with a form Android had closed`() = book { dao, oil ->
        val d = CountDraft.open(dao)
        d.lines.single().counted = "10"
        val kept = d.snapshot()
        dao.sell(oil, 2.0)
        val back = CountDraft.open(dao)
        assertEquals(1, back.restore(kept))
        assertEquals("10", back.lines.single().counted)
        assertEquals(0, dao.save(back))
        assertEquals(8.0, dao.onHand(oil)!!, 0.0)
        // One kept by the version before has no moment: as of now.
        val old = CountDraft.open(dao)
        assertEquals(1, old.restore(listOf("", "$oil=6")))
        assertEquals("6", old.lines.single().counted)
        assertEquals(1, dao.save(old))
        assertEquals(6.0, dao.onHand(oil)!!, 0.0)
    }
}
