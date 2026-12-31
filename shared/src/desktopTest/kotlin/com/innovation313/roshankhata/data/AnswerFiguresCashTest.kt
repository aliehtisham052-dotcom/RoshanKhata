// Plan item 5B, batch B4, domain F (cashbook / day book): F19 the cashbook's money in and out (the screen's three figures), F77 the
// cashbook over a span (Hudhud's card), F26 the [from, to) wrappers of the (from, to] cash sums, F20 the cash part of the cashbook,
// F23 the drawer by the books, F24 and F78 a closed day's count and its difference, F25 the working day, F61 the bell's "yesterday's
// drawer was not counted". NOT RUN where it was written (Room needs Gradle): CI's :shared:desktopTest is its first run; a failure names
// the card, so read the answer code first (AnswerFacts.cashbook, AnswerBook.drawer, AnswerCounterFacts.dayCount, LedgerAlerts.compute).
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Format
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * The expected figures are worked out in the test from the rows it wrote (BigDecimal sums, a filter on the dates), never read from the
 * code under test. The cashbook is money that moved: every live row counts whatever its category or way of paying; only the drawer
 * asks for cash. Nothing here is counted twice: a row is in the span it was written in and in no other.
 */
class AnswerFiguresCashTest : AnswerFigureBase() {

    private class Cash(val at: Long, val amount: String, val income: Boolean, val cash: Boolean)

    private fun sum(rows: List<Cash>): Double =
        rows.fold(BigDecimal.ZERO) { s, r -> s.add(BigDecimal(r.amount)) }.setScale(2, RoundingMode.HALF_UP).toDouble()

    private fun less(a: Double, b: Double): Double =
        BigDecimal.valueOf(a).subtract(BigDecimal.valueOf(b)).setScale(2, RoundingMode.HALF_UP).toDouble()

