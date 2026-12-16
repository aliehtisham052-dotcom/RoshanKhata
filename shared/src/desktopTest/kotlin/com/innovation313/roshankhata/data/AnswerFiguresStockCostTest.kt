// Plan item 5B, batch B9, domains B and D: F16 (a counter line's cost rate), F34 (the reorder quantity), F54 (the expiring batches), F59 (the bell's
// expiring row), and four new figures: F128 (what each cashier rang up), F129 (the day's ways of paying and what stayed on account), F130 (a product's
// price and cost on the assistant's card against the counter's own rate) and F131 (the stock's corrections and last count). NOT RUN where it was
// written (Room needs Gradle): CI's :shared:desktopTest is its first run. The tests are type-checked against the real sources.
//
// Every expected figure was worked out in python: the DAO queries replayed in sqlite against the schema with the rows below, and the rules (the
// reorder, the batch cap, the sums) written out again beside them, decimals for money; never by hand and never read from the code under test.
// Invented names and sums only. The rows of a card are asked as the voice asks them (AnswerBook.answer through [ask]).
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import java.math.BigDecimal
import java.math.RoundingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnswerFiguresStockCostTest : AnswerFigureBase() {

    private suspend fun bill(dao: KhataDao, supplier: Long, at: Long, items: List<BillItem>): Long {
        val id = dao.insertBill(SupplierBill(partyId = supplier, billNumber = "B-$at", totalAmount = 1.0, billDate = at, createdAt = at))
        items.forEach { dao.insertBillItem(it.copy(billId = id)) }
        return id
    }

    private fun bought(productId: Long, name: String, qty: Double, unit: String, rate: Double? = null, batch: String? = null, expiry: Long? = null) =
        BillItem(billId = 0, productName = name, quantity = qty, unit = unit, rate = rate, productId = productId, batchNumber = batch, expiryDate = expiry)

    // ------------------------------------------------------------------------------------------------ F16

    /**
     * The cost rate a counter line is written with: the product's own cost, else the weighted average of its bills, turned into the line's unit.
     * Python: Urea 10 bags at 4,000.00 and 20 at 4,300.50 average 4,200.333333 a bag; Maize (kg, a bag of 20 kg) bought as 2 bags at 3,000.00 is
     * 150.00 a kg and 3,000.00 a bag; a spray whose cost the owner wrote (850.00) needs no bill; a product with nothing known has no rate, never a
     * nought. A ticket rung up through the counter writes that rate on its line.
     */
    @Test
    fun aCounterLinesCostRateIsTheOneRuleInTheLinesUnit() = blocking {
        val dao = book("stockcost-f16")
        val seeds = dao.insertParty(party("Seeds Co.", customer = false))
        val urea = dao.insertProduct(product("Urea", "bag").copy(salePrice = 4_500.00))
        val maize = dao.insertProduct(product("Maize Hybrid", "kg", packUnit = "bag", packSize = 20.0))
        val spray = dao.insertProduct(product("Karate 1L", "bottle", cost = 850.00))
        val mystery = dao.insertProduct(product("Mystery", "bag"))
        bill(dao, seeds, now - 50 * day, listOf(bought(urea, "Urea", 10.0, "bag", 4_000.00), bought(maize, "Maize Hybrid", 2.0, "bag", 3_000.00)))
        bill(dao, seeds, now - 20 * day, listOf(bought(urea, "Urea", 20.0, "bag", 4_300.50)))
        val p = dao.productsOnce().associateBy { it.id }
        assertEquals(4_200.333333, Counter.costOf(dao, p.getValue(urea), "bag")!!, 1e-9)
        assertEquals(150.0, Counter.costOf(dao, p.getValue(maize), "kg")!!, 1e-9)
        assertEquals("a bag of 20 kg", 3_000.0, Counter.costOf(dao, p.getValue(maize), "bag")!!, 1e-9)
        assertNull("a unit that does not convert", Counter.costOf(dao, p.getValue(maize), "litre"))
        assertEquals(850.0, Counter.costOf(dao, p.getValue(spray), "bottle")!!, 1e-9)
        assertNull("nothing known", Counter.costOf(dao, p.getValue(mystery), "bag"))

        // Through the counter: 2 bags of Urea at the cash price 4,500.00, paid in cash; the line carries the rate.
        val draft = CounterDraft()
        draft.add(p.getValue(urea), qty = 2.0)
        draft.addPayment(PaymentMethod.CASH, 9_000.0)
        assertNull(draft.problem)
        val sale = Counter.post(dao, draft, createdBy = null, now = now)
        val line = dao.saleItems(sale).single()
        assertEquals(4_200.333333, line.costRate!!, 1e-9)
        assertEquals(9_000.0, dao.getSale(sale)!!.grandTotal, 0.0)
    }

    // ------------------------------------------------------------------------------------------------ F34

    /**
     * The reorder quantity of a low product: what the last 30 days sold or twice its low level, whichever is more, less the shelf, whole units up, at
     * least 1; a product on an order not yet received is left out. Python (sqlite replay of the pace query, the rule beside it): Urea (level 10) shelf 2
     * (30 in, 28 out; 25 sold in the 30 days, 3 sold before): max(25, 20) - 2 = 23. Oil (bottle, a carton is 12, level 20) shelf 2 (36 in, 2 cartons and
     * 10 bottles out): max(34, 40) - 2 = 38. Zinc (level 5) shelf 4, no sale: max(0, 10) - 4 = 6. Brix is low (7 would be asked) but is on a draft
     * order; Dap is well stocked. The supplier is the one on the newest bill that carried the product.
     */
    @Test
    fun theReorderQuantityIsThePaceOrTwiceTheLevelLessTheShelfAndAnOrderOnItsWayCounts() = blocking {
        val dao = book("stockcost-reorder")
        val s1 = dao.insertParty(party("Seeds Co.", customer = false))
        val s2 = dao.insertParty(party("Oil House", customer = false))
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001"))
        val urea = dao.insertProduct(product("Urea", "bag", level = 10.0))
        val oil = dao.insertProduct(product("Oil", "bottle", level = 20.0, packUnit = "carton", packSize = 12.0))
        val zinc = dao.insertProduct(product("Zinc", "kg", level = 5.0))
        val brix = dao.insertProduct(product("Brix", "kg", level = 5.0))
        val dap = dao.insertProduct(product("Dap", "bag", level = 5.0))
        bill(dao, s1, now - 50 * day, listOf(bought(urea, "Urea", 30.0, "bag"), bought(zinc, "Zinc", 4.0, "kg"), bought(brix, "Brix", 3.0, "kg"), bought(dap, "Dap", 50.0, "bag")))
        bill(dao, s2, now - 40 * day, listOf(bought(oil, "Oil", 3.0, "carton")))
        entry(dao, ali, 300.0, true, now - 40 * day, items = listOf(line(urea, "Urea", 3.0, "bag", 100.0)))      // older than 30 days: off the shelf, not in the pace
        entry(dao, ali, 1_000.0, true, now - 20 * day, items = listOf(line(urea, "Urea", 10.0, "bag", 100.0)))
        entry(dao, ali, 1_500.0, true, now - 5 * day, items = listOf(line(urea, "Urea", 15.0, "bag", 100.0)))
        entry(dao, ali, 2_400.0, true, now - 10 * day, items = listOf(line(oil, "Oil", 2.0, "carton", 1_200.0)))
        entry(dao, ali, 200.0, true, now - 3 * day, items = listOf(line(oil, "Oil", 10.0, "bottle", 20.0)))
        dao.saveOrder(
            PurchaseOrder(partyId = s1, timestamp = now - hour),
            listOf(PurchaseOrderItem(orderId = 0, itemName = "Brix", quantity = 10.0, unit = "kg", productId = brix))
        )

        val lines = Automations.reorder(dao, now).associateBy { it.name }
        assertEquals("Urea, Oil and Zinc are low and not on an order", setOf("Urea", "Oil", "Zinc"), lines.keys)
        assertEquals(23.0, lines.getValue("Urea").qty, 0.0)
        assertEquals("in the product's own unit: bottles", 38.0, lines.getValue("Oil").qty, 0.0)
        assertEquals("bottle", lines.getValue("Oil").unit)
        assertEquals(6.0, lines.getValue("Zinc").qty, 0.0)
        assertEquals(s1, lines.getValue("Urea").supplierId)
        assertEquals(s2, lines.getValue("Oil").supplierId)
        assertEquals(s1, lines.getValue("Zinc").supplierId)
    }

    // ------------------------------------------------------------------------------------------------ F54 and F59

    /**
     * The expiring batches: dated on or before the end of the day 60 after today, with something left, soonest first. Spray has batches of 10
     * (expired yesterday), 6 (10 days), 5 (60 days at noon), 4 (61 days: outside) and 3 (no date), 7 bottles sold with no batch named: the shelf is 21
     * and the lots (28) are cut from the soonest first, so the expired lot keeps 3. Dip's only batch is sold out and a binned bill's batch is no batch.
     * Python's replay (the dated query and the cap beside it): 3, 6 and 5 left; the bell says 3.
     */
    @Test
    fun theExpiringBatchesAreTheDatedOnesWithStockInsideTheWindowAndTheBellSaysTheSame() = blocking {
        val dao = book("stockcost-expiry")
        val seeds = dao.insertParty(party("Seeds Co.", customer = false))
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001"))
        val spray = dao.insertProduct(product("Spray", "bottle"))
        val dip = dao.insertProduct(product("Dip", "bottle"))
        bill(dao, seeds, now - 30 * day, listOf(
            bought(spray, "Spray", 10.0, "bottle", batch = "B-1", expiry = dayStart - day),
            bought(spray, "Spray", 6.0, "bottle", batch = "B-2", expiry = dayStart + 10 * day),
            bought(spray, "Spray", 5.0, "bottle", batch = "B-3", expiry = dayStart + 60 * day + 12 * hour),
            bought(spray, "Spray", 4.0, "bottle", batch = "B-4", expiry = dayStart + 61 * day),
            bought(spray, "Spray", 3.0, "bottle", batch = "B-5"),
            bought(dip, "Dip", 5.0, "bottle", batch = "D-1", expiry = dayStart + 5 * day)))
        val binned = bill(dao, seeds, now - 29 * day, listOf(bought(spray, "Spray", 9.0, "bottle", batch = "B-6", expiry = dayStart + 3 * day)))
        dao.softDeleteBill(binned, now)
        entry(dao, ali, 700.0, true, now - day, items = listOf(line(spray, "Spray", 7.0, "bottle", 100.0)))
        entry(dao, ali, 500.0, true, now - day, items = listOf(line(dip, "Dip", 5.0, "bottle", 100.0)))

        val shelf = Stock.of(dao).associate { it.productId to it.onHand }
        assertEquals(21.0, shelf.getValue(spray)!!, 0.0)
        assertEquals(0.0, shelf.getValue(dip)!!, 0.0)
        val expiring = Fefo.expiring(dao, ExpiryWindow.cutoff(now), shelf)
        assertEquals(listOf("B-1", "B-2", "B-3"), expiring.map { it.batchNumber })
        assertEquals(listOf(3.0, 6.0, 5.0), expiring.map { it.quantity })
        assertEquals("soonest first", expiring.map { it.expiryDate }.sorted(), expiring.map { it.expiryDate })

        // The bell counts the same batches by the same window.
        val words = object : Words {
            override fun text(name: String, vararg args: Any) = name + ":" + args.joinToString(",")
            override fun plural(name: String, count: Int, vararg args: Any) = name
            override fun list(name: String) = emptyList<String>()
        }
        val row = LedgerAlerts.compute(words, dao, { it.toString() }).single { it.kind == LedgerAlerts.Kind.EXPIRING }
        assertEquals(expiring.size, row.title.substringAfter(":").toInt())
        assertEquals(3, row.title.substringAfter(":").toInt())
    }

    // ------------------------------------------------------------------------------------------------ F128 and F129

    private suspend fun ticket(dao: KhataDao, at: Long, who: Long?, by: String?, item: SaleItem, payments: List<SalePayment>): Long =
        dao.postSale(Sale(timestamp = at, partyId = who, createdBy = by, subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0), listOf(item), payments)

    /**
     * The counter's day: Sana rang Ticket 1 (2 bags of Urea at 4,200.50 = 8,401.00, cash) and Ticket 3 (3 kg of Seed at 190.25 = 570.75, cash); the
     * owner rang Ticket 2 for Bilal Khan (3 bottles of Spray at 850.00 = 2,550.00, 1,000.00 by bank, 1,550.00 left on his account). Python (the by-cashier
     * query replayed, the sums in decimals): the day is 11,521.75; cash 8,971.75, bank 1,000.00, on account 1,550.00; Sana 2 tickets 8,971.75, the
     * owner 1 of 2,550.00. A cashier is told these are the owner's and sees none of it; the cost rate written on the Urea line (3,987.65) is on no card.
     */
    @Test
    fun theCounterDayCardsAddUpTheTicketsTheWaysOfPayingAndWhatStayedOnAccount() = blocking {
        val dao = book("stockcost-counter-day")
        val bilal = dao.insertParty(party("Bilal Khan", "0300 0000002"))
        val urea = dao.insertProduct(product("Urea", "bag", cost = 3_987.65))
        val spray = dao.insertProduct(product("Spray", "bottle"))
        val seed = dao.insertProduct(product("Seed", "kg"))
        ticket(dao, dayStart + 2 * hour, null, "Sana", soldLine(urea, "Urea", 2.0, "bag", 4_200.50, costRate = 3_987.65),
            listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = 8_401.00)))
        ticket(dao, dayStart + 3 * hour, bilal, null, soldLine(spray, "Spray", 3.0, "bottle", 850.00),
            listOf(SalePayment(saleId = 0, method = PaymentMethod.BANK, amount = 1_000.00)))
        ticket(dao, dayStart + 4 * hour, null, "Sana", soldLine(seed, "Seed", 3.0, "kg", 190.25),
            listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = 570.75)))
        val e = env()

        val byCashier = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.BY_CASHIER))
        assertEquals("the day", 11_521.75, num(byCashier.figure), 0.0)
        assertEquals("Sana's 2 tickets, then the owner's 1", listOf(8_971.75, 2_550.00), byCashier.rows.map { num(it.figure) })
        assertEquals(listOf(listOf(2.0), listOf(1.0)), byCashier.rows.map { nums(it.sub) })
        assertEquals("the owner has no name on a ticket", e.getString(W.access_owner), byCashier.rows[1].name)
        assertEquals("three bills", 3.0, lineNum(byCashier, 0), 0.0)

        val ways = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.PAY_WAYS))
        assertEquals("what was paid", 9_971.75, num(ways.figure), 0.0)
        assertEquals("three bills", 3.0, lineNum(ways, 0), 0.0)
        fun way(card: AnswerCard, method: String): Double = num(card.lines.first { it.startsWith(PaymentMethod.label(e.words, method)) }.substringAfterLast(": "))
        assertEquals(8_971.75, way(ways, PaymentMethod.CASH), 0.0)
        assertEquals(1_000.00, way(ways, PaymentMethod.BANK), 0.0)
        val onAccount = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.ON_ACCOUNT))
        assertEquals("what stayed on Bilal's account", 1_550.00, num(onAccount.figure), 0.0)
        assertEquals("the day's counter total beside it", 11_521.75, lineNum(onAccount, 1), 0.0)
        assertEquals("paid plus on account is the day", 11_521.75, num(ways.figure) + num(onAccount.figure), 0.0001)

        // The cost rate is a withheld column: it is on no line, row or figure of any of these cards.
        for (card in listOf(byCashier, ways, onAccount, ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.BIGGEST)), ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.LAST_TICKET)))) {
            val everything = (listOfNotNull(card.figure, card.label) + card.lines + card.rows.flatMap { listOfNotNull(it.name, it.figure, it.sub) }).joinToString("|")
            assertFalse("the cost rate is on a card: $everything", everything.contains("3,987.65") || everything.contains("3987.65"))
        }

        // A manager may read the shop's figures (REPORTS); a cashier is told they are the owner's, with no figure, row or name.
        Access.signIn(Staff(id = 90, name = "Imran Shah", monthlySalary = 1.0, role = Role.MANAGER))
        try {
            assertEquals(11_521.75, num(ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.BY_CASHIER)).figure), 0.0)
        } finally {
            Access.signOut()
        }
        Access.signIn(Staff(id = 91, name = "Guest Cashier", monthlySalary = 1.0, role = Role.CASHIER))
        try {
            for (facet in listOf(Hudhud.CounterFacet.BY_CASHIER, Hudhud.CounterFacet.PAY_WAYS, Hudhud.CounterFacet.ON_ACCOUNT)) {
                val card = ask(dao, Hudhud.Ask.Counter(facet))
                assertNull("$facet: no figure for a cashier", card.figure)
                assertTrue("$facet: no rows", card.rows.isEmpty())
                assertEquals(e.getString(W.hudhud_owner_only), card.lines.single())
            }
        } finally {
            Access.signOut()
        }
    }

    /**
     * BC-1371 (fixed 16 Dec 2026, batch F3; found in batch B9): the card "Sales by cashier" added up only the counter's own tickets (the sales table),
     * while "Sales today" and the Sales report's cashier rows also count the khata sales a cashier wrote (an "I gave" entry of a customer's goods).
     * Invented: Sana rang one walk-in ticket of 570.75 and wrote a khata sale of 1,200.00 for Ali Raza; the owner wrote a khata sale of 333.33 for
     * him. Python (salesByCashierBetween, khataSaleRowsBetween and salesTotalBetween replayed in sqlite with these rows): sales today are 2,104.08;
     * the report's and the card's row for Sana are 2 sales of 1,770.75, the owner's 1 of 333.33. Before, the card said Sana 570.75 and a day of
     * 570.75. Now the card reads [SalesReport.cashierTotals] and the report groups by [CashierSales.key]: one rule, phone and computer.
     */
    @Test
    fun theSalesByCashierCardAddsUpToTheDaysSales() = blocking {
        val dao = book("stockcost-cashier-khata")
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001"))
        val seed = dao.insertProduct(product("Seed", "kg"))
        ticket(dao, dayStart + 4 * hour, null, "Sana", soldLine(seed, "Seed", 3.0, "kg", 190.25),
            listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = 570.75)))
        dao.insertEntryWithItems(
            LedgerEntry(partyId = ali, amount = 1_200.00, isGiven = true, entryNumber = "", timestamp = dayStart + 5 * hour, createdBy = "Sana"),
            emptyList()
        )
        dao.insertEntryWithItems(
            LedgerEntry(partyId = ali, amount = 333.33, isGiven = true, entryNumber = "", timestamp = dayStart + 6 * hour, createdBy = null),
            emptyList()
        )
        val today = num(ask(dao, Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)).figure)
        assertEquals(2_104.08, today, 0.0)
        val card = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.BY_CASHIER))
        assertEquals("the cashiers' rows add up to the day's sales", today, num(card.figure), 0.0)
        assertEquals("Sana's row (her ticket and her khata sale), then the owner's", listOf(1_770.75, 333.33), card.rows.map { num(it.figure) })
        assertEquals("Sana 2 sales, the owner 1", listOf(listOf(2.0), listOf(1.0)), card.rows.map { nums(it.sub) })
        assertEquals("the owner has no name on his sale", env().getString(W.access_owner), card.rows[1].name)
        assertEquals("three sales in all", 3.0, lineNum(card, 0), 0.0)
        // The Sales report's cashier rows: the same people, the same counts and sums (one rule).
        val report = SalesReport.compute(dao, dayStart, dayEnd).byCashier
        assertEquals(listOf("Sana", ""), report.map { it.key })
        assertEquals(listOf(2, 1), report.map { it.count })
        assertEquals(listOf(1_770.75, 333.33), report.map { it.revenue })
        assertEquals("the card reads the report's rule", SalesReport.cashierTotals(dao, dayStart, dayEnd), dao.let {
            CashierSales.merge(it.salesByCashierBetween(dayStart, dayEnd), KhataSales.rowsBetween(it, dayStart, dayEnd).distinctBy { r -> r.entryId }.map { r -> r.createdBy to r.amount })
        })
    }

    // ------------------------------------------------------------------------------------------------ F130

    /**
     * A product's price on the assistant's card is the cash price, with the credit price beside it, per the product's own unit; the counter rings the
     * same two prices (the cash one for a walk-in, the credit one on an account). Urea: cash 4,500.00, credit 4,700.50. Its cost on the card is the
     * weighted average (10 at 4,000.00 and 20 at 4,300.50: 126,010.00 / 30 = 4,200.33 to the paisa, the rule the counter's line keeps to six places);
     * a cost the owner wrote beats every bill. A cashier is not told what goods cost.
     */
    @Test
    fun aProductsPriceOnTheCardIsTheCounterRateAndItsCostIsTheOneRule() = blocking {
        val dao = book("stockcost-price")
        val seeds = dao.insertParty(party("Seeds Co.", customer = false))
        val urea = dao.insertProduct(product("Urea", "bag").copy(salePrice = 4_500.00, creditPrice = 4_700.50))
        val spray = dao.insertProduct(product("Karate 1L", "bottle", cost = 850.00).copy(creditPrice = 1_100.00))
        val plain = dao.insertProduct(product("Plain", "bag"))
        bill(dao, seeds, now - 50 * day, listOf(bought(urea, "Urea", 10.0, "bag", 4_000.00)))
        bill(dao, seeds, now - 20 * day, listOf(bought(urea, "Urea", 20.0, "bag", 4_300.50)))
        val products = dao.productsOnce().associateBy { it.id }

        val card = ask(dao, Hudhud.Ask.Goods(listOf(urea), Hudhud.GoodsFacet.PRICE))
        assertEquals(4_500.00, num(card.figure), 0.0)
        assertEquals("the cash price, then the credit price", listOf(4_500.00, 4_700.50), listOf(lineNum(card, 0), lineNum(card, 1)))
        assertEquals("a walk-in is rung at the cash price", 4_500.00, CounterDraft().unitRate(products.getValue(urea)), 0.0)
        val account = CounterDraft().apply { setParty(1L, "Bilal Khan") }
        assertEquals("a customer on account at the credit price", 4_700.50, account.unitRate(products.getValue(urea)), 0.0)

        val onlyCredit = ask(dao, Hudhud.Ask.Goods(listOf(spray), Hudhud.GoodsFacet.PRICE))
        assertEquals("only a credit price is set: the card says it", 1_100.00, num(onlyCredit.figure), 0.0)
        assertEquals(1, onlyCredit.lines.size)
        assertNull("no price set: no figure", ask(dao, Hudhud.Ask.Goods(listOf(plain), Hudhud.GoodsFacet.PRICE)).figure)

        val cost = ask(dao, Hudhud.Ask.Goods(listOf(urea), Hudhud.GoodsFacet.COST))
        assertEquals("126,010.00 / 30 to the paisa", 4_200.33, num(cost.figure), 0.0)
        val counterRate = Counter.costOf(dao, products.getValue(urea), "bag")!!
        assertEquals("the same rule as the counter's line, to the paisa", BigDecimal.valueOf(counterRate).setScale(2, RoundingMode.HALF_UP).toDouble(), num(cost.figure), 0.0)
        assertEquals("the owner's cost beats every bill", 850.0, num(ask(dao, Hudhud.Ask.Goods(listOf(spray), Hudhud.GoodsFacet.COST)).figure), 0.0)
        Access.signIn(Staff(id = 92, name = "Guest Cashier", monthlySalary = 1.0, role = Role.CASHIER))
        try {
            val told = ask(dao, Hudhud.Ask.Goods(listOf(urea), Hudhud.GoodsFacet.COST))
            assertNull("a cashier is not told what goods cost", told.figure)
            assertEquals(env().getString(W.hudhud_owner_only), told.lines.single())
        } finally {
            Access.signOut()
        }
    }

    // ------------------------------------------------------------------------------------------------ F131

    /**
     * The stock's own corrections: this month's live rows, newest first, and the newest count. Urea (bag): 40 bought, a count found 37 (book 40, counted
     * 37: -3), 2 broken (-2) and 9 stolen last month (-9): the shelf is 26. Seed (kg): 100 bought, the same count found 104 (+4): the shelf is 104. Python
     * (the queries replayed): three rows this month, the damage first, then the count's two rows (the later id first); the count's biggest difference
     * first (+4, then -3); a deleted row and last month's row are in neither list. A cashier is told these are the owner's.
     */
    @Test
    fun theStockCountsAndCorrectionsAreTheLiveRowsOfTheSpanAndTheShelfFollowsThem() = blocking {
        val dao = book("stockcost-adjust")
        val seeds = dao.insertParty(party("Seeds Co.", customer = false))
        val urea = dao.insertProduct(product("Urea", "bag"))
        val seed = dao.insertProduct(product("Seed", "kg"))
        bill(dao, seeds, now - 60 * day, listOf(bought(urea, "Urea", 40.0, "bag"), bought(seed, "Seed", 100.0, "kg")))
        val counted = dayStart + 2 * hour
        dao.insertAdjustment(StockAdjustment(productId = urea, timestamp = counted, quantity = -3.0, unit = "bag", reason = AdjustReason.COUNT, bookQty = 40.0, countedQty = 37.0))
        dao.insertAdjustment(StockAdjustment(productId = seed, timestamp = counted, quantity = 4.0, unit = "kg", reason = AdjustReason.COUNT, bookQty = 100.0, countedQty = 104.0))
        dao.insertAdjustment(StockAdjustment(productId = urea, timestamp = dayStart + 3 * hour, quantity = -2.0, unit = "bag", reason = AdjustReason.DAMAGE))
        dao.insertAdjustment(StockAdjustment(productId = urea, timestamp = monthEdge(0) - hour, quantity = -9.0, unit = "bag", reason = AdjustReason.THEFT))
        dao.insertAdjustment(StockAdjustment(productId = seed, timestamp = dayStart + hour, quantity = -50.0, unit = "kg", reason = AdjustReason.OTHER, isDeleted = true))

        val changes = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.STOCK_CHANGES))
        assertEquals("three live rows this month", 3.0, num(changes.figure), 0.0)
        assertEquals("newest first: the damage, then the count's two rows", listOf(-2.0, 4.0, -3.0), changes.rows.map { num(it.figure) })
        assertEquals(listOf("Urea", "Seed", "Urea"), changes.rows.map { it.name })
        val count = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.LAST_COUNT))
        assertEquals("two products differed", 2.0, num(count.figure), 0.0)
        assertEquals("the biggest difference first", listOf(4.0, -3.0), count.rows.map { num(it.figure) })
        assertEquals("what the book said and what was counted", listOf(100.0, 104.0), nums(count.rows[0].sub))
        assertEquals(listOf(40.0, 37.0), nums(count.rows[1].sub))

        val shelf = Stock.of(dao).associate { it.productId to it.onHand }
        assertEquals("40 - 3 - 2 - 9 (last month's theft is still a loss)", 26.0, shelf.getValue(urea)!!, 0.0)
        assertEquals("100 + 4", 104.0, shelf.getValue(seed)!!, 0.0)
        assertEquals(104.0, num(ask(dao, Hudhud.Ask.Goods(listOf(seed), Hudhud.GoodsFacet.STOCK)).figure), 0.0)

        Access.signIn(Staff(id = 93, name = "Guest Cashier", monthlySalary = 1.0, role = Role.CASHIER))
        try {
            for (facet in listOf(Hudhud.CounterFacet.STOCK_CHANGES, Hudhud.CounterFacet.LAST_COUNT)) {
                val card = ask(dao, Hudhud.Ask.Counter(facet))
                assertNull("$facet: no figure for a cashier", card.figure)
                assertTrue(card.rows.isEmpty())
                assertEquals(env().getString(W.hudhud_owner_only), card.lines.single())
            }
        } finally {
            Access.signOut()
        }
    }
}
