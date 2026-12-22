package com.innovation313.roshankhata.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Eight invented shop books, each told step by step with the figures worked out BY HAND (BC-2300, 22 Dec 2026): at every step
 * [GoldenLedger] reads each main figure by every road the screens use, they must be one figure, and that figure must be the
 * hand's; at the end the book is backed up and restored and says the same. All in one working day of [MONEY_DAY].
 */
class GoldenBooksTest {

    private var clock = MONEY_DAY
    private fun tick(): Long { clock += 60_000; return clock }

    @After fun rupees() { Currency.symbol = Currency.DEFAULT }

    private fun line(product: Long, name: String, qty: Double, rate: Double, cost: Double?, off: Double = 0.0, tax: Double? = null, inside: Boolean? = null) =
        SaleItem(saleId = 0, productId = product, itemName = name, quantity = qty, unit = "bag", rate = rate, discount = off, costRate = cost, taxRate = tax, taxIncluded = inside)
    private fun pay(method: String, amount: Double) = SalePayment(saleId = 0, method = method, amount = amount)
    private suspend fun KhataDao.ticket(party: Long?, lines: List<SaleItem>, pays: List<SalePayment> = emptyList(), off: Double = 0.0, tax: Double? = null) =
        postSale(Sale(partyId = party, customerName = party?.let { getParty(it)!!.name }, timestamp = tick(), subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0,
            discountAmount = off, taxPercent = tax), lines, pays)
    private suspend fun KhataDao.back(sale: Long, quantities: List<Double>, method: String = SaleReturn.ACCOUNT, refund: Double = 0.0): Long {
        val t = getSale(sale)!!
        val lines = saleItems(sale).zip(quantities).filter { it.second > 0 }.map { (l, q) -> SaleReturnItem(returnId = 0, saleItemId = l.id, productId = l.productId, itemName = l.itemName, quantity = q, rate = l.rate) }
        return postReturn(SaleReturn(saleId = sale, partyId = t.partyId, customerName = t.customerName, timestamp = tick(), total = 0.0, refundMethod = method, refundAmount = refund, reason = "torn"), lines)
    }
    private suspend fun KhataDao.bill(party: Long, number: String, total: Double, qty: Double = 0.0, product: Long? = null, name: String = "Urea", cash: Boolean = false, by: String? = null): Long {
        val at = tick()
        insertSupplierBill(
            if (cash) null else LedgerEntry(partyId = party, amount = total, isGiven = false, entryNumber = "", timestamp = at),
            SupplierBill(partyId = party, billNumber = number, totalAmount = total, billDate = at, createdAt = at, isPaidInFull = cash),
            if (qty > 0) listOf(BillItem(billId = 0, productName = name, quantity = qty, unit = "bag", rate = total / qty, productId = product)) else emptyList(), by
        )
        return latestBillId()
    }
    private suspend fun KhataDao.paid(party: Long, amount: Double, method: String?, given: Boolean = false, kind: String = EntryKind.NORMAL) =
        insertEntryWithItems(LedgerEntry(partyId = party, amount = amount, isGiven = given, entryNumber = "", timestamp = tick(), paymentMethod = method, entryKind = kind), emptyList())
    private suspend fun KhataDao.step(label: String, want: GoldenLedger.Want) = GoldenLedger.agree(this, tick(), label, want)
    private fun want(balances: Map<Long, Double>? = null, get: Double? = null, give: Double? = null, sales: Double? = null, received: Double? = null, drawer: Double? = null,
                     gross: Double? = null, expenses: Double? = null, stock: Map<Long, Double>? = null, stockValue: Double? = null, onBills: Map<Long, Double>? = null,
                     chequesIn: Double? = null, chequesOut: Double? = null, plansLeft: Map<Long, Double>? = null) =
        GoldenLedger.Want(balances, get, give, sales, received, drawer, gross, expenses, stock, stockValue, onBills, chequesIn, chequesOut, plansLeft)