    /** F19, F77 and F26: today, yesterday, the month and last month, with a row on every edge; the whole book on the screen's queries. */
    @Test
    fun theCashbooksInOutAndNetAreItsLiveRowsOfTheSpan() = blocking {
        val dao = book("cash-spans")
        val live = ArrayList<Cash>()
        suspend fun row(amount: String, income: Boolean, at: Long, category: String, method: String? = null) {
            dao.insertCashEntry(CashEntry(amount = amount.toDouble(), isIncome = income, category = category, timestamp = at, paymentMethod = method))
            live += Cash(at, amount, income, method == null || method == PaymentMethod.CASH)
        }
        row("1000.10", true, dayStart, CashCategory.SALE)                       // the first moment of today: in today
        row("2000.20", true, dayStart - 1, "Old stock sold")                    // the last millisecond of yesterday
        row("300.30", false, dayEnd - 1, "Rent", PaymentMethod.BANK)            // the last millisecond of today, paid by bank: still money out
        row("400.40", false, dayEnd, "Tea")                                     // the first moment of tomorrow: not today
        row("50.05", true, now, "", PaymentMethod.ONLINE)                       // no category, came online: still money in
        row("60.06", false, now - hour, CashCategory.RETURN)                    // a walk-in's refund: money out of the cashbook
        row("70.07", true, monthEdge(0), "Scrap sold")                          // the first moment of the month
        row("80.08", false, monthEdge(0) - 1, "Electricity")                    // the last millisecond of last month
        row("90.09", true, monthEdge(1) - 1, "Scrap sold")                      // the last millisecond of the month
        row("10.01", false, monthEdge(1), "Tea")                                // the first moment of next month
        val binned = dao.insertCashEntry(CashEntry(amount = 9_999.0, isIncome = true, category = "Sale", timestamp = now))
        dao.softDeleteCashEntry(binned, now)                                    // in the recycle bin: in no figure

        fun moneyIn(from: Long, to: Long) = sum(live.filter { it.income && it.at >= from && it.at < to })
        fun moneyOut(from: Long, to: Long) = sum(live.filter { !it.income && it.at >= from && it.at < to })

        // F77: the card's three figures over [from, to).
        suspend fun checkSpan(window: VoiceQuestion.Window?, from: Long, to: Long) {
            val card = ask(dao, Hudhud.Ask.Cashbook(window))
            assertEquals("money in, $window", moneyIn(from, to), lineNum(card, 1), 0.0001)
            assertEquals("money out, $window", moneyOut(from, to), lineNum(card, 2), 0.0001)
            assertEquals("net, $window", less(moneyIn(from, to), moneyOut(from, to)), num(card.figure), 0.0001)
        }
        // Today and this month are so far (MonthWindow, BC-1360/BC-1361 fixed 16 Dec 2026): a row dated later today or later this month
        // is in neither until its time comes; yesterday and last month are whole.
        checkSpan(null, dayStart, now + 1)                                          // no span said: today so far
        checkSpan(VoiceQuestion.Window.TODAY, dayStart, now + 1)
        checkSpan(VoiceQuestion.Window.YESTERDAY, dayStart - day, dayStart)
        checkSpan(VoiceQuestion.Window.THIS_MONTH, monthEdge(0), now + 1)
        checkSpan(VoiceQuestion.Window.LAST_MONTH, monthEdge(-1), monthEdge(0))
        // The hand figures hold unless today is the first or the last day of the month (then a month-edge row falls in today too).
        if (monthEdge(0) < dayStart && monthEdge(1) > dayEnd) {
            val today = ask(dao, Hudhud.Ask.Cashbook(VoiceQuestion.Window.TODAY))
            assertEquals("in today by hand: 1,000.10 + 50.05", dec("1000.10", "50.05"), lineNum(today, 1), 0.0001)
            assertEquals("out today so far by hand: 60.06 (the rent dated tonight is not yet)", dec("60.06"), lineNum(today, 2), 0.0001)
            assertEquals("net today so far by hand: 1,050.15 - 60.06", 990.09, num(today.figure), 0.0001)
        }

        // F19's DAO flows still add the whole table (rows dated ahead included); the screens read CashTotals (BC-1414).
        val allIn = sum(live.filter { it.income })
        val allOut = sum(live.filter { !it.income })
        assertEquals(allIn, dao.observeCashIncome().first(), 0.0001)
        assertEquals(allOut, dao.observeCashExpense().first(), 0.0001)
        assertEquals(allIn, dao.cashIncomeOnce(), 0.0001)
        assertEquals(allOut, dao.cashExpenseOnce(), 0.0001)
        // D15-06 (15 Dec 2026): over a year or the whole book the card adds up the money in, out and net and lists no rows; the whole
        // book's figures are the screen's own (F19, rows dated ahead included), a year's are its [from, to) rows (F26).
        fun yearEdge(offset: Int): Long = java.util.Calendar.getInstance().apply {
            timeInMillis = dayStart
            set(java.util.Calendar.DAY_OF_YEAR, 1)
            add(java.util.Calendar.YEAR, offset)
        }.timeInMillis
        // This year runs: up to now (D15-25, BC-1410), so the rows dated tonight and later this month are not in it yet.
        val year = ask(dao, Hudhud.Ask.Cashbook(VoiceQuestion.Window.THIS_YEAR))
        assertEquals("money in, this year so far", moneyIn(yearEdge(0), now + 1), lineNum(year, 1), 0.0001)
        assertEquals("money out, this year so far", moneyOut(yearEdge(0), now + 1), lineNum(year, 2), 0.0001)
        assertEquals("net, this year so far", less(moneyIn(yearEdge(0), now + 1), moneyOut(yearEdge(0), now + 1)), num(year.figure), 0.0001)
        assertTrue("no rows over a year", year.rows.isEmpty())
        // The whole book up to now (D15-25, BC-1414): the Cashbook screen's two figures (CashTotals) and the card are one, and a row dated
        // ahead (tonight's rent, tomorrow's tea, the month's last-millisecond scrap and next month's tea) is in neither until its time.
        val whole = ask(dao, Hudhud.Ask.Cashbook(VoiceQuestion.Window.ALL_TIME))
        assertEquals("money in, whole book so far", moneyIn(0L, now + 1), lineNum(whole, 1), 0.0001)
        assertEquals("money out, whole book so far", moneyOut(0L, now + 1), lineNum(whole, 2), 0.0001)
        assertEquals("net, whole book so far", less(moneyIn(0L, now + 1), moneyOut(0L, now + 1)), num(whole.figure), 0.0001)
        val screen = CashTotals.soFar(dao, now)
        assertEquals("the screen's Money in is the card's", lineNum(whole, 1), screen.first, 0.0001)
        assertEquals("the screen's Money out is the card's", lineNum(whole, 2), screen.second, 0.0001)
        assertEquals("the screen's flow says the same at the held clock", screen, CashTotals.observe(dao, clock = { now }).first())
        assertTrue("rows dated ahead exist and are left out", allOut > moneyOut(0L, now + 1))
        assertTrue("no rows over the whole book", whole.rows.isEmpty())
        // No row is in two spans: today's and yesterday's rows together are the two days' rows so far. Up to now, as the card's today is: on a
        // month's last day the month's last-millisecond scrap is dated tonight (BC-3918, seen on 31 Dec 2026).
        val twoDays = lineNum(ask(dao, Hudhud.Ask.Cashbook(VoiceQuestion.Window.TODAY)), 1) + lineNum(ask(dao, Hudhud.Ask.Cashbook(VoiceQuestion.Window.YESTERDAY)), 1)
        assertEquals(dao.cashbookTotalOver(true, dayStart - day, now + 1), twoDays, 0.0001)

        // F26: the (from, to] sums read through their wrappers are the same [from, to) rows; F20 keeps only cash (no way said is cash).
        assertEquals(moneyIn(dayStart, dayEnd), dao.cashbookTotalOver(true, dayStart, dayEnd), 0.0001)
        assertEquals(moneyOut(dayStart, dayEnd), dao.cashbookTotalOver(false, dayStart, dayEnd), 0.0001)
        assertEquals(sum(live.filter { it.income && it.at > dayStart && it.at <= dayEnd }), dao.cashbookTotalBetween(true, dayStart, dayEnd), 0.0001)
        assertEquals(sum(live.filter { !it.income && it.at > dayStart && it.at <= dayEnd }), dao.cashbookTotalBetween(false, dayStart, dayEnd), 0.0001)
        assertEquals(sum(live.filter { it.income && it.cash && it.at >= dayStart && it.at < dayEnd }), dao.cashbookCashOver(true, dayStart, dayEnd), 0.0001)
        assertEquals(sum(live.filter { !it.income && it.cash && it.at >= dayStart && it.at < dayEnd }), dao.cashbookCashOver(false, dayStart, dayEnd), 0.0001)
    }

