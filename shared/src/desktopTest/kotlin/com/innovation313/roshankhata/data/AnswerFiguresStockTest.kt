// Plan item 5B, domain D (product/stock/expiry): F31 stock on hand (with F55's pack conversion), F32 stock value, F33 cover days,
// F53 what is left of a batch, F60 low stock. NOT RUN where it was written (Room needs Gradle): CI's :shared:desktopTest is its first
// run; a failure names the card, so read the answer code (AnswerFacts.goods, count, status) and Stock/Valuation/Fefo first.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The expected figures are worked out in the test from the rows it wrote, by whole-number or decimal arithmetic, never read from the
 * code under test. The shelf of a product is what came in on live supplier bills, plus what customers brought back, plus the signed
 * stock adjustments, less what left on customers' sales and on finished walk-in tickets; a binned entry or bill moves nothing.
 *
 * The invented shop (all names and figures made up):
 *  - Urea (bag, cost price 4,200): bills of 30 and 10 bags (and a third bill of 100 that is binned); sold 20 bags 45 days ago, 4 bags
 *    two days ago (and 2 more on an entry that is binned); 1 bag came back; 3 bags over the counter; 1 bag broken (adjustment -1).
 *    On the shelf: 40 + 1 - (20 + 4 + 3) - 1 = 13 (first written as 12, a slip in the sum: 41 - 27 - 1 is 13; CI run 49262106671).
 *  - Oil (bottle, a carton is 12 bottles): 2 cartons bought at 480 a carton, 5 bottles sold -> 24 - 5 = 19 bottles, 40 a bottle.
 *  - Seed (kg, no cost price): 100 bought at 10, 100 at 12, 50 sold -> 150 kg at the weighted 11 a kg.
 *  - Oversold (bag, cost 7): 2 bought, 5 sold -> -3, worth nothing (never a negative value).
 *  - Drip (kg): 0.1 and 0.2 bought, 0.3 sold -> nothing left (not 5e-17).
 *  - Zinc (kg, low level 5): 10 bought, 5 sold -> 5, AT its level: low. Brix (kg, level 5): 5.01 bought, none sold -> not low.
 *  - Mixed (bag, level 100): bought in bags and sold in kilos with no pack -> the shelf cannot be stated, so it is not "low".
 *  - Idle (kg, level 5): never traded -> 0 on the shelf, at or under its level.
 */
class AnswerFiguresStockTest : AnswerFigureBase() {

    private class Ids(
        val urea: Long, val oil: Long, val seed: Long, val oversold: Long, val drip: Long, val zinc: Long, val brix: Long,
        val mixed: Long, val idle: Long
    )

    private suspend fun bill(dao: KhataDao, supplier: Long, at: Long, items: List<BillItem>): Long {
        val id = dao.insertBill(SupplierBill(partyId = supplier, billNumber = "B-$at", totalAmount = 1.0, billDate = at, createdAt = at))
        items.forEach { dao.insertBillItem(it.copy(billId = id)) }
        return id
    }

    private fun bought(productId: Long, name: String, qty: Double, unit: String, rate: Double? = null, batch: String? = null, expiry: Long? = null) =
        BillItem(billId = 0, productName = name, quantity = qty, unit = unit, rate = rate, productId = productId, batchNumber = batch, expiryDate = expiry)

