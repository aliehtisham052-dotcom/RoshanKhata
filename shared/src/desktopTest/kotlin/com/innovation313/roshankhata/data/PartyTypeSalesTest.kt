package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.util.TimeZone

/**
 * A customer made a supplier: what was sold to him stays a sale of its month (BC-2624, the owner, 23 Dec 2026), in every figure, once;
 * what the shop gives him afterwards is no sale. His balance does not move. Before, his khata sales left Insights and the register while
 * his counter tickets stayed in the sales report. Invented names and sums, worked out by hand.
 */
class PartyTypeSalesTest {

    private val from = MONEY_DAY - 1_000
    private val to = MONEY_DAY + 1_000

    /** Everything the owner reads about sales over the window, as one line of figures. */
    private suspend fun read(dao: KhataDao): Map<String, Any?> {
        val report = SalesReport.compute(dao, from, to); val page = Insights.thisMonth(dao, to - 1, TimeZone.getTimeZone("UTC")); val profit = Profit.between(dao, from, to)
        return linkedMapOf(
            "sales" to dao.salesTotalBetween(from, to), "how many" to dao.salesCountBetween(from, to), "first" to dao.firstSaleAt(),
            "Insights" to listOf(page.thisMonthTotal, page.goodsSales, page.amountOnly, page.salesCount, page.monthlySales.map { it.total }),
            "best customers" to page.topCustomers, "best sellers" to page.topProducts,
            "ranks" to dao.customerSaleLinesBetween(from, to).map { it.partyId to it.amount },
            "profit" to listOf(profit.grossProfit, profit.salesTotal, profit.coveragePercent),
            "report" to listOf(report.revenue, report.grossProfit, report.returnsTotal, report.netOrNull), "by customer" to report.byCustomer,
            "register" to dao.registerSales(from, to - 1, "difference", "walk-in").map { it.partyName to it.amount },
            "day report" to ZReport.compute(dao, from, to).let { listOf(it.salesTotal, it.profit) },
            "by cashier" to SalesReport.cashierTotals(dao, from, to), "sold since" to dao.productsSoldSince(from).sorted()
        )
    }

    private class Shop(val hina: Long, val goods: Long, val amount: Long)

    /** 2 bags at 4,500 (cost 4,000 each), 700 with no goods, one bag brought back at 4,500, and a counter ticket of 1,003 (cost 800). */
    private suspend fun shop(dao: KhataDao): Shop {
        val hina = dao.party("Hina Test"); val bag = dao.product("Demo Bag", 4_000.0); val cup = dao.product("Demo Cup", 800.0)
        val sale = dao.gave(hina, 9_000.0, items = listOf(goods("Demo Bag", 2.0, 4_500.0, bag))); val amount = dao.gave(hina, 700.0)
        dao.got(hina, 4_500.0, items = listOf(goods("Demo Bag", 1.0, 4_500.0, bag))); dao.got(hina, 1_000.0, method = PaymentMethod.CASH)
        dao.postSale(Sale(partyId = hina, customerName = "Hina Test", timestamp = MONEY_DAY, subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0),
            listOf(SaleItem(saleId = 0, productId = cup, itemName = "Demo Cup", quantity = 1.0, unit = "bag", rate = 1_003.0, costRate = 800.0)), emptyList())
        // Neither was ever a sale: a loan, and what he owed before the book.
        dao.insertEntry(LedgerEntry(partyId = hina, amount = 300.0, isGiven = true, entryNumber = "T-1", timestamp = MONEY_DAY, isQarzeHasna = true))
        dao.insertEntry(LedgerEntry(partyId = hina, amount = 200.0, isGiven = true, entryNumber = "T-2", timestamp = MONEY_DAY, entryKind = EntryKind.OPENING))
        return Shop(hina, sale, amount)
    }

    @Test fun `every figure of his sales is the same after he is made a supplier`() = moneyBook { dao, _ ->
        val s = shop(dao); val before = read(dao); val balance = dao.liveBalance(s.hina)
        // By hand: 9,000 + 700 + 1,003 sold; (9,000 - 8,000) - (4,500 - 4,000) + (1,003 - 800) earned.
        assertEquals(10_703.0, before["sales"]); assertEquals(703.0, Profit.between(dao, from, to).grossProfit, 0.001)
        dao.changePartyType(s.hina, toCustomer = false, user = "Owner")
        assertEquals("the first, a supplier now", before, read(dao))
        assertEquals("his balance", balance, dao.liveBalance(s.hina), 0.0)
        assertTrue("his goods are no goods sent back to a supplier", dao.sentBackTotals(from, to).isEmpty())
        for ((id, kind) in listOf(s.goods to EntryKind.SOLD, s.amount to EntryKind.SOLD)) assertEquals(kind, dao.getEntry(id)!!.entryKind)
        // What the shop pays him from now on, and goods it sends back to him, are no sales.
        dao.gave(s.hina, 5_000.0); dao.gave(s.hina, 800.0, items = listOf(goods("Demo Cup", 1.0, 800.0, 2)))
        assertEquals("paid as a supplier", 10_703.0, dao.salesTotalBetween(from, to), 0.0)
        assertEquals(800.0, dao.sentBackTotals(from, to).single().total, 0.0)
    }

    @Test fun `a customer again, nothing is counted twice`() = moneyBook { dao, _ ->
        val s = shop(dao); val before = read(dao)
        repeat(2) { dao.changePartyType(s.hina, toCustomer = false); dao.changePartyType(s.hina, toCustomer = true) }
        assertEquals(before, read(dao))
        assertEquals("who has stopped coming reads his old days too", 0, dao.buyingHabits().size)
    }

