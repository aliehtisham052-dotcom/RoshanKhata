// Plan item 5B, batch B6, domain L (the reports): F12 and F92 to F94, the Sale Insights page (this month, last month, last month so far, the
// percent, the day's figures, the twelve bars), and F13 and F14, the profit its card shows and the assistant says. NOT RUN where it was
// written (Room needs Gradle): CI's :shared:desktopTest is its first run; a failure names the card or the page figure, so read the answer
// code first (Insights.thisMonth, Profit.between, AnswerBook.period, AnswerFacts.collected and activity).
//
// The page is read at the cards' own clock (Insights.thisMonth(dao, now): midday today, AnswerFigureBase's `now`; the screens pass the real
// clock); Profit.thisMonth(dao, now) too (BC-1360, 16 Dec 2026). The book's days are the real days of the test run, set by AnswerFigureBase, and every "today"
// row is written a few milliseconds after midnight so it is in the past whenever the test runs. "This month" is the one month rule
// (MonthWindow, D15-19, BC-1300, 16 Dec 2026): the month start up to now, on the page, its bars and every card. The expected figures are worked out in the test from the rows it wrote (BigDecimal sums and
// the page's own windows), never read from the code under test.
package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.coroutines.flow.first

class AnswerFiguresInsightsTest : AnswerFigureBase() {

    private class Rec(val at: Long, val amount: Double)

    private fun sum(rows: List<Rec>, from: Long, to: Long): Double =
        rows.filter { it.at >= from && it.at < to }.fold(BigDecimal.ZERO) { s, r -> s.add(BigDecimal.valueOf(r.amount)) }
            .setScale(2, RoundingMode.HALF_UP).toDouble()

