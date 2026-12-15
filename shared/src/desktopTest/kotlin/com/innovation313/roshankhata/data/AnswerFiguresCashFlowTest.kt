// Plan item 5B, batch B6, domain L (the reports): F49 the cash flow outlook (what is promised in and due out over the next 30 days), F62 the
// bell's cash gap row, and the assistant's "next 30 days" card (AnswerAdvisor.next30), all read from CashFlow.load and CashFlow.outlook.
// NOT RUN where it was written (Room needs Gradle): CI's :shared:desktopTest is its first run; a failure names the figure, so read the code
// first (CashFlow.items, CashFlow.outlook, AnswerAdvisor.next30, LedgerAlerts.compute).
//
// The expected figures are worked out in the test from the rows it wrote, never read from the code under test.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Format
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class AnswerFiguresCashFlowTest : AnswerFigureBase() {

    private class Flow(val dao: KhataDao)

    /**
     * Ten parties, every promise a day of its own:
     * IN: Imran's plan of 6,000.60 (instalment 2,000.20, 1,000.10 paid) next due in 3 days: his next instalment 2,000.20; Twin Khan's
     * plan of 900 with no instalment in 10 days: all 900 left; Bilal's cheque of 1,500.50 in 5 days; Hamid's promised day (a harvest) in 20
     * days for his 3,000.30; Zahid's plan of 700.70 due yesterday (late: listed, not relied on); Bilal's cheque of 9,999.99 in 31 days (past
     * the 30) and a cheque of Kamran, a binned customer, of 888 in 4 days: neither counts.
     * OUT: a cheque written to Nasir of 2,000 in 7 days; Rashid's credit bill of 10,000.50 due in 12 days; Nadeem's of 5,000.05 due 2 days
     * ago (late: due now, so in the first week); Tariq's of 800 with no due day (counted, not dated).
     */
    private suspend fun flow(name: String): Flow {
        val dao = book(name)
        val imran = dao.insertParty(party("Imran Seeds", "0300 0000001"))
        val twin = dao.insertParty(party("Twin Khan", "0300 0000002"))
        val bilal = dao.insertParty(party("Bilal Traders", "0300 0000003"))
        val hamid = dao.insertParty(party("Hamid Khan", "0300 0000004").copy(harvestPromise = dayStart + 20 * day))
        val zahid = dao.insertParty(party("Zahid Kisan", "0300 0000005"))
        val kamran = dao.insertParty(party("Kamran Agro", "0300 0000006"))
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000007", customer = false))
        val rashid = dao.insertParty(party("Rashid Traders", "0300 0000008", customer = false))
        val nadeem = dao.insertParty(party("Nadeem Seeds", "0300 0000009", customer = false))
        val tariq = dao.insertParty(party("Tariq Feeds", "0300 1234567", customer = false))
        entry(dao, hamid, 3_000.30, true, now - 20 * day)
        suspend fun plan(who: Long, total: Double, due: Long, each: Double? = null) =
            dao.insertPlan(PaymentPlan(partyId = who, totalAmount = total, installmentAmount = each, nextDueDate = due, createdAt = now - 30 * day))
        val p1 = plan(imran, 6_000.60, dayStart + 3 * day, each = 2_000.20)
        dao.recordPlanPayment(p1, imran, 1_000.10, 0.0, "Instalment", null, now - 2 * day)
        plan(twin, 900.0, dayStart + 10 * day)
        plan(zahid, 700.70, dayStart - 1)
        suspend fun cheque(who: Long, amount: Double, received: Boolean, due: Long, number: String) =
            dao.insertCheque(Cheque(partyId = who, amount = amount, isReceived = received, chequeNumber = number, bankName = "Test Bank", dueDate = due, createdAt = now - 5 * day))
        cheque(bilal, 1_500.50, true, dayStart + 5 * day, "100001")
        cheque(bilal, 9_999.99, true, dayStart + 31 * day, "100002")
        cheque(kamran, 888.0, true, dayStart + 4 * day, "100003")
        cheque(nasir, 2_000.0, false, dayStart + 7 * day, "100004")
        dao.softDeleteParty(kamran, now)
        suspend fun credit(who: Long, total: Double, billDate: Long, due: Long?) {
            dao.insertSupplierBill(
                LedgerEntry(partyId = who, amount = total, isGiven = false, entryNumber = "", timestamp = billDate),
                SupplierBill(partyId = who, totalAmount = total, billDate = billDate, dueDate = due, isPaidInFull = false, createdAt = billDate),
                listOf(BillItem(billId = 0, productName = "Urea", quantity = 1.0, unit = "bag", rate = total))
            )
        }
        credit(rashid, 10_000.50, dayStart - 20 * day, dayStart + 12 * day)
        credit(nadeem, 5_000.05, dayStart - 30 * day, dayStart - 2 * day)
        credit(tariq, 800.0, dayStart - 10 * day, null)
        return Flow(dao)
    }

    /** F49 and F62: the card, the page's outlook and the bell's gap row say one set of figures. */
    @Test
    fun theNextThirtyDaysAreTheDatedPromisesAndDebtsAndTheBellSaysTheSameGap() = blocking {
        val f = flow("cashflow-30")
        val parties = f.dao.partiesWithBalanceOnce()
        val (items, undated) = CashFlow.load(f.dao, parties)
        val o = CashFlow.outlook(items, undated, dayStart, 30)
        assertEquals("F49 coming by hand: 2,000.20 + 900 + 1,500.50 + 3,000.30", dec("2000.20", "900", "1500.50", "3000.30"), o.coming, 0.0001)
        assertEquals(7_401.0, o.coming, 0.0001)
        assertEquals("F49 going by hand: the cheque 2,000 + Rashid's bill 10,000.50 + Nadeem's late 5,000.05", dec("2000", "10000.50", "5000.05"), o.going, 0.0001)
        assertEquals(17_000.55, o.going, 0.0001)
        assertEquals("one bill has no due day", 1, o.undatedBills)
        assertEquals("late promises to come in: Zahid's plan", 700.70, o.overdue.filter { it.kind.isIn }.sumOf { it.amount }, 0.0001)
        assertNotNull(o.gapWeek)
        assertEquals("the first week: 3,500.70 in (the plan, the cheque) against the late bill 5,000.05 due now", 1_499.35, o.gap, 0.0001)
        assertEquals("the gap starts today", dayStart, o.gapWeek!!.from)

        // The assistant's card.
        val card = ask(f.dao, Hudhud.Ask.Advise(Hudhud.AdviseOf.NEXT_30))
        assertEquals("the card's big figure is what is coming in", o.coming, num(card.figure), 0.0001)
        assertEquals("out", o.going, lineNum(card, 0), 0.0001)
        assertEquals("net by hand: 7,401 - 17,000.55", -9_599.55, lineNum(card, 1), 0.0001)
        assertEquals("the gap line: its last figure is the gap", o.gap, nums(card.lines[2].substringAfterLast(": ").ifEmpty { card.lines[2] }).last(), 0.0001)
        assertEquals("late promises", 700.70, lineNum(card, 3), 0.0001)
        assertEquals("the rows are the promised ones, soonest first", listOf(2_000.20, 1_500.50, 900.0, 3_000.30), card.rows.map { num(it.figure) })

        // F62: the bell's cash-gap row names the same gap.
        val gap = LedgerAlerts.compute(env().words, f.dao, { Format.money(it) }).first { it.kind == LedgerAlerts.Kind.CASHFLOW }
        assertEquals(o.gap, nums(gap.title).last(), 0.0001)
    }

    /** F49: a book with nothing dated says so in words, and a binned party's cheque is on no figure. */
    @Test
    fun aBookWithNothingDatedHasNoFigure() = blocking {
        val dao = book("cashflow-none")
        val kamran = dao.insertParty(party("Kamran Agro", "0300 0000001"))
        dao.insertCheque(Cheque(partyId = kamran, amount = 888.0, isReceived = true, chequeNumber = "100001", bankName = "Test Bank", dueDate = dayStart + 4 * day, createdAt = now))
        dao.softDeleteParty(kamran, now)
        val card = ask(dao, Hudhud.Ask.Advise(Hudhud.AdviseOf.NEXT_30))
        assertEquals("no figure on the card", null, card.figure)
        val (items, undated) = CashFlow.load(dao, dao.partiesWithBalanceOnce())
        assertEquals(0, items.size)
        assertEquals(0, undated)
    }
}