    @Test
    fun `book 1, a khata - part payments, an advance, an opening balance, a loan, goods back, an entry written late`() = moneyBook { dao, _ ->
        val urea = dao.product("Urea", 60.0)
        val kamran = dao.party("Kamran"); val hina = dao.party("Hina"); val adil = dao.party("Adil")
        dao.gave(kamran, 1_000.0, tick(), listOf(goods("Urea", 10.0, 100.0, urea)))
        dao.paid(kamran, 300.0, PaymentMethod.CASH); dao.paid(kamran, 200.0, PaymentMethod.BANK)
        dao.step("part paid", want(mapOf(kamran to 500.0), 500.0, 0.0, 1_000.0, 500.0, 300.0, 400.0, 0.0, mapOf(urea to -10.0)))
        // Two bags back on the khata: worth 200, cost 120, no money.
        dao.got(kamran, 200.0, tick(), listOf(goods("Urea", 2.0, 100.0, urea)))
        dao.step("goods back", want(mapOf(kamran to 300.0), sales = 1_000.0, received = 500.0, drawer = 300.0, gross = 320.0, stock = mapOf(urea to -8.0)))
        dao.gave(hina, 1_000.0, tick()); dao.paid(hina, 1_200.0, PaymentMethod.CASH)
        dao.step("she paid 200 too much", want(mapOf(hina to -200.0), 300.0, 200.0, 2_000.0, 1_700.0, 1_500.0, 320.0))
        dao.paid(adil, 800.0, null, given = true, kind = EntryKind.OPENING)
        dao.insertEntryWithItems(LedgerEntry(partyId = adil, amount = 5_000.0, isGiven = true, entryNumber = "", timestamp = tick(), isQarzeHasna = true, paymentMethod = PaymentMethod.CASH), emptyList())
        dao.step("a loan and an opening balance are owed and are no sale", want(mapOf(adil to 5_800.0), 6_100.0, 200.0, 2_000.0, 1_700.0, -3_500.0))
        // 150 of three days ago, written now: on the statement in its day, in the month's sales, not in today's drawer.
        dao.gave(kamran, 150.0, clock - 3 * DayMath.DAY)
        val f = dao.step("written late", want(mapOf(kamran to 450.0), 6_250.0, 200.0, 2_150.0, 1_700.0, -3_500.0, 320.0))
        GoldenLedger.reopened(dao, clock, "book 1", f)
    }

    @Test
    fun `book 2, a counter - discount, split payment, parts brought back, a walk-in's return, voids`() = moneyBook { dao, _ ->
        val seed = dao.product("Seed", 60.0); val tea = dao.product("Tea", 20.0)
        val hina = dao.party("Hina")
        // 3 at 100 with 20 off: 280; 100 cash, 80 bank, 100 to the khata. Cost 180.
        val t1 = dao.ticket(hina, listOf(line(seed, "Seed", 3.0, 100.0, 60.0)), listOf(pay(PaymentMethod.CASH, 100.0), pay(PaymentMethod.BANK, 80.0)), off = 20.0)
        dao.step("a ticket", want(mapOf(hina to 100.0), 100.0, 0.0, 280.0, 180.0, 100.0, 100.0, 0.0, mapOf(seed to -3.0)))
        // Back one by one: 93.33, 93.33 and what is left, 93.34.
        val r1 = dao.back(t1, listOf(1.0))
        dao.step("one back", want(mapOf(hina to 6.67), sales = 280.0, received = 180.0, drawer = 100.0, gross = 66.67, stock = mapOf(seed to -2.0)))
        dao.back(t1, listOf(1.0)); dao.back(t1, listOf(1.0), PaymentMethod.CASH, 50.0)
        dao.step("all back, 50 handed over", want(mapOf(hina to -130.0), 0.0, 130.0, 280.0, 180.0, 50.0, 0.0, stock = mapOf(seed to 0.0)))
        // The first return was a mistake: it stands no more.
        assertTrue(dao.voidReturn(r1, "typed wrong"))
        dao.step("a return voided", want(mapOf(hina to -36.67), sales = 280.0, drawer = 50.0, stock = mapOf(seed to -1.0)))
        assertFalse("a ticket with goods back is not voided", dao.voidSale(t1, "no"))
        // A walk-in: three teas at 33.33 in cash; one back in cash.
        val t2 = dao.ticket(null, listOf(line(tea, "Tea", 3.0, 33.33, 20.0)), listOf(pay(PaymentMethod.CASH, 99.99)))
        dao.back(t2, listOf(1.0), PaymentMethod.CASH, 33.33)
        dao.step("a walk-in and his return", want(mapOf(hina to -36.67), sales = 379.99, received = 279.99, drawer = 116.66, stock = mapOf(tea to -2.0)))
        // Two tickets voided: they are in nothing.
        val t3 = dao.ticket(hina, listOf(line(seed, "Seed", 5.0, 100.0, 60.0)), listOf(pay(PaymentMethod.CASH, 400.0)))
        val t4 = dao.ticket(null, listOf(line(tea, "Tea", 1.0, 40.0, 20.0)), listOf(pay(PaymentMethod.CASH, 40.0)))
        dao.step("before the voids", want(mapOf(hina to 63.33), sales = 919.99, drawer = 556.66))
        assertTrue(dao.voidSale(t3, "wrong customer")); assertTrue(dao.voidSale(t4, "wrong customer"))
        val f = dao.step("voided", want(mapOf(hina to -36.67), 0.0, 36.67, 379.99, 279.99, 116.66, stock = mapOf(seed to -1.0, tea to -2.0)))
        GoldenLedger.reopened(dao, clock, "book 2", f)
    }

