// Plan item 5B, batch B5, domain C (purchases): F79 an order's status and lines, F80 an order received is one bill, once, F81 the
// bills of a span (how many, what they came to), F82 top suppliers, F83 still owed to suppliers, F84 bills still unpaid and due,
// F85 one supplier over a span (paid to him, taken from him), F86 the purchase register, F22 the cash bills in the drawer.
// NOT RUN where it was written (Room needs Gradle): CI's :shared:desktopTest is its first run; a failure names the card, so read the
// answer code first (AnswerFacts.bills / count / deliveries / topSuppliers / lastOrder, AnswerBook.movedOver, DayCloseMath).
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The expected figures are worked out in the test from the bills and rows it wrote (BigDecimal sums), never read from the code under
 * test. A bill is cash (paid at once from the drawer, no khata row), credit (one khata "I got": the supplier is owed) or paid at once
 * another way (its "I got" and a paired "I gave": nets to nought, no drawer). A part payment is a khata "I gave" tied to no bill;
 * goods sent back are an "I gave" with the goods on it. Each must be counted once, in the one figure it belongs to.
 */
class AnswerFiguresPurchaseTest : AnswerFigureBase() {

    private class Book(
        val dao: KhataDao, val rashid: Long, val twin1: Long, val twin2: Long, val nadeem: Long, val kamal: Long,
        val thisMonth: Long, val nextMonth: Long, val lastMonth: Long
    )

    private fun bill(qtyName: String, qty: Double, unit: String, rate: Double?) =
        BillItem(billId = 0, productName = qtyName, quantity = qty, unit = unit, rate = rate)