    private suspend fun seed(dao: KhataDao): Ids {
        val seeds = dao.insertParty(party("Seeds Co.", customer = false))
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001"))
        val urea = dao.insertProduct(product("Urea", "bag", cost = 4_200.0))
        val oil = dao.insertProduct(product("Oil", "bottle", packUnit = "carton", packSize = 12.0))
        val seed = dao.insertProduct(product("Seed", "kg"))
        val oversold = dao.insertProduct(product("Oversold", "bag", cost = 7.0))
        val drip = dao.insertProduct(product("Drip", "kg"))
        val zinc = dao.insertProduct(product("Zinc", "kg", level = 5.0))
        val brix = dao.insertProduct(product("Brix", "kg", level = 5.0))
        val mixed = dao.insertProduct(product("Mixed", "bag", level = 100.0))
        val idle = dao.insertProduct(product("Idle", "kg", level = 5.0))

        bill(dao, seeds, now - 50 * day, listOf(bought(urea, "Urea", 30.0, "bag", 4_000.0), bought(seed, "Seed", 100.0, "kg", 10.0)))
        bill(dao, seeds, now - 49 * day, listOf(bought(urea, "Urea", 10.0, "bag", 4_100.0), bought(seed, "Seed", 100.0, "kg", 12.0),
            bought(oil, "Oil", 2.0, "carton", 480.0), bought(oversold, "Oversold", 2.0, "bag"), bought(drip, "Drip", 0.1, "kg"),
            bought(drip, "Drip", 0.2, "kg"), bought(zinc, "Zinc", 10.0, "kg"), bought(brix, "Brix", 5.01, "kg"),
            bought(mixed, "Mixed", 10.0, "bag")))
        val binnedBill = bill(dao, seeds, now - 48 * day, listOf(bought(urea, "Urea", 100.0, "bag", 1.0)))
        dao.softDeleteBill(binnedBill, now)

        entry(dao, ali, 100.0, true, now - 45 * day, items = listOf(line(urea, "Urea", 20.0, "bag", 5.0)))
        entry(dao, ali, 400.0, true, now - 2 * day, items = listOf(line(urea, "Urea", 4.0, "bag", 100.0)))
        dao.softDeleteEntry(entry(dao, ali, 200.0, true, now - 2 * day, items = listOf(line(urea, "Urea", 2.0, "bag", 100.0))), now)
        entry(dao, ali, 100.0, false, now - day, items = listOf(line(urea, "Urea", 1.0, "bag", 100.0)))     // a bag came back
        walkIn(dao, now - day, listOf(soldLine(urea, "Urea", 3.0, "bag", 100.0)), paid = 300.0)
        dao.insertAdjustment(StockAdjustment(productId = urea, quantity = -1.0, unit = "bag", reason = "damaged"))

        entry(dao, ali, 100.0, true, now - day, items = listOf(line(oil, "Oil", 5.0, "bottle", 20.0)))
        entry(dao, ali, 100.0, true, now - day, items = listOf(line(seed, "Seed", 50.0, "kg", 2.0)))
        entry(dao, ali, 100.0, true, now - day, items = listOf(line(oversold, "Oversold", 5.0, "bag", 20.0)))
        entry(dao, ali, 10.0, true, now - day, items = listOf(line(drip, "Drip", 0.3, "kg", 33.0)))
        entry(dao, ali, 100.0, true, now - day, items = listOf(line(zinc, "Zinc", 5.0, "kg", 20.0)))
        entry(dao, ali, 100.0, true, now - day, items = listOf(line(mixed, "Mixed", 3.0, "kg", 20.0)))
        return Ids(urea, oil, seed, oversold, drip, zinc, brix, mixed, idle)
    }

    private suspend fun stockCard(dao: KhataDao, id: Long): AnswerCard = ask(dao, Hudhud.Ask.Goods(listOf(id), Hudhud.GoodsFacet.STOCK))

