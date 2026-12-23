package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.desktopWords
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * What the cards on the app's own figures SAY (K901 to K932) is what the app DOES (23 Dec 2026, BC-2940): the example of each card is written
 * into an empty book, or handed to the very rule its screen uses, and must come out as the card tells it. When a rule changes, the test of its
 * card fails and the card's words are to be changed with it, in nine languages. Every name and figure is invented.
 */
class HudhudAppFiguresTruthTest {

    private val day = 24L * 60 * 60 * 1000
    private val from = MONEY_DAY - day
    private val to = MONEY_DAY + day

    private suspend fun KhataDao.balance(id: Long) = partiesWithBalanceOnce().single { it.id == id }.balance

    private fun line(name: String, product: Long, q: Double, rate: Double, cost: Double?) =
        SaleItem(saleId = 0, productId = product, itemName = name, quantity = q, unit = "bag", rate = rate, costRate = cost)

    private suspend fun KhataDao.ticket(lines: List<SaleItem>, total: Double, party: Long? = null, off: Double = 0.0): Long =
        postSale(Sale(partyId = party, customerName = party?.let { "Hina Test" }, timestamp = MONEY_DAY, subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, discountAmount = off),
            lines, listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = total)), roundToWhole = true)

    @Test fun `K901 K902 K903 K904 to get, to give, net and the running balance`() = moneyBook { dao, _ ->
        val aslam = dao.party("Aslam Test"); val bilal = dao.party("Bilal Test"); val shop = dao.party("Demo Supplier", customer = false)
        dao.gave(aslam, 30_000.0); dao.gave(bilal, 20_000.0); dao.got(shop, 20_000.0)
        val t = PartyTotals.of(dao.partiesWithBalanceOnce().map { it.balance })
        assertEquals(50_000.0, t.get, 0.001); assertEquals(20_000.0, t.give, 0.001); assertEquals(30_000.0, t.net, 0.001)
        val one = dao.party("Hina Test")
        dao.gave(one, 12_000.0); dao.got(one, 5_000.0, MONEY_DAY + 1)
        assertEquals(7_000.0, dao.balance(one), 0.001)
        val last = dao.got(one, 2_000.0, MONEY_DAY + 2)
        assertEquals(5_000.0, dao.balanceThrough(one, MONEY_DAY + 2, last), 0.001)
    }

    @Test fun `K905 K906 K908 profit, and the two that come off it`() = moneyBook { dao, _ ->
        val bag = dao.product("Demo Bag", 1_180.0)
        dao.gave(dao.party("Hina Test"), 180_000.0, items = listOf(goods("Demo Bag", 100.0, 1_800.0, bag)))
        dao.insertCashEntry(CashEntry(amount = 15_000.0, isIncome = false, category = "Rent", timestamp = MONEY_DAY))
        dao.insertStaffPayment(StaffPayment(staffId = dao.insertStaff(Staff(name = "Demo Worker", monthlySalary = 30_000.0)), amount = 5_800.0, kind = Payroll.SALARY, timestamp = MONEY_DAY))
        val p = Profit.between(dao, from, to); val r = SalesReport.compute(dao, from, to)
        assertEquals(62_000.0, p.grossProfit, 0.001); assertEquals(20_800.0, p.expenses, 0.001); assertEquals(41_200.0, p.netAfterExpenses, 0.001)
        assertEquals(62_000.0, r.grossOrNull!!, 0.001); assertEquals(41_200.0, r.netOrNull!!, 0.001)
    }

    @Test fun `K905 goods given free lower the profit, an amount with no goods is not in it, a discount and a rounding are`() = moneyBook { dao, _ ->
        val bag = dao.product("Demo Bag", 800.0); val hina = dao.party("Hina Test")
        dao.gave(hina, 1_000.0, items = listOf(goods("Demo Bag", 1.0, 1_000.0, bag), goods("Demo Bag", 1.0, 0.0, bag)))
        assertEquals(-600.0, Profit.between(dao, from, to).grossProfit, 0.001)
        dao.gave(hina, 5_000.0)
        assertEquals(-600.0, Profit.between(dao, from, to).grossProfit, 0.001)
        dao.ticket(listOf(line("Demo Bag", bag, 1.0, 1_103.40, 800.0)), 1_003.0, off = 100.0)
        assertEquals("1,103.40 less 100, taken as 1,003, less 800", -600.0 + 203.0, Profit.between(dao, from, to).grossProfit, 0.001)
    }

    @Test fun `K907 net waits for every cost, gross does not, and a counter bill keeps the cost of its day`() = moneyBook { dao, _ ->
        val hina = dao.party("Hina Test"); val known = dao.product("Demo Bag", 60.0); val unknown = dao.product("Demo Cup")
        dao.gave(hina, 1_000.0, items = List(9) { goods("Demo Bag", 1.0, 100.0, known) } + goods("Demo Cup", 1.0, 100.0, unknown))
        SalesReport.compute(dao, from, to).let { assertEquals(360.0, it.grossOrNull!!, 0.001); assertNull(it.netOrNull) }
        // The cost written afterwards: the khata's sale takes it.
        dao.updateProduct(dao.productById(unknown)!!.copy(costPrice = 70.0))
        SalesReport.compute(dao, from, to).let { assertEquals(390.0, it.netOrNull!!, 0.001) }
        // A counter bill rung up with no cost keeps none, whatever is written on the product later.
        dao.ticket(listOf(line("Demo Cup", unknown, 1.0, 100.0, null)), 100.0)
        assertNull(SalesReport.compute(dao, from, to).netOrNull)
    }

    @Test fun `K907 nothing with a known cost is a dash for both, and so is an amount with no goods for the net`() {
        moneyBook { dao, _ ->
            dao.gave(dao.party("Hina Test"), 100.0, items = listOf(goods("Demo Cup", 1.0, 100.0, dao.product("Demo Cup"))))
            SalesReport.compute(dao, from, to).let { assertNull(it.grossOrNull); assertNull(it.netOrNull) }
        }
        moneyBook { dao, _ ->
            val hina = dao.party("Hina Test")
            dao.gave(hina, 100.0, items = listOf(goods("Demo Bag", 1.0, 100.0, dao.product("Demo Bag", 60.0)))); dao.gave(hina, 500.0)
            SalesReport.compute(dao, from, to).let { assertEquals(40.0, it.grossOrNull!!, 0.001); assertNull(it.netOrNull) }
        }
    }

    @Test fun `K909 K930 the shelf at its cost, and a sale in the bin gives its goods and its money back`() = moneyBook { dao, _ ->
        val bag = dao.product("Demo Bag", 3_000.0); val shop = dao.party("Demo Supplier", customer = false); val hina = dao.party("Hina Test")
        dao.insertSupplierBill(null, SupplierBill(partyId = shop, totalAmount = 135_000.0, billDate = MONEY_DAY, isPaidInFull = true),
            listOf(BillItem(billId = 0, productName = "Demo Bag", quantity = 45.0, unit = "bag", rate = 3_000.0, productId = bag)))
        val sale = dao.gave(hina, 5_000.0, MONEY_DAY + 1, listOf(goods("Demo Bag", 5.0, 1_000.0, bag)))
        suspend fun shelf() = Stock.of(dao).single { it.productId == bag }.onHand!!
        assertEquals(40.0, shelf(), 0.001); assertEquals(120_000.0, Cost.value(shelf(), Cost.perUnit(dao, dao.productById(bag))!!), 0.001)
        dao.softDeleteEntry(sale)
        assertEquals(0.0, dao.balance(hina), 0.001); assertEquals("its goods are back", 45.0, shelf(), 0.001)
        dao.restoreEntry(sale)
        assertEquals(5_000.0, dao.balance(hina), 0.001); assertEquals(40.0, shelf(), 0.001)
        // The customer in the bin takes his khata sales with him: the card said the goods stay gone, and they do not.
        assertEquals(emptyList<Long>(), dao.softDeleteParties(listOf(hina)))
        assertEquals(45.0, shelf(), 0.001); assertEquals(0.0, SalesReport.compute(dao, from, to).revenue, 0.001)
        // One with a counter bill does not go.
        val aslam = dao.party("Aslam Test"); dao.ticket(listOf(line("Demo Bag", bag, 1.0, 1_000.0, 3_000.0)), 1_000.0, party = aslam)
        assertEquals(listOf(aslam), dao.softDeleteParties(listOf(aslam)))
    }

    @Test fun `K909 no cost written is the average of what was paid, and none at all is no figure`() = moneyBook { dao, _ ->
        val bag = dao.product("Demo Bag"); val shop = dao.party("Demo Supplier", customer = false)
        assertNull(Cost.perUnit(dao, dao.productById(bag)))
        for (rate in listOf(100.0, 200.0)) dao.insertSupplierBill(null, SupplierBill(partyId = shop, totalAmount = rate, billDate = MONEY_DAY, isPaidInFull = true),
            listOf(BillItem(billId = 0, productName = "Demo Bag", quantity = 1.0, unit = "bag", rate = rate, productId = bag)))
        assertEquals(150.0, Cost.perUnit(dao, dao.productById(bag))!!, 0.001)
        assertEquals(0.0, Cost.value(-3.0, 150.0), 0.0)
    }

    @Test fun `K910 60 in 30 days is 2 a day, and 40 last 20 days`() {
        assertEquals(StockCover.Cover.Days(20, 2.0), StockCover.of(40.0, 60.0))
        assertEquals("a book of 10 days by its own days", StockCover.Cover.Days(6, 6.0), StockCover.of(40.0, 60.0, 10))
    }

    @Test fun `K911 60 sold, level 20, 15 on the shelf is 45, and nothing already on order`() = moneyBook { dao, _ ->
        val now = System.currentTimeMillis()
        val bag = dao.product("Demo Bag", 100.0); dao.updateProduct(dao.productById(bag)!!.copy(lowStockLevel = 20.0))
        val shop = dao.party("Demo Supplier", customer = false)
        dao.insertSupplierBill(null, SupplierBill(partyId = shop, totalAmount = 7_500.0, billDate = now - 9 * day, isPaidInFull = true),
            listOf(BillItem(billId = 0, productName = "Demo Bag", quantity = 75.0, unit = "bag", rate = 100.0, productId = bag)))
        dao.gave(dao.party("Hina Test"), 9_000.0, now - 5 * day, listOf(goods("Demo Bag", 60.0, 150.0, bag)))
        assertEquals(45.0, Automations.reorder(dao, now).single().qty, 0.001)
        val order = dao.saveOrder(PurchaseOrder(partyId = shop), listOf(PurchaseOrderItem(orderId = 0, productId = bag, itemName = "Demo Bag", quantity = 50.0, unit = "bag")))
        assertTrue(Automations.reorder(dao, now).isEmpty())
        // K924: an order moves no stock and no balance; 45 of the 50 came, and the bill is for 45, once.
        assertEquals(15.0, Stock.of(dao).single { it.productId == bag }.onHand!!, 0.001); assertEquals(0.0, dao.balance(shop), 0.001)
        val came = listOf(BillItem(billId = 0, productName = "Demo Bag", quantity = 45.0, unit = "bag", rate = 100.0, productId = bag))
        val bill = dao.receiveOrder(order, SupplierBill(partyId = shop, totalAmount = 4_500.0, billDate = now, isPaidInFull = true), came, null)
        assertTrue(bill > 0); assertEquals(60.0, Stock.of(dao).single { it.productId == bag }.onHand!!, 0.001)
        assertTrue(runCatching { dao.receiveOrder(order, SupplierBill(partyId = shop, totalAmount = 4_500.0, billDate = now, isPaidInFull = true), came, null) }.isFailure)
    }

    @Test fun `K912 K915 due by the calendar day`() {
        val at = { d: Int -> DayMath.startOfDay(MONEY_DAY) + d * day + 12 * 60 * 60 * 1000 }
        val end = ChequesDue.endOfToday(at(10))
        fun cheque(d: Int, status: Int = ChequeStatus.PENDING) = Cheque(partyId = 1, amount = 1.0, isReceived = true, dueDate = at(d), status = status)
        assertTrue(ChequesDue.isDue(cheque(8), end)); assertTrue(ChequesDue.isDue(cheque(10), end)); assertFalse(ChequesDue.isDue(cheque(15), end))
        for (s in listOf(ChequeStatus.CLEARED, ChequeStatus.BOUNCED, ChequeStatus.CANCELLED)) assertFalse(ChequesDue.isDue(cheque(8, s), end))
        fun plan(paid: Double, due: Int?) = PlanProgress(1, 1, "Hina Test", 20_000.0, null, paid, due?.let(at), null, false)
        assertTrue(plan(18_000.0, 5).isDueBefore(ChequesDue.endOfToday(at(6)))); assertFalse(plan(20_000.0, 5).isDueBefore(end)); assertFalse(plan(0.0, null).isDueBefore(end))
    }

    @Test fun `K913 K914 a cheque and an instalment move the balance once, writing them down does not`() = moneyBook { dao, _ ->
        val hina = dao.party("Hina Test"); dao.gave(hina, 50_000.0)
        val cheque = dao.insertCheque(Cheque(partyId = hina, amount = 20_000.0, isReceived = true, dueDate = MONEY_DAY))
        assertEquals(50_000.0, dao.balance(hina), 0.001)
        assertNotNull(dao.clearCheque(cheque, "cheque")); assertNull(dao.clearCheque(cheque, "cheque"))
        assertEquals(30_000.0, dao.balance(hina), 0.001)
        val plan = dao.insertPlanAudited(PaymentPlan(partyId = hina, totalAmount = 20_000.0))
        assertEquals(30_000.0, dao.balance(hina), 0.001)
        dao.insertInstallment(Installment(planId = plan, amount = 5_000.0, ledgerEntryId = dao.got(hina, 5_000.0, MONEY_DAY + 5)))
        assertEquals(15_000.0, dao.observePlans().first().single().remaining, 0.001)
    }

    @Test fun `K916 the payment clears the oldest first, and suppliers have a list of their own`() = moneyBook { dao, _ ->
        val hina = dao.party("Hina Test"); val shop = dao.party("Demo Supplier", customer = false)
        dao.gave(hina, 10_000.0, MONEY_DAY - 70 * day); dao.gave(hina, 5_000.0, MONEY_DAY - 10 * day); dao.got(hina, 4_000.0, MONEY_DAY - day)
        dao.got(shop, 900.0, MONEY_DAY - 40 * day)
        val r = Aging.compute(dao, MONEY_DAY)
        assertEquals(listOf(5_000.0, 0.0, 6_000.0, 0.0), r.receivable.single().buckets)
        assertEquals(listOf(0.0, 900.0, 0.0, 0.0), r.payable.single { it.partyId == shop }.buckets)
    }

    @Test fun `K917 three credits back in 10, 12 and 14 days are 12 days, on time where 20 is usual`() {
        fun rows(vararg took: Int) = took.flatMapIndexed { i, d -> val at = MONEY_DAY - (100L - 30 * i) * day
            listOf(LedgerPoint(1, at, 1_000.0, true), LedgerPoint(1, at + d * day, 1_000.0, false)) }
        PaymentRadar.read(rows(10, 12, 14), MONEY_DAY, 20).let { assertEquals(12, it.typicalDays); assertEquals(PaymentRadar.Light.GREEN, it.light) }
        assertNull("two are too few", PaymentRadar.read(rows(10, 12), MONEY_DAY, 20).typicalDays)
        assertEquals(3, PaymentRadar.MIN_REPAID); assertEquals(12, PaymentRadar.RECENT)
        val opened = rows(10, 12) + rows(14).map { it.copy(timestamp = it.timestamp - 200 * day, isOpening = it.isGiven) }
        assertNull("an opening balance is no measure", PaymentRadar.read(opened, MONEY_DAY, 20).typicalDays)
    }

    @Test fun `K918 every 20 days and 35 waited is late, 30 is not, and a promised day ahead is not`() {
        fun points(waited: Int) = listOf(LedgerPoint(1, MONEY_DAY - 200 * day, 9_000.0, true)) + listOf(40, 20, 0).map { LedgerPoint(1, MONEY_DAY - (waited + it) * day, 1_000.0, false) }
        val owes = listOf(PartyWithBalance(1, "Hina Test", null, true, null, 6_000.0, 0L))
        fun late(waited: Int, promise: Long? = null) = FollowUpRank.lateCount(owes, points(waited), promise?.let { mapOf(1L to it) } ?: emptyMap(), MONEY_DAY)
        assertEquals(1, late(35)); assertEquals("one and a half times is not more than it", 0, late(30)); assertEquals(0, late(35, MONEY_DAY + 3 * day))
        assertEquals("two payment days are no habit", 0, FollowUpRank.lateCount(owes, points(35).dropLast(1), emptyMap(), MONEY_DAY))
    }

    @Test fun `K919 K920 K921 K922 K923 shares, the drawer, the cashbook and the supplier`() {
        assertEquals(0.40, PriceMath.concentration(listOf(40_000.0, 35_000.0, 25_000.0))!!.share, 0.0)
        assertEquals(30_000.0, DayCloseMath.expected(20_000.0, 15_000.0, 5_000.0), 0.0)
        assertEquals(-2_300.0, DayCloseMath.difference(41_700.0, 44_000.0), 0.0)
        moneyBook { dao, _ ->
            val shop = dao.party("Demo Supplier", customer = false); val hina = dao.party("Hina Test")
            dao.insertCashEntry(CashEntry(amount = 40_000.0, isIncome = true, category = "Other", timestamp = MONEY_DAY))
            dao.insertCashEntry(CashEntry(amount = 25_000.0, isIncome = false, category = "Rent", timestamp = MONEY_DAY))
            assertEquals(15_000.0, dao.cashIncomeOnce() - dao.cashExpenseOnce(), 0.001)
            dao.got(shop, 50_000.0); dao.gave(shop, 30_000.0, MONEY_DAY + 1)
            assertEquals(20_000.0, PartyTotals.of(dao.partiesWithBalanceOnce().filter { !it.isCustomer }.map { it.balance }).give, 0.001)
            // The khata counts in the drawer only where Cash is marked.
            dao.got(hina, 700.0); dao.got(hina, 300.0, method = PaymentMethod.CASH)
            assertEquals(300.0, dao.khataCashBetween(false, from, to), 0.001)
        }
    }

    @Test fun `K925 K926 30 points on 1,500, and one of two bags bought at 1,000 less 200 comes back at 900 with its points`() = moneyBook { dao, _ ->
        assertEquals(30.0, LoyaltyRule(2.0, 1.0).earned(1_500.0), 0.0)
        dao.putSetting(BookSetting(BookSettings.LOYALTY_POINTS_PER_100, "2")); dao.putSetting(BookSetting(BookSettings.LOYALTY_POINT_VALUE, "1"))
        val hina = dao.party("Hina Test")
        val id = dao.ticket(listOf(line("Demo Bag", dao.product("Demo Bag", 500.0), 2.0, 1_000.0, 500.0)), 1_800.0, party = hina, off = 200.0)
        val sold = dao.saleItems(id).single()
        assertEquals(900.0, ReturnMath.paidRate(dao.getSale(id)!!, sold), 0.001); assertEquals(36.0, dao.loyaltyBalance(hina), 0.001)
        suspend fun back(q: Double, refund: Double) = dao.postReturn(SaleReturn(saleId = id, partyId = hina, total = 0.0, refundMethod = PaymentMethod.CASH, refundAmount = refund, reason = "torn", timestamp = MONEY_DAY + 1),
            listOf(SaleReturnItem(returnId = 0, saleItemId = sold.id, productId = sold.productId, itemName = sold.itemName, quantity = q, unit = "bag", rate = sold.rate)))
        back(1.0, 900.0)
        assertEquals(900.0, dao.returnedTotalOfSale(id), 0.001); assertEquals(18.0, dao.loyaltyBalance(hina), 0.001)
        assertTrue("more than was sold", runCatching { back(2.0, 900.0) }.isFailure)
    }

    @Test fun `K927 two days away of 30, an advance, and a day with no mark is worked`() {
        val m = Payroll.month(30_000.0, 30, listOf(Payroll.ABSENT, Payroll.ABSENT, Payroll.LEAVE), listOf(StaffPayment(staffId = 1, amount = 5_000.0, kind = Payroll.ADVANCE)))
        assertEquals(28_000.0, m.earned, 0.0); assertEquals(23_000.0, m.due, 0.0)
        assertEquals(29_500.0, Payroll.month(30_000.0, 30, listOf(Payroll.HALF), emptyList()).earned, 0.0)
    }

    @Test fun `K928 K929 the gap of a week, a broken promise, and the same days of last month`() {
        val today = DayMath.startOfDay(MONEY_DAY)
        fun item(d: Int, amount: Double, kind: CashFlow.Kind) = CashFlow.Item(today + d * day, 1, "Hina Test", amount, kind)
        val o = CashFlow.outlook(listOf(item(-3, 9_000.0, CashFlow.Kind.HARVEST), item(2, 20_000.0, CashFlow.Kind.CHEQUE_IN), item(4, 35_000.0, CashFlow.Kind.BILL)), 0, today, 30)
        assertNotNull(o.gapWeek); assertEquals("the passed promise is not counted on", 15_000.0, o.gap, 0.001)
        val c = java.util.Calendar.getInstance().apply { clear(); set(2027, java.util.Calendar.MARCH, 10, 12, 0, 0) }
        val (a, b) = MonthWindow.lastMonthSoFar(c.timeInMillis)
        assertEquals("1 Feb 2027", DateWords.format("d MMM yyyy", a, Locale.ENGLISH)); assertEquals("10 Feb 2027", DateWords.format("d MMM yyyy", b - 1, Locale.ENGLISH))
    }

    @Test fun `K931 a cheque due and two goods low are two rows of the bell`() = moneyBook { dao, _ ->
        val hina = dao.party("Hina Test"); dao.gave(hina, 50_000.0)
        dao.insertCheque(Cheque(partyId = hina, amount = 20_000.0, isReceived = true, dueDate = System.currentTimeMillis()))
        for (n in listOf("Demo Bag", "Demo Cup")) dao.product(n, 10.0).let { id -> dao.updateProduct(dao.productById(id)!!.copy(lowStockLevel = 5.0))
            dao.adjustStock(id, 2.0, AdjustReason.COUNT, null) }
        val rows = LedgerAlerts.compute(desktopWords(Locale.ENGLISH), dao, { it.toString() })
        assertEquals(listOf(LedgerAlerts.Kind.CHEQUE, LedgerAlerts.Kind.STOCK), rows.map { it.kind })
    }
}
