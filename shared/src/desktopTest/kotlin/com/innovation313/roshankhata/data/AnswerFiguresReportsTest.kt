// Plan item 5B, batch B6, domain L (the reports): F91 the Khata Report's four figures over a window, F09 F10 F11 the Sales report's
// revenue, gross profit and net profit, beside the cards that say the same figures (the sales card, the profit card). NOT RUN where it was
// written (Room needs Gradle): CI's :shared:desktopTest is its first run; a failure names the figure, so read the code first
// (KhataDao.entriesInRangeTotals, SalesReport.compute, Profit.between, AnswerBook.period).
//
// The expected figures are worked out in the test from the rows it wrote (BigDecimal sums), never read from the code under test.
package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class AnswerFiguresReportsTest : AnswerFigureBase() {

    private class Rec(val at: Long, val amount: Double, val given: Boolean, val partyId: Long)

    private fun sum(rows: List<Rec>, given: Boolean): Double =
        rows.filter { it.given == given }.fold(BigDecimal.ZERO) { s, r -> s.add(BigDecimal.valueOf(r.amount)) }.setScale(2, RoundingMode.HALF_UP).toDouble()

    /**
     * F91: the Khata Report over a window, both ends in (the last millisecond of the last day is in), as the phone's summary card reads it
     * (`entriesInRangeTotals`) and as the computer adds the same rows (`entriesInRange`). Every live khata row counts: a loan, an opening
     * balance, a supplier's bill; the binned entry and a binned customer's live entry do not. 'Gave' is not the sales and 'got' is not the
     * money received.
     */
    @Test
    fun theKhataReportsFourFiguresAreTheLiveRowsOfItsWindowBothEndsIn() = blocking {
        val dao = book("report-khata")
        val imran = dao.insertParty(party("Imran Seeds", "0300 0000001"))
        val twin1 = dao.insertParty(party("Twin Khan", "0300 0000002"))
        val twin2 = dao.insertParty(party("Twin Khan", "0300 0000003"))
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000004", customer = false))
        val kamran = dao.insertParty(party("Kamran Agro", "0300 0000005"))
        val from = dayStart - 2 * day
        val to = dayEnd - 1                                                    // the last millisecond of today
        val all = ArrayList<Rec>()
        suspend fun row(who: Long, amount: Double, given: Boolean, at: Long, kind: String = EntryKind.NORMAL, loan: Boolean = false) {
            entry(dao, who, amount, given, at, kind = kind, loan = loan); all += Rec(at, amount, given, who)
        }
        row(imran, 1000.10, true, from)                      // the first moment of the window: in
        row(imran, 200.20, false, from - 1)                  // the last millisecond before it: out
        row(twin1, 300.30, true, to)                         // the last millisecond of the window: in
        row(twin2, 400.40, false, to + 1)                    // the first moment after it: out
        row(twin2, 50.05, true, now)
        row(nasir, 4_000.40, false, now)                     // a supplier's goods on credit: a 'got', not money received
        row(imran, 600.06, true, now, kind = EntryKind.OPENING)
        row(twin1, 700.70, true, now, loan = true)
        dao.softDeleteEntry(entry(dao, imran, 999.0, true, now), now)                      // binned
        entry(dao, kamran, 1_111.11, true, now)
        dao.softDeleteParty(kamran, now)                                                   // a binned customer's live entry

        val inWindow = all.filter { it.at in from..to }
        val phone = dao.entriesInRangeTotals(from, to)
        assertEquals("entries by hand: the six rows of the window", 6, phone.entryCount)
        assertEquals("gave by hand: 1,000.10 + 300.30 + 50.05 + 600.06 + 700.70", 2_651.21, sum(inWindow, true), 0.0001)
        assertEquals(sum(inWindow, true), phone.gaveTotal, 0.0001)
        assertEquals("got by hand: the supplier's 4,000.40", 4_000.40, sum(inWindow, false), 0.0001)
        assertEquals(sum(inWindow, false), phone.gotTotal, 0.0001)
        assertEquals("parties by hand: Imran, the first Twin Khan, the second Twin Khan, Nasir", 4, phone.partyCount)

        // The computer adds the same rows itself: one figure on both platforms.
        val rows = dao.entriesInRange(from, to)
        assertEquals(phone.entryCount, rows.size)
        assertEquals(phone.gaveTotal, rows.filter { it.isGiven }.sumOf { it.amount }, 0.0001)
        assertEquals(phone.gotTotal, rows.filter { !it.isGiven }.sumOf { it.amount }, 0.0001)
        assertEquals("two parties of one name are two", 4, rows.map { it.partyId }.distinct().size)
        assertEquals("the newest rows first, as the phone's list: the last millisecond of the window is the newest", 3, dao.entriesInRangeNewest(from, to, 3).size)

        // An open window (all time) takes the two rows outside this one too.
        val whole = dao.entriesInRangeTotals(0L, Long.MAX_VALUE)
        assertEquals(8, whole.entryCount)
        assertEquals("all time: gave is the same, got adds 200.20 and 400.40", 4_601.0, whole.gotTotal, 0.0001)

        // 'Gave' is not the sales (F07): the loan and the opening balance are in it, and not in the sales.
        assertEquals("the sales of the window by hand: 1,000.10 + 300.30 + 50.05", 1_350.45, dao.salesTotalBetween(from, to + 1), 0.0001)
        assertFalse("the report's gave is not the sales", Math.abs(phone.gaveTotal - dao.salesTotalBetween(from, to + 1)) < 0.005)
    }

    private class Shop(val dao: KhataDao, val urea: Long, val dap: Long, val zinc: Long)

    /**
     * The invented month of the report: Imran takes 10 Urea at 3,500 and 2 DAP at 5,600 (46,200) and Twin Khan 4 Urea at 3,250.50
     * (13,002), both on the khata; a counter ticket of 3 Urea at 3,400 with its cost 3,000 on the line (10,200), and one of 1 Zinc at 700
     * whose cost nobody wrote (700). Urea costs 3,000 a bag and DAP 5,000 (the owner's cost price), Zinc has none. Expenses: the cashbook's
     * 700.07 and a staff advance of 500.05. Not in the month: a loan, a binned sale, last month's sale.
     */
    private suspend fun shop(name: String): Shop {
        val dao = book(name)
        val imran = dao.insertParty(party("Imran Seeds", "0300 0000001"))
        val twin = dao.insertParty(party("Twin Khan", "0300 0000002"))
        val urea = dao.insertProduct(product("Urea", "bag", cost = 3_000.0))
        val dap = dao.insertProduct(product("DAP", "bag", cost = 5_000.0))
        val zinc = dao.insertProduct(product("Zinc", "bag"))
        entry(dao, imran, 46_200.0, true, dayStart + 1, items = listOf(line(urea, "Urea", 10.0, "bag", 3_500.0), line(dap, "DAP", 2.0, "bag", 5_600.0)))
        entry(dao, twin, 13_002.0, true, dayStart + 2, items = listOf(line(urea, "Urea", 4.0, "bag", 3_250.50)))
        walkIn(dao, dayStart + 3, listOf(soldLine(urea, "Urea", 3.0, "bag", 3_400.0, costRate = 3_000.0)), paid = 10_200.0)
        walkIn(dao, dayStart + 4, listOf(soldLine(zinc, "Zinc", 1.0, "bag", 700.0)), paid = 700.0)
        dao.insertCashEntry(CashEntry(amount = 700.07, isIncome = false, category = "Rent", timestamp = dayStart + 5))
        val staff = dao.insertStaff(Staff(name = "Hamid Khan", monthlySalary = 30_000.0))
        dao.insertStaffPayment(StaffPayment(staffId = staff, amount = 500.05, kind = Payroll.ADVANCE, timestamp = dayStart + 6))
        entry(dao, imran, 5_000.0, true, dayStart + 7, loan = true)
        dao.softDeleteEntry(entry(dao, imran, 8_000.0, true, dayStart + 8, items = listOf(line(urea, "Urea", 1.0, "bag", 8_000.0))), now)
        entry(dao, imran, 17_000.0, true, monthEdge(-1) + 1, items = listOf(line(urea, "Urea", 5.0, "bag", 3_400.0)))
        return Shop(dao, urea, dap, zinc)
    }

    /** F09, F10, F11: the Sales report's revenue, gross profit and net profit, the sales card and the profit card of the same month. */
    @Test
    fun theSalesReportsRevenueGrossAndNetAreTheCostedLinesOfTheMonth() = blocking {
        val s = shop("report-sales")
        val report = SalesReport.compute(s.dao, monthEdge(0), monthEdge(1))
        assertEquals("F09 by hand: 46,200 + 13,002 + 10,200 + 700", dec("46200", "13002", "10200", "700"), report.revenue, 0.0001)
        assertEquals(70_102.0, report.revenue, 0.0001)
        assertEquals("the revenue whose cost is known: all but the zinc ticket", 69_402.0, report.costKnownRevenue, 0.0001)
        assertEquals("cost by hand: 30,000 + 10,000 + 12,000 + 9,000", 61_000.0, report.cost, 0.0001)
        assertEquals("F10 by hand: 69,402 - 61,000", 8_402.0, report.grossProfit, 0.0001)
        assertEquals("F11 by hand: 8,402 - (700.07 + 500.05)", 7_201.88, report.netProfit, 0.0001)
        assertFalse("a line has no cost, so the page gives no net figure (a dash)", report.costComplete)
        assertNull(report.netOrNull)
        assertEquals(8_402.0, report.grossOrNull!!, 0.0001)
        assertEquals("expenses the report takes off: the cashbook's and the staff's pay", 1_200.12, report.expenses, 0.0001)
        val urea = report.byItem.first { it.key == "Urea" }
        assertEquals("Urea by hand: 35,000 + 13,002 + 10,200", 58_202.0, urea.revenue, 0.0001)
        assertEquals("Urea profit by hand: 58,202 - 51,000", 7_202.0, urea.profit!!, 0.0001)
        assertNull("Zinc has no cost: no profit figure for it", report.byItem.first { it.key == "Zinc" }.profit)

        // The sales card says the report's revenue (no tax and no discount in this book, so D2 does not part them).
        val sales = ask(s.dao, Hudhud.Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.THIS_MONTH))
        assertEquals(report.revenue, num(sales.figure), 0.0001)
        // The profit card is Insights' rule, which reads the same gross here (ReportsAgreeTest holds the pair on a larger book), and its net
        // after the same expenses; the report keeps its net back for the dash.
        val profit = Profit.thisMonth(s.dao, now)
        assertEquals(report.grossProfit, profit.grossProfit, 0.0001)
        assertEquals(report.netProfit, profit.netAfterExpenses, 0.0001)
        val card = ask(s.dao, Hudhud.Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.THIS_MONTH))
        assertEquals(report.grossProfit, num(card.figure), 0.0001)
        assertEquals("69,402 of 70,102 is 99.001%, cut to 99 (BC-1303: the hand sum once said 98.99)", 99.0, nums(card.lines.first()).first(), 0.0)
    }
}