    /** F31 (and F55's pack): each shelf as the books say it, one card each. */
    @Test
    fun theShelfIsWhatCameInLessWhatLeftWithPacksAndNoiseHandled() = blocking {
        val dao = book("stock-shelf")
        val ids = seed(dao)
        assertEquals("Urea: 40 + 1 - (20 + 4 + 3) - 1", 13.0, num(stockCard(dao, ids.urea).figure), 0.0)
        assertEquals("Oil: 2 cartons of 12 less 5 bottles", 2 * 12 - 5.0, num(stockCard(dao, ids.oil).figure), 0.0)
        assertEquals("Seed: 200 - 50", 150.0, num(stockCard(dao, ids.seed).figure), 0.0)
        assertEquals("Oversold: 2 - 5 is shown as it is", -3.0, num(stockCard(dao, ids.oversold).figure), 0.0)
        assertEquals("Drip: 0.1 + 0.2 - 0.3 is nothing left", 0.0, num(stockCard(dao, ids.drip).figure), 0.0)
        assertEquals("Zinc", 5.0, num(stockCard(dao, ids.zinc).figure), 0.0)
        assertEquals("Brix", 5.01, num(stockCard(dao, ids.brix).figure), 0.0051)   // the card shows two decimals
        assertEquals("Idle: never traded", 0.0, num(stockCard(dao, ids.idle).figure), 0.0)
        // The same shelf as the stock screen's own list.
        val shelf = Stock.of(dao).associate { it.productId to it.onHand }
        assertEquals(13.0, shelf[ids.urea]!!, 0.0)
        assertEquals(19.0, shelf[ids.oil]!!, 0.0)
        assertEquals(0.0, shelf[ids.drip]!!, 0.0)
        // Bags bought and kilos sold with no pack: the two cannot be subtracted, so there is no figure (never a guess).
        val mixed = stockCard(dao, ids.mixed)
        assertNull(mixed.figure)
        assertEquals(env().getString(W.stock_no_movement), mixed.lines.first())
        assertNull(shelf[ids.mixed])
    }

    /** F32: the shelf's worth: cost price, else the weighted average of the purchase rates (a pack's rate per its own unit), none below nought. */
    @Test
    fun theStockValueIsTheShelfTimesTheCostRule() = blocking {
        val dao = book("stock-value")
        val ids = seed(dao)
        val value = Valuation.compute(dao)
        val byId = value.rows.associateBy { it.productId }
        assertEquals("Urea: 13 x 4,200 cost price", 13 * 4_200.0, byId[ids.urea]!!.value!!, 0.0001)
        assertEquals("Seed: 150 x the average of 100 at 10 and 100 at 12 = 11", 150 * 11.0, byId[ids.seed]!!.value!!, 0.0001)
        assertEquals("Oil: 19 x (2 cartons at 480 = 40 a bottle)", 19 * 40.0, byId[ids.oil]!!.value!!, 0.0001)
        assertEquals("Oversold: a shelf below nothing is worth nothing", 0.0, byId[ids.oversold]!!.value!!, 0.0)
        assertNull("no cost known: no value, never a guess", byId[ids.zinc]!!.value)
        assertEquals(4, value.known)
        assertEquals(54_600.0 + 1_650.0 + 760.0 + 0.0, value.total, 0.0001)
    }