    /** An empty cashbook, and a span with no row, give no figure: never a nought. */
    @Test
    fun aCashbookWithNoRowInTheSpanGivesNoFigure() = blocking {
        val dao = book("cash-empty")
        assertNull(ask(dao, Hudhud.Ask.Cashbook(VoiceQuestion.Window.TODAY)).figure)
        assertNull("an empty book over the whole book (D15-06)", ask(dao, Hudhud.Ask.Cashbook(VoiceQuestion.Window.ALL_TIME)).figure)
        dao.insertCashEntry(CashEntry(amount = 125.25, isIncome = true, category = "Sale", timestamp = dayStart - 1))
        assertNull("yesterday's row is not today's", ask(dao, Hudhud.Ask.Cashbook(VoiceQuestion.Window.TODAY)).figure)
        assertEquals(125.25, num(ask(dao, Hudhud.Ask.Cashbook(VoiceQuestion.Window.YESTERDAY)).figure), 0.0001)
    }

    /** F20 and F23: the drawer is the last count plus the cash that moved since, in the cashbook and in the khata, and nothing else. */
    @Test
    fun theDrawerIsTheLastCountPlusTheCashThatMovedSince() = blocking {
        val dao = book("cash-drawer")
        val imran = dao.insertParty(party("Imran Seeds", "0300 0000001"))
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000004", customer = false))
        var n = 0
        suspend fun cash(amount: Double, income: Boolean, at: Long, method: String? = null) =
            dao.insertCashEntry(CashEntry(amount = amount, isIncome = income, category = if (income) "Sale" else "Tea", timestamp = at, paymentMethod = method))
        suspend fun khata(who: Long, amount: Double, given: Boolean, at: Long, method: String? = PaymentMethod.CASH) =
            dao.insertEntry(LedgerEntry(partyId = who, amount = amount, isGiven = given, entryNumber = "RK-${++n}", timestamp = at, paymentMethod = method))

        // Cashbook. Never counted yet, so the drawer starts with the first moment of today.
        cash(1000.10, true, dayStart)                              // in: the first moment of today
        cash(500.0, true, dayStart - 1)                            // yesterday: not in today's drawer
        cash(5_000.0, true, now - 2 * hour, PaymentMethod.BANK)    // came by bank: not in the drawer
        cash(200.20, false, now - 2 * hour)                        // out, cash
        cash(350.50, false, now - hour, PaymentMethod.ONLINE)      // paid online: not from the drawer
        cash(25.25, false, now - 30 * 60_000L)                     // out, cash, after the count made below
        cash(10.01, true, now)                                     // at this very moment: in
        cash(77.0, true, now + 1)                                  // a moment ahead: not yet
        // Khata.
        khata(imran, 300.30, false, now - 3 * hour)                // a customer paid cash: in
        khata(imran, 40.40, false, now - 10 * 60_000L)             // and again after the count
        khata(imran, 120.25, true, now - 2 * hour)                 // cash handed to a customer: out
        khata(imran, 900.0, true, now - 2 * hour, method = null)   // goods on credit: no cash moved
        khata(nasir, 150.15, true, now - 90 * 60_000L)             // a supplier paid in cash: out
        khata(nasir, 40_000.0, false, now - 2 * hour)              // a supplier's goods received: no cash came in

        val before = dec("1000.10", "10.01", "300.30", "40.40", "-200.20", "-25.25", "-120.25", "-150.15")
        assertEquals("by hand: 1,350.81 in, 495.85 out", 854.96, before, 0.0001)
        val f = DayCloseMath.drawerByTheBooks(dao, now)
        assertNull("never counted", f.last)
        assertEquals("F20 cash in the cashbook", dec("1000.10", "10.01"), f.cbIn, 0.0001)
        assertEquals("F20 cash out of the cashbook", dec("200.20", "25.25"), f.cbOut, 0.0001)
        assertEquals("khata cash in", dec("300.30", "40.40"), f.kIn, 0.0001)
        assertEquals("khata cash out", dec("120.25", "150.15"), f.kOut, 0.0001)
        assertEquals(before, f.expected, 0.0001)
        // F26: the khata's two cash sums through their wrappers are the same rows over [from, to); the rule itself is one step back at each end.
        assertEquals(dec("300.30", "40.40"), dao.khataCashOver(false, dayStart, dayEnd), 0.0001)
        assertEquals(dec("120.25", "150.15"), dao.khataCashOver(true, dayStart, dayEnd), 0.0001)
        assertEquals((dayStart - 1) to (dayEnd - 1), DaySpans.leftOpen(dayStart, dayEnd))
        assertEquals("the card says the drawer of Close the day", before, num(ask(dao, Hudhud.Ask.Drawer).figure), 0.0001)

        // A count an hour ago: 900.00 in the drawer. From then on only what moved after it counts, on top of the count.
        dao.saveDayCloseRow(DayClose(day = DayCloseMath.businessDayOf(now - hour), opening = 0.0, cashIn = 1300.40, cashOut = 470.60,
            counted = 900.0, closedAt = now - hour))
        val after = dec("900.00", "10.01", "40.40", "-25.25")
        assertEquals("by hand", 925.16, after, 0.0001)
        val g = DayCloseMath.drawerByTheBooks(dao, now)
        assertEquals(900.0, g.last!!.counted, 0.0)
        assertEquals(after, g.expected, 0.0001)
        assertEquals(after, num(ask(dao, Hudhud.Ask.Drawer).figure), 0.0001)
    }

