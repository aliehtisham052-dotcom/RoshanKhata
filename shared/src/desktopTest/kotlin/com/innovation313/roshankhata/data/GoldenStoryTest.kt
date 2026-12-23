package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One small invented shop, two days of it, with every figure worked out BY HAND (BC-2620, 23 Dec 2026): goods in and some
 * sent back, sales with tax and without, goods brought back, cash and bank, three cheques (one cleared, one bounced, one
 * written to the supplier), a counted day, a product renamed, a customer made a supplier. After each step every page's
 * figure ([GoldenLedger]) is the hand's and the rules between figures ([GoldenRules]) hold.
 */
class GoldenStoryTest {

    private var clock = MONEY_DAY
    private fun tick(): Long { clock += 60_000; return clock }

    @Test
    fun `a shop's two days`() = moneyBook { dao, _ ->
        suspend fun step(label: String, want: GoldenLedger.Want): GoldenLedger.Figures {
            val now = tick()
            val f = GoldenLedger.agree(dao, now, label, want)
            GoldenRules.check(dao, now, label, MONEY_DAY); GoldenRules.dayByDay(dao, now, label, MONEY_DAY)
            return f
        }
        fun want(vararg balances: Pair<Long, Double>, sales: Double, received: Double, drawer: Double, gross: Double, stock: Map<Long, Double>? = null, onBills: Map<Long, Double>? = null,
                 expenses: Double = 0.0, chequesIn: Double = 0.0, chequesOut: Double = 0.0) =
            GoldenLedger.Want(balances = mapOf(*balances), sales = sales, received = received, drawer = drawer, gross = gross, stock = stock, onBills = onBills, expenses = expenses, chequesIn = chequesIn, chequesOut = chequesOut)
        fun entry(party: Long, amount: Double, given: Boolean, method: String? = null) = LedgerEntry(partyId = party, amount = amount, isGiven = given, entryNumber = "", timestamp = tick(), paymentMethod = method)
        suspend fun paid(party: Long, amount: Double, method: String, given: Boolean = false) = dao.insertEntryWithItemsAudited(entry(party, amount, given, method), emptyList(), false)
        fun line(product: Long, name: String, qty: Double, rate: Double, cost: Double, tax: Double? = null) =
            SaleItem(saleId = 0, productId = product, itemName = name, quantity = qty, unit = "bag", rate = rate, costRate = cost, taxRate = tax, taxIncluded = tax?.let { true })
        fun cash(amount: Double) = listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = amount))

        val urea = dao.product("Test Urea", 4_000.0); val spray = dao.product("Test Spray", 800.0)
        val kamran = dao.party("Test Kamran"); val hina = dao.party("Test Hina"); val rashid = dao.party("Test Rashid Traders", customer = false)

        // ---- the first day
        val t = tick()
        dao.insertSupplierBill(LedgerEntry(partyId = rashid, amount = 40_000.0, isGiven = false, entryNumber = "", timestamp = t),
            SupplierBill(partyId = rashid, billNumber = "B-1", totalAmount = 40_000.0, billDate = t, dueDate = t + 9 * DayMath.DAY, createdAt = t),
            listOf(BillItem(billId = 0, productName = "Test Urea", quantity = 10.0, unit = "bag", rate = 4_000.0, productId = urea)))
        val bill = dao.latestBillId()
        step("ten bags on credit", want(rashid to -40_000.0, sales = 0.0, received = 0.0, drawer = 0.0, gross = 0.0, stock = mapOf(urea to 10.0), onBills = mapOf(bill to 40_000.0)))
        dao.insertEntryWithItemsAudited(entry(rashid, 8_000.0, given = true), listOf(goods("Test Urea", 2.0, 4_000.0, urea)), false)
        step("two bags sent back", want(rashid to -32_000.0, sales = 0.0, received = 0.0, drawer = 0.0, gross = 0.0, stock = mapOf(urea to 8.0), onBills = mapOf(bill to 32_000.0)))
        // 3 x 4,500 = 13,500, cost 12,000.
        dao.insertEntryWithItemsAudited(entry(kamran, 13_500.0, given = true), listOf(goods("Test Urea", 3.0, 4_500.0, urea)), false)
        paid(kamran, 5_000.0, PaymentMethod.CASH); paid(kamran, 2_000.0, PaymentMethod.BANK)
        step("sold on the khata, part paid", want(kamran to 6_500.0, sales = 13_500.0, received = 7_000.0, drawer = 5_000.0, gross = 1_500.0, stock = mapOf(urea to 5.0)))
        // One bag back on the khata: 4,500 off what he owes and its 500 off the gross; the sales stay what was sold.
        dao.insertEntryWithItemsAudited(entry(kamran, 4_500.0, given = false), listOf(goods("Test Urea", 1.0, 4_500.0, urea)), false)
        step("a bag brought back on the khata", want(kamran to 2_000.0, sales = 13_500.0, received = 7_000.0, drawer = 5_000.0, gross = 1_000.0, stock = mapOf(urea to 6.0)))
        // 2 x 1,180 with 18% inside: 2,360, of which 360 is the government's; 2,000 less 1,600.
        val ticket = dao.postSale(Sale(partyId = hina, customerName = "Test Hina", timestamp = tick(), subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0), listOf(line(spray, "Test Spray", 2.0, 1_180.0, 800.0, 18.0)), cash(1_000.0))
        step("a ticket with tax inside", want(hina to 1_360.0, sales = 15_860.0, received = 8_000.0, drawer = 6_000.0, gross = 1_400.0, stock = mapOf(spray to -2.0)))
        // A walk-in: 4,500 less 100, and 10% on top: 4,840. The shop earned 4,400 less 4,000.
        dao.postSale(Sale(timestamp = tick(), subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, discountAmount = 100.0, taxPercent = 10.0), listOf(line(urea, "Test Urea", 1.0, 4_500.0, 4_000.0)), cash(4_840.0))
        step("a walk-in with tax on top", want(sales = 20_700.0, received = 12_840.0, drawer = 10_840.0, gross = 1_800.0, stock = mapOf(urea to 5.0)))
        val sold = dao.saleItems(ticket).single()
        dao.postReturn(SaleReturn(saleId = ticket, partyId = hina, customerName = "Test Hina", timestamp = tick(), total = 0.0, refundMethod = PaymentMethod.CASH, refundAmount = 500.0, reason = "leaking"),
            listOf(SaleReturnItem(returnId = 0, saleItemId = sold.id, productId = spray, itemName = "Test Spray", quantity = 1.0, rate = 1_180.0)))
        // 1,180 back, 500 of it in her hand: 1,360 - 1,180 + 500.
        step("one of hers back", want(hina to 680.0, sales = 20_700.0, received = 12_840.0, drawer = 10_340.0, gross = 1_600.0, stock = mapOf(spray to -1.0)))
        suspend fun cheque(party: Long, amount: Double, received: Boolean, n: String) =
            dao.insertChequeAudited(Cheque(partyId = party, amount = amount, isReceived = received, chequeNumber = n, dueDate = clock, createdAt = tick()))
        val c1 = cheque(kamran, 1_500.0, true, "000001"); val c2 = cheque(hina, 680.0, true, "000002"); val c3 = cheque(rashid, 12_000.0, false, "000003")
        step("three cheques written: no money yet", want(kamran to 2_000.0, hina to 680.0, rashid to -32_000.0, sales = 20_700.0, received = 12_840.0, drawer = 10_340.0, gross = 1_600.0, chequesIn = 2_180.0, chequesOut = 12_000.0))
        assertNotNull(dao.clearCheque(c1, "cleared", tick())); assertNotNull(dao.clearCheque(c3, "cleared", tick())); assertTrue(dao.settleCheque(c2, ChequeStatus.BOUNCED, tick()))
        assertNull("a cheque clears once", dao.clearCheque(c1, "again", tick()))
        step("two cleared, one bounced", want(kamran to 500.0, hina to 680.0, rashid to -20_000.0, sales = 20_700.0, received = 14_340.0, drawer = 10_340.0, gross = 1_600.0, onBills = mapOf(bill to 20_000.0)))
        dao.insertCashEntryAudited(CashEntry(amount = 240.0, isIncome = false, category = "Tea", timestamp = tick()))
        step("tea", want(sales = 20_700.0, received = 14_340.0, drawer = 10_100.0, gross = 1_600.0, expenses = 240.0))
        // The evening: 10,050 counted, 50 short.
        val evening = tick(); val books = DayCloseMath.drawerByTheBooks(dao, evening)
        val day = DayCloseMath.businessDayOf(evening)
        dao.saveDayClose(DayClose(day = day, opening = 0.0, cashIn = books.cashIn, cashOut = books.cashOut, counted = 10_050.0, closedAt = evening))
        suspend fun countedDay(label: String) {
            val z = ZReport.compute(dao, DayMath.startOfDay(MONEY_DAY), DaySpans.dayStartAfter(DayMath.startOfDay(MONEY_DAY), 1))
            GoldenLedger.same("$label: the counted day should have held", 10_100.0, z.expectedCash!!); GoldenLedger.same("$label: and was short", -50.0, z.variance!!)
            // By its own rows too: 6,000 + 4,840 came in, 500 + 240 went out.
            GoldenLedger.same("$label: the counted day's cash in", 10_840.0, z.khataCashIn + z.cashbookIn); GoldenLedger.same("$label: and out", 740.0, z.khataCashOut + z.cashbookOut + z.otherCashOut)
        }
        countedDay("counted")
        step("counted", want(sales = 20_700.0, received = 14_340.0, drawer = 10_050.0, gross = 1_600.0, expenses = 240.0))

        // ---- the second day
        clock += DayMath.DAY
        paid(rashid, 5_000.0, PaymentMethod.CASH, given = true)
        step("the supplier paid", want(rashid to -15_000.0, sales = 20_700.0, received = 14_340.0, drawer = 5_050.0, gross = 1_600.0, onBills = mapOf(bill to 15_000.0), expenses = 240.0))
        val was = dao.productById(urea)!!
        assertTrue(dao.editProduct(was, was.copy(name = "Test Urea Gold")))
        dao.insertEntryWithItemsAudited(entry(kamran, 4_600.0, given = true), listOf(goods("Test Urea Gold", 1.0, 4_600.0, urea)), false)
        step("sold under its new name", want(kamran to 5_100.0, sales = 25_300.0, received = 14_340.0, drawer = 5_050.0, gross = 2_200.0, stock = mapOf(urea to 4.0, spray to -1.0), expenses = 240.0))
        assertEquals("three on the khata, one over the counter, one since: one row", listOf("Test Urea Gold" to 5.0, "Test Spray" to 2.0), dao.topProductsBetween(MONEY_DAY, clock + 1, 10).map { it.name to it.qty })
        // Kamran sells to the shop from now on: what he owes, the drawer, the shelf and the counted day do not move. (Whether his old
        // purchases stay in "sales" is BC-2624, the owner's to say: only that every page says the same is asked here.)
        val him = dao.getParty(kamran)!!
        assertTrue(dao.editParty(him, him.copy(isCustomer = false)))
        val f = step("a customer made a supplier", GoldenLedger.Want(balances = mapOf(kamran to 5_100.0, hina to 680.0, rashid to -15_000.0), get = 5_780.0, give = 15_000.0, drawer = 5_050.0,
            stock = mapOf(urea to 4.0, spray to -1.0), expenses = 240.0, onBills = mapOf(bill to 15_000.0)))
        countedDay("after he was made a supplier")
        GoldenLedger.reopened(dao, clock, "the shop", f)
    }
}