    @Test fun `an old sale put right, binned and brought back stays a sale`() = moneyBook { dao, _ ->
        val s = shop(dao); val binned = dao.gave(s.hina, 50.0); dao.softDeleteEntry(binned)
        dao.changePartyType(s.hina, toCustomer = false)
        val sale = dao.getEntry(s.goods)!!
        dao.updateEntryWithItems(sale.copy(amount = 8_800.0), dao.itemsOfEntry(s.goods))
        // The computer's form builds the row anew and says NORMAL.
        dao.updateEntryWithItems(dao.getEntry(s.amount)!!.copy(amount = 600.0, entryKind = EntryKind.NORMAL), emptyList())
        assertEquals("8,800 + 600 + 1,003", 10_403.0, dao.salesTotalBetween(from, to), 0.0)
        dao.restoreEntry(binned)
        assertEquals("and the 50 out of the bin", 10_453.0, dao.salesTotalBetween(from, to), 0.0)
        // To the owner it is an ordinary entry; told it was owed from before, it is no sale.
        assertEquals(EntryKind.NORMAL, EntryKind.shown(dao.getEntry(s.amount)!!.entryKind))
        assertEquals(null, dao.setEntryKind(s.amount, EntryKind.NORMAL)); assertEquals(EntryKind.SOLD, dao.getEntry(s.amount)!!.entryKind)
        assertEquals(null, dao.setEntryKind(s.amount, EntryKind.OPENING)); assertEquals(9_853.0, dao.salesTotalBetween(from, to), 0.0)
    }

    private suspend fun copyOf(dao: KhataDao): BackupCodec.ParsedBackup {
        val out = java.io.StringWriter(); BackupCodec.exportTo(dao, "Shop", org.json.JSONObject(), out)
        return BackupCodec.parseText(out.toString()).second!!
    }

    @Test fun `a backup and a restore, and a merge with the phone that still had him a customer`() = moneyBook { pc, _ ->
        val s = shop(pc); val morning = copyOf(pc); val before = read(pc)
        pc.changePartyType(s.hina, toCustomer = false)
        moneyBook { again, _ -> BackupCodec.restoreLedger(again, copyOf(pc)); assertEquals(before, read(again)) }
        moneyBook { phone, _ ->
            BackupCodec.restoreLedger(phone, morning)
            phone.gave(s.hina, 250.0); phone.got(s.hina, 4_500.0, items = listOf(goods("Demo Bag", 1.0, 4_500.0, 1)))
            pc.mergeBook(copyOf(phone), "Shop")
            assertEquals("the 250 sold to a customer there", 10_953.0, pc.salesTotalBetween(from, to), 0.0)
            assertEquals("and the second bag back: 500 less", 203.0, Profit.between(pc, from, to).grossProfit, 0.001)
        }
    }

    @Test fun `live sync, a sale written on the other device before it heard`() = runBlocking {
        for (phoneFirst in listOf(true, false)) {
            val dir = Files.createTempDirectory("rk-type-sales").toFile()
            val a = DesktopDatabase.open(dir.resolve("a.db")); val b = DesktopDatabase.open(dir.resolve("b.db"))
            try {
                val ia = LiveSync.enable(a.syncSql(), install = "install-a", name = "A")
                val ib = LiveSync.enable(b.syncSql(), install = "install-b", name = "B", adopt = ia.book to ia.key)
                LiveSync.putPeer(b.syncSql(), ia.device, name = "A", sent = 0, recv = 0); LiveSync.putPeer(a.syncSql(), ib.device, name = "B", sent = 0, recv = 0)
                suspend fun send(from: KhataDatabase, to: KhataDatabase, you: String) {
                    val p = LiveSync.state(from.syncSql()).peers.first { it.device == you }
                    assertTrue(LiveSync.applyFrom(to.syncSql(), LiveSync.export(from.syncSql(), p.sent), theirAck = p.recv) is LiveSync.Applied.Done)
                }
                suspend fun rounds() = repeat(3) { if (phoneFirst) { send(a, b, ib.device); send(b, a, ia.device) } else { send(b, a, ia.device); send(a, b, ib.device) } }
                val hina = a.khataDao().party("Hina Test"); a.khataDao().gave(hina, 700.0); rounds()
                a.khataDao().changePartyType(hina, toCustomer = false)
                val there = b.khataDao().allPartiesForBackup().single().id
                b.khataDao().gave(there, 90.0, items = listOf(goods("Demo Cup", 1.0, 90.0))); b.khataDao().got(there, 90.0, items = listOf(goods("Demo Cup", 1.0, 90.0)))
                rounds()
                // And what is paid to him as a supplier, after both know, is no sale on either.
                b.khataDao().gave(there, 5_000.0); rounds()
                for (db in listOf(a, b)) {
                    assertEquals("A first $phoneFirst: 700 + 90", 790.0, db.khataDao().salesTotalBetween(from, to), 0.0)
                    assertEquals("and the 90 brought back", 90.0, SalesReport.compute(db.khataDao(), from, to).returnsTotal, 0.0)
                    assertTrue(LiveSync.conflicts(db.syncSql()).isEmpty())
                }
                assertEquals(LiveSync.fingerprint(a.syncSql()), LiveSync.fingerprint(b.syncSql()))
            } finally { a.close(); b.close(); dir.deleteRecursively() }
        }
    }
}