    /** F24 and F78: a closed day's card says the row as it was saved; expected and the difference are worked from it, to the paisa. */
    @Test
    fun aClosedDaysCountSaysWhatWasCountedAndTheDifference() = blocking {
        val dao = book("cash-count")
        val never = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.DAY_COUNT))
        assertNull("a day never closed has no figure", never.figure)

        val today = DayCloseMath.dayOf(now)
        // The newest close is found by the real clock, so its moment is never after it.
        val stamp = minOf(now - hour, System.currentTimeMillis() - 60_000L)
        dao.saveDayCloseRow(DayClose(day = today - 1, opening = 100.0, cashIn = 450.50, cashOut = 50.50, counted = 500.0, closedAt = dayStart - 2 * hour))
        dao.saveDayCloseRow(DayClose(day = today, opening = 1000.10, cashIn = 2500.25, cashOut = 700.35, counted = 2790.0, note = "Evening count",
            closedAt = stamp))

        val expected = dec("1000.10", "2500.25", "-700.35")
        assertEquals("by hand", 2800.0, expected, 0.0001)
        assertEquals(expected, DayCloseMath.expected(1000.10, 2500.25, 700.35), 0.0001)
        assertEquals(-10.0, DayCloseMath.difference(2790.0, expected), 0.0001)

        val card = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.DAY_COUNT))       // no day said: the newest close
        assertEquals("counted", 2790.0, num(card.figure), 0.0001)
        assertEquals("short by", 10.0, num(card.lines[0]), 0.0001)
        assertEquals("the books said", expected, lineNum(card, 1), 0.0001)
        assertEquals("opening", 1000.10, lineNum(card, 2), 0.0001)
        assertEquals("cash in", 2500.25, lineNum(card, 3), 0.0001)
        assertEquals("cash out", 700.35, lineNum(card, 4), 0.0001)
        assertEquals("Evening count", card.lines[5])

        val y = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.DAY_COUNT, VoiceQuestion.Window.YESTERDAY))
        assertEquals("yesterday's own close, not today's", 500.0, num(y.figure), 0.0001)
        assertEquals("100 + 450.50 - 50.50", 500.0, lineNum(y, 1), 0.0001)
        assertTrue("one close in the span: no older row under it", y.rows.isEmpty())

        // More than the books: 0.1 + 0.2 is 0.3 to the paisa, and 0.85 counted is 0.55 over.
        val over = book("cash-count-over")
        over.saveDayCloseRow(DayClose(day = today, opening = 0.1, cashIn = 0.2, cashOut = 0.0, counted = 0.85, closedAt = stamp))
        val o = ask(over, Hudhud.Ask.Counter(Hudhud.CounterFacet.DAY_COUNT))
        assertEquals(0.85, num(o.figure), 0.0001)
        assertEquals("over by", 0.55, num(o.lines[0]), 0.0001)
        assertEquals("the books said", 0.3, lineNum(o, 1), 0.0001)
    }

    /** F25: the working day runs 04:00 to 04:00, and yesterday's drawer is the working day before the one the clock is in. */
    @Test
    fun theWorkingDayRunsFromFourToFour() {
        val today = DayCloseMath.dayOf(dayStart)
        assertEquals("03:59:59.999 is still yesterday's working day", today - 1, DayCloseMath.businessDayOf(dayStart + 4 * hour - 1))
        assertEquals("04:00 opens today's", today, DayCloseMath.businessDayOf(dayStart + 4 * hour))
        assertEquals("midday", today, DayCloseMath.businessDayOf(now))
        assertEquals("the last moment before tomorrow's 04:00", today, DayCloseMath.businessDayOf(dayEnd + 4 * hour - 1))
        assertEquals((dayStart + 4 * hour) to (dayEnd + 4 * hour), DaySpans.workingDay(today))
        val (yesterday, span) = LedgerAlerts.yesterdaysDrawer(now)
        assertEquals(today - 1, yesterday)
        assertEquals((dayStart - 20 * hour) to (dayStart + 4 * hour), span)
    }

    /** F61: the bell asks for yesterday's count only when cash moved in yesterday's working day and no count was made for it. */
    @Test
    fun yesterdaysDrawerIsAskedForOnlyWhenCashMovedAndNoCountWasMade() = blocking {
        // The bell reads the real clock: the test takes its day from it, and steps aside if 04:00 passes while it runs.
        val real = System.currentTimeMillis()
        val (yesterday, span) = LedgerAlerts.yesterdaysDrawer(real)
        val (from, to) = span
        suspend fun asked(dao: KhataDao): Int =
            LedgerAlerts.compute(env().words, dao, { Format.money(it) }).count { it.kind == LedgerAlerts.Kind.DRAWER }

        val moved = book("bell-moved")
        moved.insertCashEntry(CashEntry(amount = 500.50, isIncome = true, category = "Sale", timestamp = from))        // the first moment of yesterday
        val quiet = book("bell-quiet")
        quiet.insertCashEntry(CashEntry(amount = 500.50, isIncome = true, category = "Sale", timestamp = to))          // the first moment of today
        val bank = book("bell-bank")
        bank.insertCashEntry(CashEntry(amount = 500.50, isIncome = true, category = "Sale", timestamp = from + hour, paymentMethod = PaymentMethod.BANK))
        val counted = book("bell-counted")
        counted.insertCashEntry(CashEntry(amount = 500.50, isIncome = true, category = "Sale", timestamp = from))
        counted.saveDayCloseRow(DayClose(day = yesterday, opening = 0.0, cashIn = 500.50, cashOut = 0.0, counted = 500.50, closedAt = real - 1_000L))

        val rows = listOf(asked(moved), asked(quiet), asked(bank), asked(counted), asked(book("bell-empty")))
        if (LedgerAlerts.yesterdaysDrawer(System.currentTimeMillis()).first != yesterday) return@blocking
        assertEquals("cash moved yesterday, no count", 1, rows[0])
        assertEquals("today's cash is not yesterday's", 0, rows[1])
        assertEquals("money by bank is not in the drawer", 0, rows[2])
        assertEquals("yesterday was counted", 0, rows[3])
        assertEquals("an empty book", 0, rows[4])
    }
}