    /**
     * F12, F92, F93, F94: the page's month figures, the day's, the percent and the twelve bars on a book with every row that is not a sale
     * (a loan, an opening balance, a supplier's bill, a payment, a binned entry, a binned customer's live entry) and every window edge.
     */
    @Test
    fun theInsightsPageIsTheCountedRowsOfItsWindowsAndTheCardsSayTheSame() = blocking {
        val dao = book("insights-month")
        val imran = dao.insertParty(party("Imran Seeds", "0300 0000001"))
        val twin1 = dao.insertParty(party("Twin Khan", "0300 0000002"))
        val twin2 = dao.insertParty(party("Twin Khan", "0300 0000003"))
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000004", customer = false))
        val kamran = dao.insertParty(party("Kamran Agro", "0300 0000005"))
        val seed = dao.insertProduct(product("Seed", "kg"))
        val sales = ArrayList<Rec>()
        val entries = ArrayList<Long>()          // the time of every live entry of a live party: what 'entries today' counts
        suspend fun sale(who: Long, amount: Double, at: Long) { entry(dao, who, amount, true, at); sales += Rec(at, amount); entries += at }
        suspend fun other(who: Long, amount: Double, given: Boolean, at: Long, kind: String = EntryKind.NORMAL, loan: Boolean = false) {
            entry(dao, who, amount, given, at, kind = kind, loan = loan); entries += at
        }
        val m0 = monthEdge(0)
        val m1 = monthEdge(1)
        val lastStart = monthEdge(-1)

        // This month, the first moment, a few milliseconds after midnight today, and the last millisecond of the month (after now: in no
        // figure of this month until its time comes, D15-19):
        sale(imran, 1000.10, dayStart + 1)
        sale(twin1, 2000.20, m0)
        sale(twin2, 500.05, m1 - 1)
        walkIn(dao, dayStart + 3, listOf(soldLine(seed, "Seed", 1.0, "kg", 100.01)), paid = 100.01)    // a counter ticket: a sale, with no khata row
        sales += Rec(dayStart + 3, 100.01)
        // Last month: the first millisecond, the last millisecond, ten days in, and the last millisecond of the month before that.
        sale(imran, 400.04, lastStart + 1)
        sale(twin1, 600.06, m0 - 1)
        sale(twin2, 700.07, lastStart + 10 * day)
        sale(imran, 111.11, lastStart - 1)
        // The bars: one sale in each of the older months, and one a year back that is on no bar.
        for (k in 2..11) sale(twin1, k * 10 + 0.5, monthEdge(-k) + day)
        sale(twin1, 999.99, monthEdge(-12) + day)
        // Not sales:
        other(imran, 5_000.0, true, dayStart + 5, loan = true)                           // a Qarz-e-Hasna loan
        other(twin1, 6_000.0, true, dayStart + 5, kind = EntryKind.OPENING)              // money owed from before the book
        other(nasir, 4_000.40, false, dayStart + 2)                                      // a supplier's goods on credit
        other(imran, 300.30, false, dayStart + 2)                                        // a payment received
        dao.softDeleteEntry(entry(dao, imran, 8_000.0, true, dayStart + 2), now)         // binned
        entry(dao, kamran, 1_111.11, true, dayStart + 2)
        dao.softDeleteParty(kamran, now)                                                 // a binned customer with a live entry

        val page = Insights.thisMonth(dao, now)
        val clock = now
        val soFarEnd = minOf(lastStart + (clock + 1 - m0), m0)

        assertEquals("F12 (python sqlite3 replay): 1,000.10 + 2,000.20 + 100.01; the 500.05 dated the month's last millisecond is after now",
            3_100.31, sum(sales, m0, clock + 1), 0.0001)
        assertEquals("F12", 3_100.31, page.thisMonthTotal, 0.0001)
        assertEquals("F12 last month by hand: 400.04 + 600.06 + 700.07", 1_700.17, sum(sales, lastStart, m0), 0.0001)
        assertEquals("F12", 1_700.17, page.lastMonthTotal, 0.0001)
        assertEquals("F93: last month so far is last month cut at the same moment of the month (from its first moment, never past its end)",
            sum(sales, lastStart, soFarEnd), page.lastMonthSoFar, 0.0001)
        assertEquals("F08 the count of the month so far: two khata sales and the ticket (the post-dated one not yet)", 3, page.salesCount)

        // F93: the percent of this month over last month so far, rounded to the nearest whole percent (BC-1230: one rule, Insights.wholePercent).
        val soFar = sum(sales, lastStart, soFarEnd)
        val expectedPercent = BigDecimal.valueOf(sum(sales, m0, clock + 1) - soFar).multiply(BigDecimal(100))
            .divide(BigDecimal.valueOf(soFar), 9, RoundingMode.HALF_UP).setScale(0, RoundingMode.HALF_UP).toInt()
        assertEquals("F93", expectedPercent, page.changePercent)

        // F92: sold so far today and entries today; received today is F18 (a customer's payment and the ticket's cash).
        assertEquals("F92 sold so far today", sum(sales, dayStart, clock + 1), page.todayGiven, 0.0001)
        assertEquals("F92 received today by hand: the payment 300.30 and the ticket's cash 100.01", 400.31, page.todayReceived, 0.0001)
        assertEquals("F92 entries today: every live entry of a live party up to now, sales and loans and bills alike",
            entries.count { it >= dayStart && it < clock + 1 }, page.todayCount)

        // F94: twelve bars, oldest first, the month in progress last (so far, MonthWindow), each other one the sales of its calendar month.
        assertEquals(12, page.monthlySales.size)
        for (i in 0..11) {
            val from = monthEdge(i - 11)
            val to = if (i == 11) clock + 1 else monthEdge(i - 10)
            assertEquals("bar ${i + 1}", sum(sales, from, to), page.monthlySales[i].total, 0.0001)
            assertEquals(DateWords.format("MMM yyyy", from), page.monthlySales[i].fullLabel)
        }
        assertEquals("the year-old sale is on no bar", 12, page.monthlySales.size)
        assertEquals("this month's bar is the page's month figure", page.thisMonthTotal, page.monthlySales[11].total, 0.0001)

        // The assistant's cards say the page's figures.
        val month = ask(dao, Hudhud.Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.THIS_MONTH))
        assertEquals("the card for this month is the page's", page.thisMonthTotal, num(month.figure), 0.0001)
        val last = ask(dao, Hudhud.Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.LAST_MONTH))
        assertEquals("the card for last month is the page's", page.lastMonthTotal, num(last.figure), 0.0001)
        val got = ask(dao, Hudhud.Ask.Collected(VoiceQuestion.Window.TODAY))
        assertEquals("money received today: the page's", page.todayReceived, num(got.figure), 0.0001)
        // The activity card counts the day so far, as the page (BC-1361, fixed 16 Dec 2026; it read the whole day [midnight, midnight)):
        // an entry dated later today is in neither until its time comes.
        val activity = ask(dao, Hudhud.Ask.Activity(VoiceQuestion.Window.TODAY))
        assertEquals("entries today on the activity card", entries.count { it >= dayStart && it < clock + 1 }.toDouble(), lineNum(activity, 0), 0.0)
        assertEquals("the page's entries today", page.todayCount.toDouble(), lineNum(activity, 0), 0.0)
        val todaySale = ask(dao, Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY))
        assertEquals("today's sale card is the page's 'Given today' (BC-1361)", page.todayGiven, num(todaySale.figure), 0.0001)
    }

    private class Profits(
        val dao: KhataDao, val urea: Long, val dap: Long, val zinc: Long
    )

    /**
     * Invented book for the profit (F13, F14): Urea costs 3,000 a bag and DAP 5,000 (the owner's cost price on the product); Zinc has no cost
     * price but a purchase of 10 bags at 400 dated before the sale (a later purchase at 900 is not its cost). This month:
     * - Imran: 10 Urea at 3,500 and 2 DAP at 5,600 (46,200): profit 5,000 + 1,200.
     * - Twin Khan: 4 Urea at 3,250.50 (goods 13,002) written for 12,501: charged 12,501, profit 501.
     * - Imran: 2 Rope at 250 (no product): in the sales, no cost, left out of the profit.
     * - Imran: 1 Zinc at 700: costed at the average of the purchases up to the sale (400), profit 300.
     * - Imran brings back 1 Urea at 3,500: the sale and its cost are taken off, -500.
     * - Twin Khan is given 1 Urea free (a bonus line, no price): it costs 3,000, so -3,000.
     * - A counter ticket: 3 Urea at 3,400, cost 3,000 written on the line: profit 1,200; one of 1 Zinc at 700 with no cost on it: left out.
     * Expenses: a cashbook expense 700.07 and a staff advance 500.05 (a binned expense 999 and an income 90 are not). Last month: Imran 5
     * Urea at 3,400 (17,000, cost 15,000, profit 2,000).
     */
    private suspend fun profits(name: String): Profits {
        val dao = book(name)
        val imran = dao.insertParty(party("Imran Seeds", "0300 0000001"))
        val twin = dao.insertParty(party("Twin Khan", "0300 0000002"))
        val rashid = dao.insertParty(party("Rashid Traders", "0300 0000003", customer = false))
        val urea = dao.insertProduct(product("Urea", "bag", cost = 3_000.0))
        val dap = dao.insertProduct(product("DAP", "bag", cost = 5_000.0))
        val zinc = dao.insertProduct(product("Zinc", "bag"))
        dao.insertSupplierBill(null, SupplierBill(partyId = rashid, totalAmount = 4_000.0, billDate = dayStart - 5 * day, isPaidInFull = true, createdAt = now - 5 * day),
            listOf(BillItem(billId = 0, productName = "Zinc", quantity = 10.0, unit = "bag", rate = 400.0, productId = zinc)))
        dao.insertSupplierBill(null, SupplierBill(partyId = rashid, totalAmount = 4_500.0, billDate = dayStart + day, isPaidInFull = true, createdAt = now),
            listOf(BillItem(billId = 0, productName = "Zinc", quantity = 5.0, unit = "bag", rate = 900.0, productId = zinc)))
        entry(dao, imran, 46_200.0, true, dayStart + 1, items = listOf(line(urea, "Urea", 10.0, "bag", 3_500.0), line(dap, "DAP", 2.0, "bag", 5_600.0)))
        entry(dao, twin, 12_501.0, true, dayStart + 2, items = listOf(line(urea, "Urea", 4.0, "bag", 3_250.50)))
        entry(dao, imran, 500.0, true, dayStart + 3, items = listOf(line(null, "Rope", 2.0, "pc", 250.0)))
        entry(dao, imran, 700.0, true, dayStart + 4, items = listOf(line(zinc, "Zinc", 1.0, "bag", 700.0)))
        entry(dao, imran, 3_500.0, false, dayStart + 5, items = listOf(line(urea, "Urea", 1.0, "bag", 3_500.0)))
        entry(dao, twin, 0.0, true, dayStart + 6, items = listOf(line(urea, "Urea", 1.0, "bag", 0.0).copy(isBonus = true)))
        walkIn(dao, dayStart + 7, listOf(soldLine(urea, "Urea", 3.0, "bag", 3_400.0, costRate = 3_000.0)), paid = 10_200.0)
        walkIn(dao, dayStart + 8, listOf(soldLine(zinc, "Zinc", 1.0, "bag", 700.0)), paid = 700.0)
        dao.insertCashEntry(CashEntry(amount = 700.07, isIncome = false, category = "Rent", timestamp = dayStart + 9))
        dao.insertCashEntry(CashEntry(amount = 999.0, isIncome = false, category = "Rent", timestamp = dayStart + 9, isDeleted = true))
        dao.insertCashEntry(CashEntry(amount = 90.0, isIncome = true, category = "Other", timestamp = dayStart + 9))
        val staff = dao.insertStaff(Staff(name = "Hamid Khan", monthlySalary = 30_000.0))
        dao.insertStaffPayment(StaffPayment(staffId = staff, amount = 500.05, kind = Payroll.ADVANCE, timestamp = dayStart + 10))
        entry(dao, imran, 17_000.0, true, monthEdge(-1) + 1, items = listOf(line(urea, "Urea", 5.0, "bag", 3_400.0)))
        return Profits(dao, urea, dap, zinc)
    }

    /** F13 and F14: the month's profit as the page and the assistant say it, line by line. */
    @Test
    fun theMonthsProfitIsTheCostedLinesLessWhatCameBackAndTheExpenses() = blocking {
        val b = profits("insights-profit")
        val now0 = Profit.thisMonth(b.dao, now)
        assertEquals("F13 by hand: 5,000 + 1,200 + 501 + 300 - 500 - 3,000 + 1,200", dec("5000", "1200", "501", "300", "-500", "-3000", "1200"), now0.grossProfit, 0.0001)
        assertEquals(4_701.0, now0.grossProfit, 0.0001)
        assertEquals("the revenue those lines stand on: 46,200 + 12,501 + 700 - 3,500 + 0 + 10,200", 66_101.0, now0.coveredRevenue, 0.0001)
        assertEquals("every sale of the month (F07): the rope and the second ticket too, not the return", 70_801.0, now0.salesTotal, 0.0001)
        assertEquals("expenses: the cashbook's 700.07 and the staff's 500.05", dec("700.07", "500.05"), now0.expenses, 0.0001)
        assertEquals("net after expenses", 3_500.88, now0.netAfterExpenses, 0.0001)
        assertEquals("lines that went in: two, one, the zinc, the return, the bonus, the ticket", 7, now0.countedLines)
        assertEquals("lines left out: the rope and the ticket's zinc (no cost)", 2, now0.skippedLines)
        assertEquals("66,101 of 70,801 is 93.36%, cut to 93", 93, now0.coveragePercent)
        // F14: Zinc is costed at the 400 bought before the sale, not the 900 bought after.
        assertEquals("zinc earned 300 on a bag", 300.0, now0.products.first { it.productId == b.zinc }.profit, 0.0001)

        val card = ask(b.dao, Hudhud.Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.THIS_MONTH))
        assertEquals("the card's profit is the page's big figure", now0.grossProfit, num(card.figure), 0.0001)
        assertEquals("and its coverage line the page's percent", now0.coveragePercent!!.toDouble(), nums(card.lines.first()).first(), 0.0)

        val before = Profit.lastMonth(b.dao, now)
        assertEquals("last month by hand: 5 x (3,400 - 3,000)", 2_000.0, before.grossProfit, 0.0001)
        val lastCard = ask(b.dao, Hudhud.Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.LAST_MONTH))
        assertEquals(before.grossProfit, num(lastCard.figure), 0.0001)
        assertEquals("nothing was sold at a loss of coverage last month", 100, before.coveragePercent)
    }

    /**
     * F13: nothing costed at all reads as "no profit figure", not a profit of nought; a month with no sale has none either.
     */
    @Test
    fun aMonthWithNothingCostedHasNoProfitFigure() = blocking {
        val dao = book("insights-no-cost")
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001"))
        val rope = dao.insertProduct(product("Rope", "pc"))
        entry(dao, ali, 500.0, true, dayStart + 1, items = listOf(line(rope, "Rope", 2.0, "pc", 250.0)))
        val r = Profit.thisMonth(dao, now)
        assertEquals(500.0, r.salesTotal, 0.0001)
        assertTrue("no line was costed, so nothing was worked out", r.isEmpty)
        assertEquals(0, r.countedLines)
        assertEquals(1, r.skippedLines)
        val card = ask(dao, Hudhud.Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.THIS_MONTH))
        assertNull("the card gives no figure either", card.figure)
    }

    /**
     * BC-1230 (15 Dec 2026, found in batch B6; closed by the owner's one rule, rounded to the nearest whole percent): the Insights page
     * (phone and computer read [SaleInsights.changePercent]) and the assistant's trend card say ONE percent for the same two spans.
     * Invented example of the class: this month 1,129.00, last month 1,000.00 (12.9%): the page said "up 12%" (cut), the card "+13%".
     * Both now say 13; a fall of the same size says 13 on both too.
     */
    @Test
    fun theTrendCardAndInsightsSayOnePercent() = blocking {
        val dao = book("insights-percent")
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001"))
        entry(dao, ali, 1_129.0, true, dayStart + 1)
        entry(dao, ali, 1_000.0, true, monthEdge(-1) + 1)
        val page = Insights.thisMonth(dao, now)
        val card = ask(dao, Hudhud.Ask.Trend(VoiceQuestion.Window.THIS_MONTH))
        val said = nums(card.lines.first { it.contains("%") }).last()
        assertEquals("both read the same 129.00 change on 1,000.00", 12.9, 129.0 / 1_000.0 * 100.0, 0.0001)
        assertEquals("the page rounds 12.9 to 13, it no longer cuts it to 12", 13, page.changePercent)
        assertEquals(page.changePercent!!.toDouble(), said, 0.0)
    }

    /** BC-1230, the other way: this month 871.00 against 1,000.00 is a fall of 12.9%; the page (-13) and the card (13, with its minus) agree. */
    @Test
    fun aFallIsTheSamePercentOnTheCardAndOnInsights() = blocking {
        val dao = book("insights-percent-fall")
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001"))
        entry(dao, ali, 871.0, true, dayStart + 1)
        entry(dao, ali, 1_000.0, true, monthEdge(-1) + 1)
        val page = Insights.thisMonth(dao, now)
        val card = ask(dao, Hudhud.Ask.Trend(VoiceQuestion.Window.THIS_MONTH))
        val line = card.lines.first { it.contains("%") }
        assertEquals(-13, page.changePercent)
        assertEquals(-page.changePercent!!.toDouble(), nums(line).last(), 0.0)
        val plain = line.filter { Character.getType(it) != Character.FORMAT.toInt() }
        assertTrue("the card's percent carries its minus: $line", plain.contains("(−13%)"))
    }

    /**
     * BC-1300 and BC-1302 (D15-19, fixed 16 Dec 2026, engine batch E side): ONE rule for "this month", the month start up to now
     * (MonthWindow), the same as last month so far. Invented book read at a fixed clock, 10 March 2027 12:00 (UTC, the tests' zone): Ali
     * Raza bought 1,500.25 on 2 March and 10.10 at the very moment of reading, a walk-in ticket of 249.75 this morning; Bilal Khan's sale of
     * 2,000.00 is dated 20 March (post-dated) and his 20.20 a millisecond after now; 5,000.00 is dated 2 April. February: 1,000.00 on the 3rd,
     * 30.30 at 10 Feb 12:00:00.000 (the last moment of last month so far), 40.40 a millisecond later and 700.00 on the 25th. Invoices: 1,200.50
     * on 4 March and 333.33 at the first moment of March are this month's; 800.00 dated 25 March, 3,000.00 dated 5 April, a cancelled
     * 999.99, a quotation of 450.00 and 444.44 at the last millisecond of February are not.
     * Expected (python sqlite3 replay of salesTotalBetween / salesCountBetween with these rows, /tmp/be2/py/month_replay.py): this month
     * 1,760.10 (3 sales), last month so far 1,030.30, last month 1,770.70, +729.80 = 71% (70.83); the invoices 1,533.83 (2).
     * Before: the page read 3,780.30 and 278% (the whole calendar month) while the trend card read 1,760.10 and 71%; the computer's
     * Documents page read 5,333.83 (no upper bound) and the invoices card 2,333.83 (the whole month).
     */
    @Test
    fun theMonthIsTheMonthStartUpToNowOnThePageTheCardsAndTheDocumentsPage() = blocking {
        fun at(y: Int, m: Int, d: Int, h: Int = 0, ms: Long = 0L): Long = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear(); set(y, m - 1, d, h, 0, 0)
        }.timeInMillis + ms
        dayStart = at(2027, 3, 10)
        now = at(2027, 3, 10, 12)
        val dao = book("insights-month-rule")
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001"))
        val bilal = dao.insertParty(party("Bilal Khan", "0300 0000002"))
        val seed = dao.insertProduct(product("Seed", "kg"))
        entry(dao, ali, 1_500.25, true, at(2027, 3, 2, 9))
        entry(dao, bilal, 2_000.0, true, at(2027, 3, 20, 10))          // post-dated this month: not yet
        entry(dao, ali, 5_000.0, true, at(2027, 4, 2, 10))             // next month
        entry(dao, ali, 10.10, true, now)                              // the moment of reading: in
        entry(dao, bilal, 20.20, true, now + 1)                        // a millisecond after: not yet
        walkIn(dao, at(2027, 3, 10, 8), listOf(soldLine(seed, "Seed", 1.0, "kg", 249.75)), paid = 249.75)
        entry(dao, bilal, 1_000.0, true, at(2027, 2, 3, 10))
        entry(dao, ali, 30.30, true, at(2027, 2, 10, 12))              // the last moment of last month so far
        entry(dao, bilal, 40.40, true, at(2027, 2, 10, 12, 1L))        // a millisecond past it
        entry(dao, ali, 700.0, true, at(2027, 2, 25, 10))

        val window = MonthWindow.thisMonth(now)
        assertEquals("the month start", at(2027, 3, 1), window.first)
        assertEquals("up to now", now + 1, window.second)
        assertEquals("last month so far ends a millisecond after 10 Feb 12:00", at(2027, 2, 10, 12, 1L), MonthWindow.lastMonthSoFar(now).second)

        val page = Insights.thisMonth(dao, now)
        assertEquals("this month so far (python replay)", 1_760.10, page.thisMonthTotal, 0.0001)
        assertEquals(3, page.salesCount)
        assertEquals("last month so far", 1_030.30, page.lastMonthSoFar, 0.0001)
        assertEquals("last month", 1_770.70, page.lastMonthTotal, 0.0001)
        assertEquals("70.83% rounds to 71", 71, page.changePercent)
        assertEquals("the bar of the month in progress is the page's figure", 1_760.10, page.monthlySales[11].total, 0.0001)

        // The cards say the page's figures and percent.
        val trend = ask(dao, Hudhud.Ask.Trend(VoiceQuestion.Window.THIS_MONTH))
        assertEquals("the card's now", page.thisMonthTotal, lineNum(trend, 1), 0.0001)
        assertEquals("the card's same days before", page.lastMonthSoFar, lineNum(trend, 2), 0.0001)
        assertEquals("the change", 729.80, num(trend.figure), 0.0001)
        assertEquals("one percent", page.changePercent!!.toDouble(), nums(trend.lines.first { it.contains("%") }).last(), 0.0)
        assertEquals("this month's sale card", page.thisMonthTotal, num(ask(dao, Hudhud.Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.THIS_MONTH)).figure), 0.0001)
        assertEquals("the month's sale figure", page.thisMonthTotal, num(ask(dao, Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_MONTH)).figure), 0.0001)
        assertEquals("last month's card", page.lastMonthTotal, num(ask(dao, Hudhud.Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.LAST_MONTH)).figure), 0.0001)

        // The invoices: the computer's Documents page (InvoiceSummary.monthMoney over observeInvoicesFrom the month start) and the card.
        suspend fun doc(name: String, at: Long, total: Double, kind: String = DocKind.INVOICE): Long = dao.saveInvoiceWithItems(
            Invoice(customerName = name, invoiceDate = at, createdAt = at, kind = kind),
            listOf(InvoiceItem(invoiceId = 0, itemName = "Seed", quantity = 1.0, unit = "bag", rate = total)))
        doc("Ali Raza", at(2027, 3, 4, 10), 1_200.50)
        doc("Bilal Khan", at(2027, 3, 25, 10), 800.0)                  // post-dated this month
        doc("Ali Raza", at(2027, 4, 5, 10), 3_000.0)                   // post-dated into April
        dao.cancelDocument(doc("Noor Seeds", at(2027, 3, 9, 10), 999.99))
        doc("Ali Raza", at(2027, 3, 9, 11), 450.0, DocKind.QUOTATION)
        doc("Hamid Traders", at(2027, 3, 1), 333.33)                   // the first moment of the month
        doc("Hamid Traders", at(2027, 3, 1) - 1, 444.44)               // the last millisecond of February
        val fromMonth = dao.observeInvoicesFrom(window.first).first()
        assertEquals("the Documents page's month money (python replay)", 1_533.83, InvoiceSummary.monthMoney(fromMonth, now), 0.0001)
        val card = ask(dao, Hudhud.Ask.Count(Hudhud.Thing.INVOICES, VoiceQuestion.Window.THIS_MONTH))
        assertEquals("the invoices card: two", 2.0, num(card.figure), 0.0)
        assertEquals("and the page's money", InvoiceSummary.monthMoney(fromMonth, now), lineNum(card, 0), 0.0001)
    }
    /**
     * BC-1360 (money; fixed 16 Dec 2026, batch G figures; D15-19): the month's profit and the assistant's other this-month cards read the
     * month start up to now, as the page's sales beside them. Invented, read at noon today: Ali Raza bought 1 Urea (cost 600.00) for
     * 1,000.00 this morning; a sale of 1 DAP (cost 1,500.00) for 2,000.00, an expense of 300.30 and a payment of 700.70 are dated tonight
     * (post-dated); a payment of 10.01 is stamped at the very moment of reading. Python sqlite3 replay over [first of the month, now + 1):
     * profit 400.00, expenses 100.10, net 299.90, money in 260.26,
     * sales 1,000.00; over the whole calendar month (what the profit read before) 900.00, 400.40, 499.60, 950.95 and 3,000.00.
     */
    @Test
    fun theMonthsProfitAndTheMonthCardsAreTheMonthSoFar() = blocking {
        val dao = book("insights-month-so-far")
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001"))
        val urea = dao.insertProduct(product("Urea", "bag", cost = 600.0))
        val dap = dao.insertProduct(product("DAP", "bag", cost = 1_500.0))
        val tonight = dayEnd - 1                                                     // later today: still this month, not yet done
        entry(dao, ali, 1_000.0, true, dayStart + 1, items = listOf(line(urea, "Urea", 1.0, "bag", 1_000.0)))
        entry(dao, ali, 2_000.0, true, tonight, items = listOf(line(dap, "DAP", 1.0, "bag", 2_000.0)))
        dao.insertCashEntry(CashEntry(amount = 100.10, isIncome = false, category = "Rent", timestamp = dayStart + 2))
        dao.insertCashEntry(CashEntry(amount = 300.30, isIncome = false, category = "Tea", timestamp = tonight))
        entry(dao, ali, 250.25, false, dayStart + 3)                                 // a payment received this morning
        entry(dao, ali, 700.70, false, tonight)                                      // one dated tonight
        entry(dao, ali, 10.01, false, now)                                           // one at the very moment of reading (BC-1413)

        val page = Profit.thisMonth(dao, now)
        assertEquals("the page's profit: the morning's sale only", 400.0, page.grossProfit, 0.0001)
        assertEquals("its expenses: the rent only", 100.10, page.expenses, 0.0001)
        assertEquals("net after expenses", 299.90, page.netAfterExpenses, 0.0001)
        assertEquals("its sales are the page's sales", Insights.thisMonth(dao, now).thisMonthTotal, page.salesTotal, 0.0001)
        assertEquals(1_000.0, page.salesTotal, 0.0001)
        assertEquals("the calendar month it read before", 900.0, Profit.between(dao, monthEdge(0), monthEdge(1)).grossProfit, 0.0001)

        val card = ask(dao, Hudhud.Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.THIS_MONTH))
        assertEquals("the assistant's profit card is the page's", page.grossProfit, num(card.figure), 0.0001)
        val figure = ask(dao, Hudhud.Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH))
        assertEquals(page.grossProfit, num(figure.figure), 0.0001)
        val got = ask(dao, Hudhud.Ask.Collected(VoiceQuestion.Window.THIS_MONTH))
        assertEquals("money in this month: the morning's payment and the one at the moment of reading", 260.26, num(got.figure), 0.0001)
        // BC-1413: the page's 'Received today' and 'Entries today' read the day so far up to and with the moment of reading, as the cards.
        val day = Insights.thisMonth(dao, now)
        assertEquals("received today, page = card", num(ask(dao, Hudhud.Ask.Collected(VoiceQuestion.Window.TODAY)).figure), day.todayReceived, 0.0001)
        assertEquals(260.26, day.todayReceived, 0.0001)
        assertEquals("entries today, page = card", lineNum(ask(dao, Hudhud.Ask.Activity(VoiceQuestion.Window.TODAY)), 0), day.todayCount.toDouble(), 0.0)
        assertEquals("the morning's sale, two payments: 3 entries so far", 3, day.todayCount)
        val cash = ask(dao, Hudhud.Ask.Cashbook(VoiceQuestion.Window.THIS_MONTH))
        assertEquals("the cashbook's money out this month: the rent only", 100.10, lineNum(cash, 2), 0.0001)
        // Today's profit card (a day's profit is on no screen) reads the day so far by the same rule (BC-1361).
        val today = ask(dao, Hudhud.Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.TODAY))
        assertEquals(400.0, num(today.figure), 0.0001)
    }
}