    @Test
    fun `book 3, a supplier - bills on credit, in cash, by bank, the debt on the newest, a bill binned and back`() = moneyBook { dao, _ ->
        val urea = dao.product("Urea", 4_000.0)
        val rashid = dao.party("Rashid Traders", customer = false)
        val b1 = dao.bill(rashid, "B-1", 10_000.0, 2.0, urea); val b2 = dao.bill(rashid, "B-2", 5_000.0, 1.0, urea)
        dao.step("two bills", want(mapOf(rashid to -15_000.0), 0.0, 15_000.0, 0.0, 0.0, 0.0, 0.0, 0.0, mapOf(urea to 3.0), 12_000.0, mapOf(b1 to 10_000.0, b2 to 5_000.0)))
        dao.paid(rashid, 14_000.0, PaymentMethod.CASH, given = true)
        dao.step("1,000 left, on the newest", want(mapOf(rashid to -1_000.0), sales = 0.0, drawer = -14_000.0, onBills = mapOf(b2 to 1_000.0)))
        val b3 = dao.bill(rashid, "B-3", 400.0, cash = true); val b4 = dao.bill(rashid, "B-4", 700.0, by = PaymentMethod.BANK)
        dao.step("a cash bill and a bank one", want(mapOf(rashid to -1_000.0), drawer = -14_400.0))
        // The cash bill was really on credit.
        assertTrue(dao.billCashToCredit(b3, "B-3"))
        dao.step("cash to credit", want(mapOf(rashid to -1_400.0), 0.0, 1_400.0, drawer = -14_000.0))
        dao.editSupplierBill(dao.getBill(b4)!!.copy(totalAmount = 900.0), "B-4")
        dao.step("a paid bill's total put right", want(mapOf(rashid to -1_400.0), drawer = -14_000.0))
        dao.deleteSupplierBill(b1, clock)
        dao.step("B-1 in the bin, its bags off the shelf", want(mapOf(rashid to 8_600.0), 8_600.0, 0.0, stock = mapOf(urea to 1.0), stockValue = 4_000.0, onBills = emptyMap()))
        assertTrue(dao.restoreSupplierBill(b1))
        dao.step("and back", want(mapOf(rashid to -1_400.0), 0.0, 1_400.0, stock = mapOf(urea to 3.0), stockValue = 12_000.0))
        // He hands 250 back in cash.
        dao.paid(rashid, 250.0, PaymentMethod.CASH, kind = EntryKind.MONEY)
        val f = dao.step("money handed back", want(mapOf(rashid to -1_650.0), 0.0, 1_650.0, 0.0, 0.0, -13_750.0, 0.0))
        GoldenLedger.reopened(dao, clock, "book 3", f)
    }

