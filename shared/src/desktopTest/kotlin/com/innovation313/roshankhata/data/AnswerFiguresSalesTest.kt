// Plan item 5B, domain B (sales/counter): F07 sales total, F08 sales count (the "nothing was sold" rule), F44 counter ticket totals,
// F50 top products and top customers. NOT RUN where it was written (Room needs Gradle): CI's :shared:desktopTest is its first run; a
// failure names the card, so read the answer code (AnswerBook.period / saleSum, AnswerCounterFacts.ticket, AnswerFacts.topGoods) first.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * The expected figures are worked out in the test from the rows it wrote (BigDecimal sums, a filter on the dates), never read from the
 * code under test. A sale is a customer's "I gave" that is not a Qarz-e-Hasna loan, not an opening balance, not a supplier's and not
 * binned, plus a walk-in counter ticket that is finished (a voided one is not): the first moment of a span is in, the last is out.
 */
class AnswerFiguresSalesTest : AnswerFigureBase() {

    private class Rec(val at: Long, val amount: Double)

    /** F07 and F08 over today, yesterday and the month, with every kind of row that must not be a sale. */
    @Test
    fun theSalesTotalAndCountAreTheCountedRowsOfTheSpan() = blocking {
        val dao = book("sales-spans")
        val imran = dao.insertParty(party("Imran Seeds", "0300 0000001"))
        val twin1 = dao.insertParty(party("Twin Khan", "0300 0000002"))
        val twin2 = dao.insertParty(party("Twin Khan", "0300 0000003"))
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000004", customer = false))
        val seed = dao.insertProduct(product("Seed", "kg"))
        val sales = ArrayList<Rec>()
        suspend fun sale(who: Long, amount: Double, at: Long) { entry(dao, who, amount, true, at); sales += Rec(at, amount) }

        sale(imran, 1000.10, dayStart)                 // the first moment of today: in today
        sale(imran, 200.20, dayStart - 1)              // the last millisecond of yesterday: not in today
        sale(twin1, 300.30, dayEnd - 1)                // the last millisecond of today: in today
        sale(twin2, 400.40, dayEnd)                    // the first moment of tomorrow: not in today
        sale(twin2, 0.0, now)                          // goods at no price: a sale of nought, and one more in the count
        sale(twin2, 50.05, monthEdge(0))               // the first moment of the month
        sale(twin2, 60.06, monthEdge(0) - 1)           // the last millisecond of last month
        sale(twin1, 70.07, monthEdge(1) - 1)           // the last millisecond of the month
        sale(twin1, 80.08, monthEdge(1))               // the first moment of next month
        // Not sales:
        entry(dao, imran, 5_000.0, true, now, loan = true)                          // a Qarz-e-Hasna loan
        entry(dao, twin1, 6_000.0, true, now, kind = EntryKind.OPENING)             // money owed from before the book
        entry(dao, nasir, 700.0, true, now)                                         // paid to a supplier
        entry(dao, imran, 150.0, false, now)                                        // a payment received
        dao.softDeleteEntry(entry(dao, imran, 8_000.0, true, now), now)             // binned
        // Walk-in counter tickets (no account): one finished today, one finished yesterday, one voided.
        val w1 = walkIn(dao, now - hour, listOf(soldLine(seed, "Seed", 3.0, "kg", 33.335)), paid = 100.01)    // 3 x 33.335 = 100.005 -> 100.01
        sales += Rec(now - hour, 100.01)
        val w3 = walkIn(dao, dayStart - 2 * hour, listOf(soldLine(seed, "Seed", 1.0, "kg", 40.0)), paid = 40.0)
        sales += Rec(dayStart - 2 * hour, 40.0)
        val w2 = walkIn(dao, now - 2 * hour, listOf(soldLine(seed, "Seed", 1.0, "kg", 999.0)), paid = 999.0)
        assertTrue("the ticket is voided", dao.voidSale(w2, "test"))
        assertTrue(w1 > 0 && w3 > 0)

        fun total(from: Long, to: Long): Double = sales.filter { it.at >= from && it.at < to }
            .fold(BigDecimal.ZERO) { s, r -> s.add(BigDecimal.valueOf(r.amount)) }.setScale(2, RoundingMode.HALF_UP).toDouble()
        fun count(from: Long, to: Long): Int = sales.count { it.at >= from && it.at < to }

        // F07 on the DAO and on every card that shows it.
        assertEquals(total(dayStart, dayEnd), dao.salesTotalBetween(dayStart, dayEnd), 0.0001)
        assertEquals(count(dayStart, dayEnd), dao.salesCountBetween(dayStart, dayEnd))      // F08
        val today = ask(dao, Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY))
        val todayPeriod = ask(dao, Hudhud.Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.TODAY))
        // Today's cards are the day so far, [midnight, now + 1), as Insights' 'Given today' (F92; BC-1361 fixed 16 Dec 2026): the sale
        // dated the last millisecond of today is not in them yet; the DAO's own sum over the whole day is.
        assertEquals(total(dayStart, now + 1), num(today.figure), 0.0001)
        assertEquals(total(dayStart, now + 1), num(todayPeriod.figure), 0.0001)
        assertEquals(Insights.thisMonth(dao, now).todayGiven, num(today.figure), 0.0001)
        // The hand figure holds unless today is the first day of the month (then a month-edge row falls in today too).
        if (monthEdge(0) < dayStart && monthEdge(1) > dayEnd) {
            assertEquals("today so far by hand: 1,000.10 + 0 + 100.01", dec("1000.10", "0", "100.01"), num(today.figure), 0.0001)
            assertEquals("four sales today, the zero one included", 4, count(dayStart, dayEnd))
        }

        // The month's cards: this month so far, the month start up to now (the one month rule, MonthWindow, D15-19, BC-1300): the sale
        // dated the last millisecond of the month and the one dated tomorrow are not in it yet; the DAO's own sum over the calendar month is.
        val month = ask(dao, Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_MONTH))
        assertEquals(total(monthEdge(0), now + 1), num(month.figure), 0.0001)
        assertEquals(total(monthEdge(0), now + 1),
            num(ask(dao, Hudhud.Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.THIS_MONTH)).figure), 0.0001)
        assertEquals(total(monthEdge(0), monthEdge(1)), dao.salesTotalBetween(monthEdge(0), monthEdge(1)), 0.0001)
        assertEquals(count(monthEdge(0), monthEdge(1)), dao.salesCountBetween(monthEdge(0), monthEdge(1)))

        val yesterday = ask(dao, Hudhud.Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.YESTERDAY))
        assertEquals(total(dayStart - day, dayStart), num(yesterday.figure), 0.0001)
    }

    /** F08: a span with no sale at all is "no record" in words; a span whose only sale is at nought says Rs 0. */
    @Test
    fun noSaleIsNoRecordButASaleOfNoughtIsAFigure() = blocking {
        val empty = book("sales-none")
        val none = ask(empty, Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY))
        assertNull("no sale in the span: no figure, never Rs 0", none.figure)
        assertTrue(none.lines.isNotEmpty())

        val zero = book("sales-zero")
        val who = zero.insertParty(party("Free Goods Customer", "0300 0000005"))
        entry(zero, who, 0.0, true, now)
        val card = ask(zero, Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY))
        assertNotNull("a sale of nought is a record", card.figure)
        assertEquals(0.0, num(card.figure), 0.0001)
        assertEquals(1, zero.salesCountBetween(dayStart, dayEnd))
    }

    /**
     * F44: a counter ticket's totals as the finished ticket shows them. Ticket one (hand work): a line of 3 x 33.335 = 100.005, which the
     * paisa rule makes 100.01, and a line of 2 x 10.10 less a line discount of 0.50 = 19.70; subtotal 119.71; a bill discount of 9.71 leaves
     * 110.00; tax at 5% is 5.50; the grand total is 115.50. Ticket two: 2 x 100.25 = 200.50 rung up to a whole figure is 201, with a
     * round-off of 0.50. The newest ticket is the first (one hour old), the biggest is the second.
     */
    @Test
    fun aCounterTicketsTotalsFollowTheLinesTheDiscountTheTaxAndTheRoundOff() = blocking {
        val dao = book("sales-tickets")
        val seed = dao.insertProduct(product("Seed", "kg"))
        val dust = dao.insertProduct(product("Dust", "kg"))
        val a = BigDecimal("3").multiply(BigDecimal("33.335")).setScale(2, RoundingMode.HALF_UP)                       // 100.01
        val b = BigDecimal("2").multiply(BigDecimal("10.10")).subtract(BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP)   // 19.70
        val subtotal = a.add(b)                                                                                           // 119.71
        val taxable = subtotal.subtract(BigDecimal("9.71"))                                                              // 110.00
        val tax = taxable.multiply(BigDecimal("5")).divide(BigDecimal("100")).setScale(2, RoundingMode.HALF_UP)         // 5.50
        val grand = taxable.add(tax)                                                                                      // 115.50
        assertEquals(115.50, grand.toDouble(), 0.0)
        walkIn(dao, now - hour,
            listOf(soldLine(seed, "Seed", 3.0, "kg", 33.335), soldLine(dust, "Dust", 2.0, "kg", 10.10, discount = 0.50)),
            paid = grand.toDouble(), discount = 9.71, taxPercent = 5.0)
        val whole = BigDecimal("2").multiply(BigDecimal("100.25")).setScale(0, RoundingMode.HALF_UP)                      // 201
        walkIn(dao, now - 2 * hour, listOf(soldLine(seed, "Seed", 2.0, "kg", 100.25)), paid = whole.toDouble(), roundToWhole = true)

        val env = env()
        val last = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.LAST_TICKET))
        assertEquals("the newest ticket's grand total", grand.toDouble(), num(last.figure), 0.0001)
        fun lineOf(card: AnswerCard, label: String): Double = num(card.lines.first { it.startsWith(label) }.substringAfterLast(": "))
        assertEquals("subtotal", subtotal.toDouble(), lineOf(last, env.getString(W.pos_subtotal)), 0.0001)
        assertEquals("bill discount", 9.71, lineOf(last, env.getString(W.pos_discount)), 0.0001)
        assertEquals("tax", tax.toDouble(), lineOf(last, env.getString(W.pos_tax_total)), 0.0001)
        assertEquals("paid", grand.toDouble(), lineOf(last, env.getString(W.pos_paid)), 0.0001)

        val biggest = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.BIGGEST, VoiceQuestion.Window.TODAY))
        assertEquals("the biggest ticket is the rounded one", whole.toDouble(), num(biggest.figure), 0.0001)
        assertEquals("round-off", 0.50, lineOf(biggest, env.getString(W.pos_round_off)), 0.0001)
        assertEquals("the next biggest sits under it", listOf(grand.toDouble()), biggest.rows.map { num(it.figure) })

        // F07 reads the same tickets: both are today's sales.
        assertEquals(grand.add(whole).toDouble(), num(ask(dao, Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)).figure), 0.0001)
    }

    /** F50: the best-selling goods of a day (each name in its own unit, counter tickets included) and the top customers of the day. */
    @Test
    fun theTopGoodsAndTopCustomersAreTheDaysCountedRows() = blocking {
        val dao = book("sales-top")
        val imran = dao.insertParty(party("Imran Seeds", "0300 0000001"))
        val twin1 = dao.insertParty(party("Twin Khan", "0300 0000002"))
        val twin2 = dao.insertParty(party("Twin Khan", "0300 0000003"))
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000004", customer = false))
        val urea = dao.insertProduct(product("Urea", "bag"))
        val zinc = dao.insertProduct(product("Zinc", "kg"))

        entry(dao, imran, 400.0, true, now - 3 * hour, items = listOf(line(urea, "Urea", 4.0, "bag", 100.0)))
        entry(dao, imran, 600.0, true, now - 2 * hour, items = listOf(line(zinc, "Zinc", 12.0, "kg", 50.0)))
        entry(dao, twin1, 600.0, true, now - hour, items = listOf(line(urea, "Urea", 6.0, "bag", 100.0)))
        entry(dao, twin2, 250.0, true, now - hour)                                                                    // no goods named
        walkIn(dao, now - 30 * 60_000L, listOf(soldLine(urea, "Urea", 3.0, "bag", 100.0)), paid = 300.0)            // a counter ticket: goods, no customer
        // Not counted today:
        dao.softDeleteEntry(entry(dao, twin1, 10_000.0, true, now, items = listOf(line(urea, "Urea", 100.0, "bag", 100.0))), now)
        entry(dao, imran, 200.0, false, now, items = listOf(line(urea, "Urea", 2.0, "bag", 100.0)))                  // a return: goods came back
        entry(dao, nasir, 2_500.0, true, now, items = listOf(line(zinc, "Zinc", 50.0, "kg", 50.0)))                  // goods to a supplier
        entry(dao, imran, 5_000.0, true, dayStart - hour, items = listOf(line(urea, "Urea", 50.0, "bag", 100.0)))    // yesterday

        val top = ask(dao, Hudhud.Ask.TopGoods(VoiceQuestion.Window.TODAY))
        assertEquals("Urea: 4 + 6 + 3 bags, ahead of Zinc's 12 kg", "Urea", top.figure)
        assertEquals(listOf("Urea", "Zinc"), top.rows.map { it.name })
        assertEquals(listOf(13.0, 12.0), top.rows.map { num(it.figure) })

        // topCustomersBetween: the day's sales per customer, two of one name kept apart, a deleted entry, a return and a supplier not counted.
        val customers = dao.topCustomersBetween(dayStart, dayEnd, 10)
        assertEquals(listOf("Imran Seeds", "Twin Khan", "Twin Khan"), customers.map { it.name })
        assertEquals(listOf(dec("400", "600"), 600.0, 250.0), customers.map { it.total })
    }
}