    /**
     * Six suppliers, two of them named Twin Agro. This month: Rashid's credit bill of 10,000.50 dated the first moment of the month
     * (due yesterday), 4,000.20 paid to him in cash and 2 bags (1,000.05) sent back to him; his cash bill of 3,000.30; the first
     * Twin's bank bill of 2,500.25 (with one unpriced line). Last month: the second Twin's credit bill of 1,500.75 dated the last
     * millisecond of the month (due at the first moment of tomorrow) and the first Twin's credit bill of 800.80, paid in full in
     * cash. Nadeem's cash bill of 2,000.20 and credit bill of 700.70 today, then Nadeem goes to the recycle bin; Rashid's bill of
     * 999.99 goes to the bin by itself. Kamal is owed 7,000.70 from his opening balance and has no bill.
     */
    private suspend fun purchases(name: String): Book {
        val dao = book(name)
        val thisMonth = monthEdge(0)
        val nextMonth = monthEdge(1)
        val lastMonth = monthEdge(-1)
        val rashid = dao.insertParty(party("Rashid Traders", "0300 0000001", customer = false))
        val twin1 = dao.insertParty(party("Twin Agro", "0300 0000002", customer = false))
        val twin2 = dao.insertParty(party("Twin Agro", "0300 0000003", customer = false))
        val nadeem = dao.insertParty(party("Nadeem Seeds", "0300 0000004", customer = false))
        val kamal = dao.insertParty(party("Kamal Brothers", "0300 0000005", customer = false))
        var n = 0
        suspend fun paid(who: Long, amount: Double, at: Long, method: String = PaymentMethod.CASH) =
            dao.insertEntry(LedgerEntry(partyId = who, amount = amount, isGiven = true, entryNumber = "PAY-${++n}", timestamp = at, paymentMethod = method))
        suspend fun credit(who: Long, total: Double, billDate: Long, due: Long?, typed: Long, items: List<BillItem>): Long {
            dao.insertSupplierBill(
                LedgerEntry(partyId = who, amount = total, isGiven = false, entryNumber = "", timestamp = typed),
                SupplierBill(partyId = who, totalAmount = total, billDate = billDate, dueDate = due, isPaidInFull = false, createdAt = typed),
                items
            )
            return dao.latestBillId()
        }
        suspend fun cash(who: Long, total: Double, billDate: Long, typed: Long, items: List<BillItem>) {
            dao.insertSupplierBill(null, SupplierBill(partyId = who, totalAmount = total, billDate = billDate, isPaidInFull = true, createdAt = typed), items)
        }

        // Rashid: on credit, then part paid in cash and part sent back; and one bill in cash.
        credit(rashid, 10_000.50, thisMonth, dayStart - 1, thisMonth, listOf(bill("Urea", 20.0, "bag", 500.025)))
        paid(rashid, 4_000.20, now - 2 * hour)
        entry(dao, rashid, 1_000.05, given = true, at = now - hour, items = listOf(line(null, "Urea", 2.0, "bag", 500.025)))
        cash(rashid, 3_000.30, dayStart + 2 * hour, now - hour, listOf(bill("DAP", 6.0, "bag", 500.05)))
        // The first Twin: paid at once by bank (the debt and its payment together), one line priced and one not.
        dao.insertSupplierBill(
            LedgerEntry(partyId = twin1, amount = 2_500.25, isGiven = false, entryNumber = "", timestamp = now - 90 * 60_000L),
            SupplierBill(partyId = twin1, totalAmount = 2_500.25, billDate = dayStart, isPaidInFull = true, createdAt = now - 90 * 60_000L),
            listOf(bill("Zinc", 5.0, "kg", 500.05), bill("Free sample", 1.0, "pc", null)),
            paidBy = PaymentMethod.BANK
        )
        // Last month: the first Twin's old bill, paid in full in cash; the second Twin's bill on the month's last millisecond.
        credit(twin1, 800.80, lastMonth + day, lastMonth + 5 * day, lastMonth + day, listOf(bill("Urea", 1.0, "bag", 800.80)))
        paid(twin1, 800.80, lastMonth + 6 * day)
        credit(twin2, 1_500.75, thisMonth - 1, dayEnd, now - 4 * hour, listOf(bill("Gypsum", 3.0, "bag", 500.25)))
        // Nadeem: a cash bill and a credit bill today, then he is binned (his khata row goes with him, his bills never do).
        cash(nadeem, 2_000.20, dayStart + 3 * hour, now - 30 * 60_000L, listOf(bill("DAP", 4.0, "bag", 500.05)))
        credit(nadeem, 700.70, dayStart + 3 * hour, dayStart - 1, now - 30 * 60_000L, listOf(bill("Urea", 1.0, "bag", 700.70)))
        assertEquals(emptyList<Long>(), dao.softDeleteParties(listOf(nadeem), now))
        // A bill of Rashid's in the recycle bin, with its own debt.
        dao.deleteSupplierBill(credit(rashid, 999.99, dayStart + hour, null, now - 3 * hour, listOf(bill("Urea", 2.0, "bag", 499.995))), now)
        // Kamal: owed from before the book, no bill.
        entry(dao, kamal, 7_000.70, given = false, at = now - 60 * day, kind = EntryKind.OPENING)
        return Book(dao, rashid, twin1, twin2, nadeem, kamal, thisMonth, nextMonth, lastMonth)
    }