    @Test
    fun `book 4, cheques and a plan - nothing moves until a cheque clears, a plan closes when paid up`() = moneyBook { dao, _ ->
        val adil = dao.party("Adil"); val rashid = dao.party("Rashid Traders", customer = false)
        dao.gave(adil, 2_000.0, tick()); val b = dao.bill(rashid, "B-1", 3_000.0)
        suspend fun cheque(p: Long, amount: Double, received: Boolean, n: String) =
            dao.insertChequeAudited(Cheque(partyId = p, amount = amount, isReceived = received, chequeNumber = n, dueDate = clock, createdAt = tick()))
        val c1 = cheque(adil, 600.0, true, "000001"); val c2 = cheque(adil, 500.0, true, "000002"); val c3 = cheque(rashid, 1_000.0, false, "000003")
        dao.step("written", want(mapOf(adil to 2_000.0, rashid to -3_000.0), sales = 2_000.0, received = 0.0, drawer = 0.0, chequesIn = 1_100.0, chequesOut = 1_000.0))
        assertNotNull(dao.clearCheque(c1, "cleared", tick())); assertNull("only once", dao.clearCheque(c1, "again", tick()))
        assertTrue(dao.settleCheque(c2, ChequeStatus.BOUNCED, tick())); assertNotNull(dao.clearCheque(c3, "cleared", tick()))
        dao.step("cleared, bounced", want(mapOf(adil to 1_400.0, rashid to -2_000.0), sales = 2_000.0, received = 600.0, drawer = 0.0, onBills = mapOf(b to 2_000.0), chequesIn = 0.0, chequesOut = 0.0))
        assertTrue(dao.settleCheque(c2, null, tick())); assertNotNull(dao.clearCheque(c2, "cleared at last", tick()))
        dao.step("the bounced one put in again", want(mapOf(adil to 900.0), received = 1_100.0, drawer = 0.0))
        val plan = dao.insertPlanAudited(PaymentPlan(partyId = adil, totalAmount = 900.0, installmentAmount = 300.0, nextDueDate = clock, createdAt = tick()))
        dao.step("a plan adds nothing", want(mapOf(adil to 900.0), plansLeft = mapOf(plan to 900.0)))
        dao.recordPlanPayment(plan, adil, 300.0, 0.0, "plan", null, tick()); dao.recordPlanPayment(plan, adil, 300.0, 300.0, "plan", null, tick(), PaymentMethod.BANK)
        dao.step("two paid", want(mapOf(adil to 300.0), received = 1_700.0, drawer = 300.0, plansLeft = mapOf(plan to 300.0)))
        dao.recordPlanPayment(plan, adil, 300.0, 600.0, "plan", null, tick())
        val f = dao.step("paid up and closed", want(mapOf(adil to 0.0), 0.0, 2_000.0, 2_000.0, 2_000.0, 600.0, plansLeft = emptyMap()))
        GoldenLedger.reopened(dao, clock, "book 4", f)
    }

