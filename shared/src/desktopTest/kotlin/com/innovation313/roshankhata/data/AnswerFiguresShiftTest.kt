// Plan item 5B, batch B7, domain I (shifts): F48 a shift's drawer (float + the cash he took - what he handed back + the cash he moved by hand;
// the figure the close keeps and the Shift screen shows), F100 the shifts of a span (how many, who, the hours, counted against the books, the
// difference in words; the short ones only). The shift cards are REPORTS (the owner and a manager): a cashier is refused. NOT RUN where it was
// written (Room needs Gradle): CI's :shared:desktopTest is its first run; a failure names the card, so read AnswerCounterFacts.shifts and
// ShiftMath first.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Expected figures are worked out in the test from the rows it wrote. Imran (cashier) opens with 1,000.00 and takes 400.00 and 250.50 in cash
 * on his own tickets, hands back 80.25 on a return, takes 300.00 from a customer by hand and puts 200.00 in the cashbook, pays 100.00 to a
 * supplier and 50.00 out of the cashbook; another cashier's 77.00 and the owner's rows are in his drawer not at all. Bilal opens with
 * 500.00, takes 999.00 and puts 77.00 in the cashbook. The owner's shift is still open.
 */
class AnswerFiguresShiftTest : AnswerFigureBase() {

    private val imran = Staff(id = 71, name = "Imran", monthlySalary = 0.0, role = Role.CASHIER)
    private val bilal = Staff(id = 72, name = "Bilal", monthlySalary = 0.0, role = Role.CASHIER)

    private class Shifts(val dao: KhataDao, val a: Long, val b: Long, val c: Long, val d: Long)