    /** F81: the bills of a span, how many and what they came to, by the bill's own day; the Bills screen's rows of the span. */
    @Test
    fun theBillsOfASpanAreCountedOnceByTheirOwnDay() = blocking {
        val b = purchases("purchases-span")
        val month = ask(b.dao, Hudhud.Ask.Count(Hudhud.Thing.BILLS, VoiceQuestion.Window.THIS_MONTH))
        assertEquals("Rashid's two and the first Twin's: Nadeem's and the binned bill are not, the second Twin's is last month's", 3.0, num(month.figure), 0.0)
        val monthSum = dec("10000.50", "3000.30", "2500.25")
        assertEquals("cash, credit and bank each once, by its total", monthSum, lineNum(month, 0), 0.0001)
        assertEquals("by hand", 15_501.05, monthSum, 0.0001)

        val last = ask(b.dao, Hudhud.Ask.Count(Hudhud.Thing.BILLS, VoiceQuestion.Window.LAST_MONTH))
        assertEquals("the second Twin's (the month's last millisecond) and the first Twin's old one", 2.0, num(last.figure), 0.0)
        assertEquals(dec("1500.75", "800.80"), lineNum(last, 0), 0.0001)

        // The Bills screen's own list (both platforms read observeBills): the same rows by the same day.
        val screen = b.dao.observeBills().first()
        assertEquals("five live bills on the screen: Nadeem's two and the binned one are not there", 5, screen.size)
        val shown = screen.filter { it.billDate >= b.thisMonth && it.billDate < b.nextMonth }
        assertEquals(num(month.figure), shown.size.toDouble(), 0.0)
        assertEquals(lineNum(month, 0), shown.sumOf { it.totalAmount }, 0.0001)

        // Deliveries over the month: the same bills (newest first; on the 1st two of them share the day, so compared as a set).
        val came = ask(b.dao, Hudhud.Ask.Deliveries(VoiceQuestion.Window.THIS_MONTH))
        assertEquals(3.0, num(came.figure), 0.0)
        assertEquals(listOf(2_500.25, 3_000.30, 10_000.50), came.rows.map { num(it.figure) }.sorted())
        assertEquals(3_000.30, num(came.rows.first().figure), 0.0001)
    }

    /** F82: the suppliers by their bills; the two Twins are two rows; on credit only leaves the bills paid at once out. */
    @Test
    fun theTopSuppliersAreTheirOwnBillsOfTheSpan() = blocking {
        val b = purchases("purchases-rank")
        val top = ask(b.dao, Hudhud.Ask.Rank(VoiceQuestion.Rank(VoiceQuestion.RankBy.TOP_SUPPLIER, window = VoiceQuestion.Window.THIS_MONTH)))
        assertEquals("Rashid Traders", top.figure)
        assertEquals(listOf(b.rashid, b.twin1), top.rows.map { it.partyId })
        assertEquals(listOf(dec("10000.50", "3000.30"), 2_500.25), top.rows.map { num(it.figure) })

        val credit = ask(b.dao, Hudhud.Ask.Rank(VoiceQuestion.Rank(VoiceQuestion.RankBy.TOP_SUPPLIER, credit = true, window = VoiceQuestion.Window.THIS_MONTH)))
        assertEquals("only Rashid's credit bill: his cash bill and the Twin's bank bill were paid at once", listOf(b.rashid), credit.rows.map { it.partyId })
        assertEquals(listOf(10_000.50), credit.rows.map { num(it.figure) })

        val last = ask(b.dao, Hudhud.Ask.Rank(VoiceQuestion.Rank(VoiceQuestion.RankBy.TOP_SUPPLIER, window = VoiceQuestion.Window.LAST_MONTH)))
        assertEquals("two men of one name, each his own bill", listOf(b.twin2, b.twin1), last.rows.map { it.partyId })
        assertEquals(listOf(1_500.75, 800.80), last.rows.map { num(it.figure) })
    }