    @Test
    fun `book 5, one man entered twice and merged - every total as it was, his balance the sum`() = moneyBook { dao, _ ->
        val seed = dao.product("Seed", 60.0)
        val a = dao.party("Bilal"); val b = dao.party("Bilal Ahmad"); val other = dao.party("Hina")
        dao.gave(a, 500.0, tick()); dao.gave(other, 70.0, tick())
        val t = dao.ticket(b, listOf(line(seed, "Seed", 4.0, 100.0, 60.0)), listOf(pay(PaymentMethod.CASH, 150.0)))
        dao.paid(b, 200.0, PaymentMethod.CASH)
        val c = dao.insertChequeAudited(Cheque(partyId = b, amount = 40.0, isReceived = true, chequeNumber = "000009", dueDate = clock, createdAt = tick()))
        val plan = dao.insertPlanAudited(PaymentPlan(partyId = b, totalAmount = 50.0, createdAt = tick()))
        val before = dao.step("apart", want(mapOf(a to 500.0, b to 50.0), 620.0, 0.0, 970.0, 350.0, 350.0, 160.0, plansLeft = mapOf(plan to 50.0)))
        dao.mergeParties(listOf(b), a)
        val merged = dao.step("one man", want(mapOf(a to 550.0, other to 70.0), 620.0, 0.0, 970.0, 350.0, 350.0, 160.0, chequesIn = 40.0, plansLeft = mapOf(plan to 50.0)))
        assertEquals("only whose it is changed", before.copy(balances = merged.balances), merged)
        // What came with him still works on the one kept: a return, the cheque, the plan.
        dao.back(t, listOf(1.0)); assertNotNull(dao.clearCheque(c, "cleared", tick())); dao.recordPlanPayment(plan, a, 50.0, 0.0, "plan", null, tick())
        val f = dao.step("after the merge", want(mapOf(a to 360.0), 430.0, 0.0, 970.0, 440.0, 400.0, 120.0, stock = mapOf(seed to -3.0), chequesIn = 0.0, plansLeft = emptyMap()))
        GoldenLedger.reopened(dao, clock, "book 5", f)
    }

    @Test
    fun `book 6, tax - inside the price, on top with a discount, and half a coin`() = moneyBook { dao, _ ->
        val oil = dao.product("Oil", 800.0); val soap = dao.product("Soap", 60.0)
        val hina = dao.party("Hina")
        // 1,180 with 18% inside it: 180 is the government's.
        dao.ticket(hina, listOf(line(oil, "Oil", 1.0, 1_180.0, 800.0, tax = 18.0, inside = true)))
        dao.step("tax inside", want(mapOf(hina to 1_180.0), sales = 1_180.0, gross = 200.0))
        // 10 at 100 less 100, and 10% on the 900: 990.
        val t = dao.ticket(hina, listOf(line(soap, "Soap", 10.0, 100.0, 60.0)), listOf(pay(PaymentMethod.CASH, 990.0)), off = 100.0, tax = 10.0)
        dao.step("tax on top", want(mapOf(hina to 1_180.0), sales = 2_170.0, received = 990.0, drawer = 990.0, gross = 500.0))
        dao.back(t, listOf(10.0), PaymentMethod.CASH, 990.0)
        dao.step("all of it back earns nothing", want(mapOf(hina to 1_180.0), sales = 2_170.0, drawer = 0.0, gross = 200.0, stock = mapOf(soap to 0.0)))
        // 1.15 and 10%: 0.115, half up 0.12.
        dao.ticket(null, listOf(line(soap, "Soap", 1.0, 1.15, null)), listOf(pay(PaymentMethod.CASH, 1.27)), tax = 10.0)
        val f = dao.step("half a coin", want(sales = 2_171.27, drawer = 1.27))
        GoldenLedger.reopened(dao, clock, "book 6", f)
    }

    @Test
    fun `book 6b, a dinar book - three decimals on every road`() = moneyBook { dao, _ ->
        Currency.symbol = "KWD"
        val pen = dao.product("Pen", 0.1)
        val hina = dao.party("Hina"); val rashid = dao.party("Rashid Traders", customer = false)
        val t = dao.ticket(hina, listOf(line(pen, "Pen", 3.0, 0.125, 0.1)), listOf(pay(PaymentMethod.CASH, 0.2)))
        val b = dao.bill(rashid, "B-1", 1.005)
        dao.step("a dinar ticket", want(mapOf(hina to 0.175, rashid to -1.005), 0.175, 1.005, 0.375, 0.2, 0.2, 0.075, onBills = mapOf(b to 1.005)))
        dao.back(t, listOf(1.0), PaymentMethod.CASH, 0.125)
        val f = dao.step("one back", want(mapOf(hina to 0.175), sales = 0.375, drawer = 0.075, gross = 0.05))
        GoldenLedger.reopened(dao, clock, "book 6b", f)
    }