    /** F60: low is at or under the level the owner set, on a known shelf. */
    @Test
    fun lowStockIsAtOrUnderTheLevelOnAKnownShelf() = blocking {
        val dao = book("stock-low")
        val ids = seed(dao)
        val card = ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK))
        assertEquals("Zinc (5 at its level 5) and Idle (0 under 5); not Brix, not Mixed", 2.0, num(card.figure), 0.0)
        val shown = card.rows.associate { it.name to num(it.figure) }
        assertEquals(mapOf("Zinc" to 5.0, "Idle" to 0.0), shown)
        assertTrue(Valuation.compute(dao).low.map { it.productId }.toSet() == setOf(ids.zinc, ids.idle))
        // The products count says the same.
        val counted = ask(dao, Hudhud.Ask.Count(Hudhud.Thing.PRODUCTS))
        val lowLine = counted.lines.first { it.startsWith(env().getString(W.hudhud_t_low)) }
        assertEquals("the products count's low line", 2.0, num(lowLine.substringAfterLast(": ")), 0.0)
    }

    /** F33: whole days the shelf lasts at the last 30 days' pace; a book younger than 30 days is divided by its own age. */
    @Test
    fun coverDaysFollowTheLastThirtyDaysPace() = blocking {
        val dao = book("stock-cover")
        val ids = seed(dao)
        // Urea: on hand 13; sold in the last 30 days 4 (khata, the binned 2 left out) + 3 (counter) = 7; the book is older than 30 days.
        val days = (13 * 30) / 7                                  // floor(13 / (7 / 30)) = 55
        assertEquals(55, days)
        val card = ask(dao, Hudhud.Ask.Goods(listOf(ids.urea), Hudhud.GoodsFacet.COVER))
        assertEquals("Urea cover", days.toDouble(), num(card.figure), 0.0)
        // Brix: a shelf and no sale in 30 days: no pace, so no figure.
        val none = ask(dao, Hudhud.Ask.Goods(listOf(ids.brix), Hudhud.GoodsFacet.COVER))
        assertNull(none.figure)
        assertEquals(env().getString(W.hudhud_cover_no_sales), none.lines.first())
        // A shelf at nought: out.
        val out = ask(dao, Hudhud.Ask.Goods(listOf(ids.drip), Hudhud.GoodsFacet.COVER))
        assertNull(out.figure)

        // A young book: first sale 10 days ago, 5 bags sold since, 20 on the shelf -> the pace is 5 / 10 a day -> 20 / 0.5 = 40 days.
        val young = book("stock-cover-young")
        val seeds = young.insertParty(party("Seeds Co.", customer = false))
        val ali = young.insertParty(party("Ali Raza", "0300 0000002"))
        val urea = young.insertProduct(product("Urea", "bag"))
        bill(young, seeds, now - 12 * day, listOf(bought(urea, "Urea", 25.0, "bag")))
        entry(young, ali, 500.0, true, now - 10 * day, items = listOf(line(urea, "Urea", 5.0, "bag", 100.0)))
        val youngDays = (20 * 10) / 5
        assertEquals(40, youngDays)
        val youngCard = ask(young, Hudhud.Ask.Goods(listOf(urea), Hudhud.GoodsFacet.COVER))
        assertEquals("a book younger than 30 days is divided by its own age", youngDays.toDouble(), num(youngCard.figure), 0.0)
    }

    /**
     * F53: what is left of each batch. Three batches of 10 (soonest expiry), 6 and 5 (no expiry) are on the shelf; 4 bottles were sold
     * with no batch named, so the shelf is 17 and the batches (21) hold 4 more than it: the rule takes them from the soonest expiry
     * first. A batch on a binned line is not a batch.
     */
    @Test
    fun whatIsLeftOfABatchNeverExceedsTheShelfAndTakesTheSoonestFirst() = blocking {
        val dao = book("stock-batches")
        val seeds = dao.insertParty(party("Seeds Co.", customer = false))
        val ali = dao.insertParty(party("Ali Raza", "0300 0000003"))
        val spray = dao.insertProduct(product("Spray", "bottle"))
        val sooner = dayStart + 20 * day
        val later = dayStart + 90 * day
        bill(dao, seeds, now - 30 * day, listOf(
            bought(spray, "Spray", 10.0, "bottle", batch = "B-101", expiry = sooner),
            bought(spray, "Spray", 6.0, "bottle", batch = "B-102", expiry = later),
            bought(spray, "Spray", 5.0, "bottle", batch = "B-103")))
        val binned = bill(dao, seeds, now - 29 * day, listOf(bought(spray, "Spray", 50.0, "bottle", batch = "B-104", expiry = sooner)))
        dao.softDeleteBill(binned, now)
        entry(dao, ali, 400.0, true, now - day, items = listOf(line(spray, "Spray", 4.0, "bottle", 100.0)))

        val card = ask(dao, Hudhud.Ask.Goods(listOf(spray), Hudhud.GoodsFacet.BATCHES))
        assertEquals("B-101 gives up the 4 the shelf does not hold; the others are whole", listOf(10.0 - 4.0, 6.0, 5.0), card.rows.map { num(it.figure) })
        assertEquals(listOf("B-101", "B-102", "B-103"), card.rows.map { it.name })
        assertEquals("the lots hold what the shelf holds", 17.0, card.rows.sumOf { num(it.figure) }, 0.0)
        assertEquals("the soonest expiry day is the figure", com.innovation313.roshankhata.ui.Format.dateOnly(sooner), card.figure)
    }
}