    /** F83, F84 and BC-1142: what is still owed, and the bills still unpaid and due, as the Bills screen's rows say them. */
    @Test
    fun whatIsOwedAndTheUnpaidBillsAreTheSuppliersBalances() = blocking {
        val b = purchases("purchases-owed")
        // F04 / F83: Rashid's 10,000.50 on credit less 4,000.20 paid and 1,000.05 sent back; each Twin his own.
        val rashidOwed = dec("10000.50", "-4000.20", "-1000.05")
        assertEquals(5_000.25, rashidOwed, 0.0001)
        assertEquals(-rashidOwed, b.dao.liveBalance(b.rashid), 0.0001)
        assertEquals(rashidOwed, num(ask(b.dao, Hudhud.Ask.Parties(listOf(b.rashid))).figure), 0.0001)
        assertEquals(1_500.75, num(ask(b.dao, Hudhud.Ask.Parties(listOf(b.twin2))).figure), 0.0001)
        assertEquals("the first Twin's bank bill nets to nought, his old bill was paid", 0.0, b.dao.liveBalance(b.twin1), 0.0001)

        val card = ask(b.dao, Hudhud.Ask.Status(Hudhud.StatusOf.BILLS))
        // BC-1142: the first Twin's old credit bill is paid (the screen says Settled), so it is neither unpaid nor due.
        assertEquals("Rashid's credit bill and the second Twin's", 2.0, num(card.figure), 0.0)
        assertEquals("You owe suppliers: every live supplier, Kamal's opening too (D13)", dec("5000.25", "1500.75", "7000.70"), lineNum(card, 0), 0.0001)
        assertEquals("due: Rashid's (yesterday); the second Twin's falls due at the first moment of tomorrow", 1.0, lineNum(card, 1), 0.0)
        assertEquals("soonest due first", listOf(b.rashid, b.twin2), card.rows.map { it.partyId })
        // D15-03: each row says what is still owed on that bill (Rashid's 5,000.25 sits on his one credit bill), not its total.
        assertEquals(listOf(rashidOwed, 1_500.75), card.rows.map { num(it.figure) })

        // The Bills screen: each row Settled or owed by the one rule (BillOwed.onList); "You owe" over the suppliers on its list (D13).
        val screen = b.dao.observeBills().first()
        val onBill = BillOwed.onList(screen)
        val owedRows = screen.filter { BillOwed.stillOwed(onBill[it.id]) }
        assertEquals(card.rows.map { it.partyId }.toSet(), owedRows.map { it.partyId }.toSet())
        assertEquals(num(card.figure), owedRows.size.toDouble(), 0.0)
        assertEquals("the screen's rows say the card's figures", card.rows.map { num(it.figure) }.sorted(), owedRows.map { onBill.getValue(it.id) }.sorted())
        val screenOwe = screen.distinctBy { it.partyId }.sumOf { (-it.supplierBalance).coerceAtLeast(0.0) }
        assertEquals(dec("5000.25", "1500.75"), screenOwe, 0.0001)
        assertEquals("Kamal has no bill on the screen's list", 7_000.70, lineNum(card, 0) - screenOwe, 0.0001)

        // Everyone paid: no bill is unpaid, whatever was bought on credit.
        val dao = book("purchases-all-paid")
        val rashid = dao.insertParty(party("Rashid Traders", "0300 0000001", customer = false))
        dao.insertSupplierBill(
            LedgerEntry(partyId = rashid, amount = 10_000.50, isGiven = false, entryNumber = "", timestamp = now - 3 * hour),
            SupplierBill(partyId = rashid, totalAmount = 10_000.50, billDate = dayStart, dueDate = dayStart - 1, createdAt = now - 3 * hour),
            listOf(bill("Urea", 20.0, "bag", 500.025))
        )
        assertEquals(1.0, num(ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.BILLS)).figure), 0.0)
        dao.insertEntry(LedgerEntry(partyId = rashid, amount = 10_000.50, isGiven = true, entryNumber = "PAY-1", timestamp = now - hour, paymentMethod = PaymentMethod.CASH))
        val paid = ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.BILLS))
        assertNull("paid in full in the khata: no unpaid bill, nothing due", paid.figure)
        assertEquals(env().getString(W.hudhud_bills_none), paid.lines.first())
    }

    /**
     * F84, D14 and D15-03 (BC-1144): what a supplier owes is laid on his newest bills first, on the screen, the card and the bell
     * alike. Rashid Traders: a credit bill of 10,000 (dated last week, due yesterday) and one of 5,000 (dated two days ago, due next
     * week), then 14,000 paid to him in cash: he owes 1,000. Before: the screen and the card said both bills owed, one due (and each
     * row "You owe 1,000"); the bell said none due. After: all three say one bill owed (the 5,000 one, 1,000 on it) and none due.
     */
    @Test
    fun whatASupplierOwesSitsOnHisNewestBillsOnTheScreenTheCardAndTheBell() = blocking {
        val dao = book("purchases-newest-first")
        val rashid = dao.insertParty(party("Rashid Traders", "0300 0000001", customer = false))
        suspend fun credit(total: Double, billDate: Long, due: Long) = dao.insertSupplierBill(
            LedgerEntry(partyId = rashid, amount = total, isGiven = false, entryNumber = "", timestamp = billDate),
            SupplierBill(partyId = rashid, totalAmount = total, billDate = billDate, dueDate = due, isPaidInFull = false, createdAt = billDate),
            listOf(bill("Urea", 1.0, "bag", total))
        )
        credit(10_000.0, dayStart - 7 * day, dayStart - 1)
        credit(5_000.0, dayStart - 2 * day, dayStart + 7 * day)
        dao.insertEntry(LedgerEntry(partyId = rashid, amount = 14_000.0, isGiven = true, entryNumber = "PAY-1", timestamp = now - hour, paymentMethod = PaymentMethod.CASH))
        val owes = dec("10000", "5000", "-14000")
        assertEquals(-owes, dao.liveBalance(rashid), 0.0001)

        // The screen (both platforms): the old bill is covered and says Settled; the new one carries the 1,000.
        val screen = dao.observeBills().first()
        val onBill = BillOwed.onList(screen)
        val old = screen.single { it.totalAmount == 10_000.0 }
        val new = screen.single { it.totalAmount == 5_000.0 }
        assertFalse("the old bill is covered", BillOwed.stillOwed(onBill[old.id]))
        assertEquals(owes, onBill.getValue(new.id), 0.0001)
        assertEquals("no bill is due on the screen", 0, screen.count { BillOwed.isDue(onBill[it.id], it.dueDate, dayEnd) })

        // The card: one bill, the 1,000 on it, none due (no due line).
        val card = ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.BILLS))
        assertEquals(1.0, num(card.figure), 0.0)
        assertEquals("only the owed line: no due line", 1, card.lines.size)
        assertEquals(owes, lineNum(card, 0), 0.0001)
        assertEquals(listOf(owes), card.rows.map { num(it.figure) })

        // The bell's own read: the bill rows of CashFlow.items over the same book, none within three days.
        val owed = dao.partiesWithBalanceOnce().filter { it.balance < 0 }.associate { it.id to -it.balance }
        val (items, _) = CashFlow.items(emptyList(), emptyList(), emptyList(), dao.cashFlowBillsOnce(), owed)
        assertEquals("one bill row: the 1,000 on next week's bill", listOf(dayStart + 7 * day to owes), items.map { it.date to it.amount })
        assertEquals(0, items.count { it.date < DaySpans.dayStartAfter(dayStart, 3) })
    }

    /** F85: one supplier over a span, what the shop paid him and what it took from him: his khata rows, each once. */
    @Test
    fun whatWasPaidToASupplierIsHisOwnKhataRowsOfTheSpan() = blocking {
        val b = purchases("purchases-moved")
        val gave = ask(b.dao, Hudhud.Ask.Moved(listOf(b.rashid), VoiceQuestion.Window.THIS_MONTH, got = false))
        assertEquals("4,000.20 in cash and 1,000.05 of goods sent back; his cash bill wrote no khata row", dec("4000.20", "1000.05"), num(gave.figure), 0.0001)
        assertEquals("money and goods sent back are said apart (R8b-05)", 2, gave.lines.count { "4,000.20" in it || "1,000.05" in it })
        val got = ask(b.dao, Hudhud.Ask.Moved(listOf(b.rashid), VoiceQuestion.Window.THIS_MONTH, got = true))
        assertEquals("the credit bill once (the binned bill's debt went with it)", 10_000.50, num(got.figure), 0.0001)
        // The bank bill: its debt and its payment, each once.
        assertEquals(2_500.25, num(ask(b.dao, Hudhud.Ask.Moved(listOf(b.twin1), VoiceQuestion.Window.THIS_MONTH, got = false)).figure), 0.0001)
        assertEquals(2_500.25, num(ask(b.dao, Hudhud.Ask.Moved(listOf(b.twin1), VoiceQuestion.Window.THIS_MONTH, got = true)).figure), 0.0001)
        // The second Twin's bill typed today, dated the month's last millisecond: its khata row sits on the bill's day.
        assertNull(ask(b.dao, Hudhud.Ask.Moved(listOf(b.twin2), VoiceQuestion.Window.THIS_MONTH, got = true)).figure)
        assertEquals(1_500.75, num(ask(b.dao, Hudhud.Ask.Moved(listOf(b.twin2), VoiceQuestion.Window.LAST_MONTH, got = true)).figure), 0.0001)
        // Kamal's opening is owed from before the book: nothing he gave in any span.
        assertNull(ask(b.dao, Hudhud.Ask.Moved(listOf(b.kamal), VoiceQuestion.Window.ALL_TIME, got = true)).figure)
    }

    /** F22 and BC-1141: a cash bill is cash out of the drawer once; credit, bank and goods sent back are not; a binned supplier's is not. */
    @Test
    fun aCashBillLeavesTheDrawerOnceAndABinnedSuppliersDoesNot() = blocking {
        val b = purchases("purchases-drawer")
        b.dao.insertCashEntry(CashEntry(amount = 10_000.0, isIncome = true, category = "Sale", timestamp = now - 5 * hour))
        val f = DayCloseMath.drawerByTheBooks(b.dao, now)
        assertEquals("F22: Rashid's cash bill only (Nadeem is binned, BC-1141)", 3_000.30, f.otherOut, 0.0001)
        assertEquals("the part paid to Rashid in cash; the bank payment and the goods sent back are not cash", 4_000.20, f.kOut, 0.0001)
        val expected = dec("10000.00", "-3000.30", "-4000.20")
        assertEquals(2_999.50, expected, 0.0001)
        assertEquals(expected, f.expected, 0.0001)
        assertEquals("the card says the drawer of Close the day", expected, num(ask(b.dao, Hudhud.Ask.Drawer).figure), 0.0001)
        // The day book's bills paid in cash: the same bill, the same rule.
        val paidOut = DayBook.rows(b.dao, dayStart, dayEnd).filter { it.kind == DayBook.Kind.BILL_PAID }
        assertEquals(listOf(3_000.30), paidOut.map { it.amount })
        assertEquals(f.otherOut, b.dao.billsAndStaffCashOver(dayStart, dayEnd), 0.0001)
    }

    /** F86 and BC-1141: the purchase register's lines and the total of the priced ones; a binned supplier's bills are not in it. */
    @Test
    fun thePurchaseRegisterTotalsThePricedLinesOfTheLiveSuppliers() = blocking {
        val b = purchases("purchases-register")
        val lines = b.dao.purchaseRegister(b.thisMonth, b.nextMonth - 1)
        assertEquals("Urea, DAP, Zinc and the free sample: Nadeem's lines and the binned bill's are not there", 4, lines.size)
        assertEquals(listOf("Rashid Traders", "Twin Agro", "Twin Agro", "Rashid Traders"), lines.map { it.supplierName })
        assertEquals("one line has no rate: counted apart", 1, lines.count { it.rate == null })
        val total = lines.sumOf { it.lineAmount ?: 0.0 }
        assertEquals(dec("10000.50", "3000.30", "2500.25"), total, 0.0001)
        // Here every bill's priced lines make its total, so the register's total is the bills' sum (F81); they are two rules.
        assertEquals(lineNum(ask(b.dao, Hudhud.Ask.Count(Hudhud.Thing.BILLS, VoiceQuestion.Window.THIS_MONTH)), 0), total, 0.0001)
        // The month's edges: the second Twin's bill of the last millisecond of last month is last month's, inclusive of its end.
        val last = b.dao.purchaseRegister(b.lastMonth, b.thisMonth - 1)
        assertEquals(listOf(800.80, 1_500.75), last.map { it.lineAmount ?: 0.0 })
        // Nadeem back from the bin: his bills count again (they were never binned).
        b.dao.restoreParty(b.nadeem)
        assertEquals(6, b.dao.purchaseRegister(b.thisMonth, b.nextMonth - 1).size)
    }

    /** F79 and F80: an order is a request (no bill, no balance); received, it is one bill, once, with what came. */
    @Test
    fun anOrderIsNoBillUntilReceivedAndIsReceivedOnce() = blocking {
        val dao = book("purchases-order")
        val rashid = dao.insertParty(party("Rashid Traders", "0300 0000001", customer = false))
        val twin = dao.insertParty(party("Twin Agro", "0300 0000002", customer = false))
        val orderId = dao.saveOrder(
            PurchaseOrder(partyId = rashid, timestamp = now - 5 * hour),
            listOf(
                PurchaseOrderItem(orderId = 0, itemName = "Urea", quantity = 30.0, unit = "bag", rate = 500.0),
                PurchaseOrderItem(orderId = 0, itemName = "Zinc", quantity = 5.0, unit = "kg")
            )
        )
        dao.saveOrder(PurchaseOrder(partyId = twin, timestamp = now - 6 * hour), listOf(PurchaseOrderItem(orderId = 0, itemName = "DAP", quantity = 10.0, unit = "bag")))
        val drafted = ask(dao, Hudhud.Ask.Paper(Hudhud.PaperOf.ORDER, listOf(rashid)))
        assertEquals(env().getString(W.po_status_draft), drafted.figure)
        assertEquals("an order moves no figure", 0.0, dao.liveBalance(rashid), 0.0)
        assertNull(ask(dao, Hudhud.Ask.Count(Hudhud.Thing.BILLS, VoiceQuestion.Window.TODAY)).figure)

        val received = listOf(BillItem(billId = 0, productName = "Urea", quantity = 25.0, unit = "bag", rate = 500.0))
        suspend fun receive() = dao.receiveOrder(
            orderId,
            SupplierBill(partyId = rashid, billNumber = "B-77", totalAmount = 12_500.0, billDate = dayStart + hour, createdAt = now - hour),
            received,
            LedgerEntry(partyId = rashid, amount = 12_500.0, isGiven = false, entryNumber = "", timestamp = dayStart + hour)
        )
        val billId = receive()
        assertTrue("received twice is refused", runCatching { receive() }.exceptionOrNull() is IllegalArgumentException)
        val order = dao.orderWithLines(orderId)!!
        assertEquals(OrderStatus.RECEIVED, order.order.status)
        assertEquals(billId, order.order.billId)
        assertEquals("the order keeps what was ordered", listOf(30.0, 5.0), order.items.map { it.quantity })
        assertEquals("the bill holds what came", listOf(25.0), dao.billItems(billId).map { it.quantity })
        val today = ask(dao, Hudhud.Ask.Count(Hudhud.Thing.BILLS, VoiceQuestion.Window.TODAY))
        assertEquals("one bill, once", 1.0, num(today.figure), 0.0)
        assertEquals(12_500.0, lineNum(today, 0), 0.0001)
        assertEquals(-12_500.0, dao.liveBalance(rashid), 0.0001)
        assertEquals(env().getString(W.po_status_received), ask(dao, Hudhud.Ask.Paper(Hudhud.PaperOf.ORDER, listOf(rashid))).figure)

        // A binned supplier's order is still on the Orders screen's list (observeOrders asks no bin flag), as F79 says.
        dao.softDeleteParties(listOf(twin), now)
        assertEquals(2, dao.observeOrders().first().size)
    }
}