    @Test
    fun `book 7, the bin - an entry, a paid sale's pair, a customer, a cheque and cash go and come back`() = moneyBook { dao, _ ->
        val kamran = dao.party("Kamran"); val hina = dao.party("Hina")
        dao.gave(kamran, 700.0, tick()); val p = dao.paid(kamran, 200.0, PaymentMethod.CASH)
        val (sale, got) = dao.insertEntryWithItemsPaidNow(LedgerEntry(partyId = hina, amount = 950.0, isGiven = true, entryNumber = "", timestamp = tick()), emptyList())
        clock += 60_000   // the paired "I got" is a moment after its sale
        val tea = dao.insertCashEntryAudited(CashEntry(amount = 30.0, isIncome = false, category = "Tea", timestamp = tick()))
        val whole = dao.step("whole", want(mapOf(kamran to 500.0, hina to 0.0), 500.0, 0.0, 1_650.0, 1_150.0, 1_120.0, expenses = 30.0))
        dao.deleteEntryAudited(p, 200.0)
        dao.step("a payment binned", want(mapOf(kamran to 700.0), received = 950.0, drawer = 920.0))
        dao.deleteEntryAudited(sale, 950.0, got)
        dao.softDeleteCashEntry(tea)
        dao.step("a paid sale and the tea binned", want(mapOf(hina to 0.0), sales = 700.0, received = 0.0, drawer = 0.0, expenses = 0.0))
        dao.restoreEntryWithPair(sale); dao.restoreEntryWithPair(p); assertTrue(dao.restoreFromBin("cashbook", tea))
        assertEquals("all as it was", whole, dao.step("back", want()))
        assertEquals(emptyList<Long>(), dao.softDeleteParties(listOf(hina)))
        dao.step("a customer in the bin is in no figure", want(sales = 700.0, received = 200.0, drawer = 170.0, get = 500.0))
        dao.restorePartyWithEntries(hina, dao.getParty(hina)!!.deletedAt)
        assertEquals("and back whole", whole, dao.step("the customer back", want()))
        dao.deleteEntryAudited(p, 200.0); dao.emptyBin()
        val f = dao.step("a payment thrown away for good", want(mapOf(kamran to 700.0), 700.0, 0.0, 1_650.0, 950.0, 920.0))
        GoldenLedger.reopened(dao, clock, "book 7", f)
    }

    @Test
    fun `book 8, a counted day - the drawer runs from the count, what was counted is not voided but brought back`() = moneyBook { dao, _ ->
        val tea = dao.product("Tea", 20.0)
        clock = MONEY_DAY - DayMath.DAY
        val t = dao.ticket(null, listOf(line(tea, "Tea", 2.0, 50.0, 20.0)), listOf(pay(PaymentMethod.CASH, 100.0)))
        dao.step("yesterday", want(sales = 100.0, drawer = 100.0, gross = 60.0))
        val at = tick()
        dao.saveDayClose(DayClose(day = DayCloseMath.businessDayOf(at), opening = 0.0, cashIn = 100.0, cashOut = 0.0, counted = 95.0, closedAt = at))
        clock = MONEY_DAY
        val ali = dao.insertStaff(Staff(name = "Ali", monthlySalary = 20_000.0))
        dao.insertStaffPaymentAudited(StaffPayment(staffId = ali, amount = 15.0, kind = Payroll.ADVANCE, timestamp = tick()))
        dao.step("from the count of 95", want(sales = 100.0, drawer = 80.0, expenses = 15.0))
        assertFalse("its day is counted", dao.voidSale(t, "no"))
        dao.back(t, listOf(1.0), PaymentMethod.CASH, 50.0)
        val f = dao.step("brought back today", want(sales = 100.0, received = 100.0, drawer = 30.0, gross = 30.0, expenses = 15.0, stock = mapOf(tea to -1.0)))
        GoldenLedger.reopened(dao, clock, "book 8", f)
    }
}