    private suspend fun ticket(dao: KhataDao, by: String, at: Long, amount: Double) = dao.postSale(
        Sale(timestamp = at, subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, createdBy = by),
        listOf(SaleItem(saleId = 0, itemName = "Soap", quantity = 1.0, rate = amount)),
        listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = amount))
    )

    private suspend fun shifts(name: String): Shifts {
        val dao = book(name)
        val asif = dao.insertParty(party("Asif Traders", "0300 0000001"))
        val mill = dao.insertParty(party("Noor Mills", "0300 0000002", customer = false))
        // Imran's earlier shift: opened in the last millisecond of yesterday, closed at midnight with nothing in it.
        val d = dao.openShift(Shift(user = "Imran", openingFloat = 50.0, openedAt = dayStart - 1))
        dao.closeShift(d, 50.0, null, now = dayStart)
        val a = dao.openShift(Shift(user = "Imran", openingFloat = 1_000.0, openedAt = dayStart + hour))
        val b = dao.openShift(Shift(user = "Bilal", openingFloat = 500.0, openedAt = dayStart + hour))
        fun cash(amount: Double, income: Boolean, at: Long) = CashEntry(amount = amount, isIncome = income, category = "Test", timestamp = at)
        suspend fun hand(party: Long, amount: Double, given: Boolean, at: Long) = dao.insertEntryWithItems(
            LedgerEntry(partyId = party, amount = amount, isGiven = given, entryNumber = "", timestamp = at, paymentMethod = PaymentMethod.CASH), emptyList()
        )
        ticket(dao, "Imran", dayStart + 2 * hour, 400.0)
        ticket(dao, "Imran", dayStart + 3 * hour, 250.50)
        ticket(dao, "Bilal", dayStart + 2 * hour, 999.0)
        Access.signIn(imran)
        hand(asif, 300.0, given = false, at = dayStart + 5 * hour)
        hand(mill, 100.0, given = true, at = dayStart + 5 * hour)
        dao.insertCashEntryAudited(cash(200.0, income = true, at = dayStart + 5 * hour))
        dao.insertCashEntryAudited(cash(50.0, income = false, at = dayStart + 5 * hour))
        Access.signIn(bilal)
        dao.insertCashEntryAudited(cash(77.0, income = true, at = dayStart + 3 * hour))
        Access.signOut()
        dao.postReturn(
            SaleReturn(saleId = null, partyId = null, total = 0.0, refundMethod = PaymentMethod.CASH, refundAmount = 80.25, reason = "Torn",
                createdBy = "Imran", timestamp = dayStart + 4 * hour),
            listOf(SaleReturnItem(returnId = 0, saleItemId = null, itemName = "Soap", quantity = 1.0, rate = 80.25))
        )
        dao.closeShift(a, 1_870.25, "Tea money taken", now = dayStart + 8 * hour)
        dao.closeShift(b, 1_576.0, null, now = dayStart + 8 * hour)
        val c = dao.openShift(Shift(user = null, openingFloat = 200.0, openedAt = dayStart + 9 * hour))
        return Shifts(dao, a, b, c, d)
    }

    /** F48: the drawer is the float and the person's own cash, and the close keeps the figure the screen shows. */
    @Test
    fun aShiftsDrawerIsTheFloatAndHisOwnCashAndTheCloseKeepsIt() = blocking {
        val s = shifts("shift-drawer")
        val imranShift = s.dao.getShift(s.a)!!
        val d = ShiftMath.drawer(s.dao, imranShift, until = dayStart + 8 * hour)
        assertEquals("his two tickets", dec("400", "250.50"), d.taken, 0.0001)
        assertEquals("the return he paid back in cash", 80.25, d.back, 0.0001)
        assertEquals("a customer's cash 300.00 and the cashbook's 200.00, not Bilal's 77.00", 500.0, d.handIn, 0.0001)
        assertEquals("the supplier's 100.00 and the cashbook's 50.00", 150.0, d.handOut, 0.0001)
        val expected = dec("1000", "400", "250.50", "-80.25", "500", "-150")
        assertEquals("by hand: 1,000.00 + 650.50 - 80.25 + 500.00 - 150.00", 1_920.25, expected, 0.0)
        assertEquals(expected, ShiftMath.expectedOf(d), 0.0001)
        val closed = s.dao.getShift(s.a)!!
        assertEquals("the close keeps the figure the screen shows", expected, closed.expected!!, 0.0001)
        assertEquals(1_870.25, closed.counted!!, 0.0)
        assertEquals("short by fifty", -50.0, closed.difference!!, 0.0001)
        assertEquals("seven hours on the clock", 7.0, closed.hours!!, 0.0)

        val bilalShift = s.dao.getShift(s.b)!!
        assertEquals("Bilal's own: 500.00 + 999.00 + his 77.00, none of Imran's rows", dec("500", "999", "77"), bilalShift.expected!!, 0.0001)
        assertEquals(0.0, bilalShift.difference!!, 0.0)

        // The time clock: hours per person over the closed shifts; Imran's earlier shift of one millisecond adds nothing to the paisa.
        val hours = ShiftMath.hours(listOf(closed, bilalShift, s.dao.getShift(s.d)!!))
        assertEquals(7.0, hours["Imran"]!!, 0.0)
        assertEquals(7.0, hours["Bilal"]!!, 0.0)
    }

    /** F100: the shifts opened today, who, how long, counted against the books, the difference in words; the open one says so. */
    @Test
    fun theShiftsCardCountsTheShiftsOfTheSpanAndSaysTheDifference() = blocking {
        val s = shifts("shift-card")
        val today = ask(s.dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.SHIFTS, VoiceQuestion.Window.TODAY))
        assertEquals("three opened today: Imran's, Bilal's and the owner's; Imran's earlier one opened a millisecond before midnight", 3.0, num(today.figure), 0.0)
        assertEquals(listOf("Imran", "Bilal", env().getString(W.access_owner)).toSet(), today.rows.map { it.name }.toSet())
        val imranRow = today.rows.first { it.name == "Imran" }
        assertEquals("short by fifty", 50.0, num(imranRow.figure), 0.0)
        assertTrue(imranRow.figure.contains(env().getString(W.dayclose_short, "").trim()))
        val sub = nums(imranRow.sub)
        assertTrue("the float, what he counted and what the books said: $sub", sub.containsAll(listOf(1_000.0, 1_870.25, 1_920.25)))
        assertTrue("seven hours", sub.contains(7.0))
        assertEquals(env().getString(W.dayclose_match), today.rows.first { it.name == "Bilal" }.figure)
        assertEquals(env().getString(W.hudhud_l_still_open), today.rows.first { it.name == env().getString(W.access_owner) }.figure)

        val yesterday = ask(s.dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.SHIFTS, VoiceQuestion.Window.YESTERDAY))
        assertEquals("Imran's earlier shift, opened in the last millisecond of yesterday", 1.0, num(yesterday.figure), 0.0)

        // Only the short ones: Imran's, and nobody else's.
        val short = ask(s.dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.SHIFT_SHORT, VoiceQuestion.Window.TODAY))
        assertEquals(1.0, num(short.figure), 0.0)
        assertEquals(listOf("Imran"), short.rows.map { it.name })

        // The screen's own list: the same shifts, the same differences.
        val screen = s.dao.shiftsBetween(dayStart, dayEnd)
        assertEquals(3, screen.size)
        assertEquals(listOf(-50.0, 0.0), screen.mapNotNull { it.difference }.sorted())
    }

    /** The shift cards are REPORTS: a manager is told, a cashier is refused with no figure, no name, no number. */
    @Test
    fun aCashierIsRefusedTheShiftCards() = blocking {
        val s = shifts("shift-roles")
        val asks = listOf(
            Hudhud.Ask.Counter(Hudhud.CounterFacet.SHIFTS, VoiceQuestion.Window.TODAY),
            Hudhud.Ask.Counter(Hudhud.CounterFacet.SHIFT_SHORT, VoiceQuestion.Window.TODAY)
        )
        Access.signIn(Staff(id = 91, name = "Guest manager", monthlySalary = 1.0, role = Role.MANAGER))
        for (a in asks) assertTrue("a manager holds REPORTS: $a", ask(s.dao, a).figure != null)
        Access.signIn(Staff(id = 92, name = "Guest cashier", monthlySalary = 1.0, role = Role.CASHIER))
        for (a in asks) {
            val card = ask(s.dao, a)
            assertNull("no figure: $a", card.figure)
            assertTrue("no rows: $a", card.rows.isEmpty())
            assertEquals(listOf(env().getString(W.hudhud_owner_only)), card.lines)
        }
        Access.signOut()
    }
}
