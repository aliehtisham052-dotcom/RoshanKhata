// Plan item 5B, batch B7, domain I (staff): F95 who is on the staff list (count, role, phone, salary; the PIN never read), F96 one person's
// month (earned after the days away, advances, salary paid, what is still to pay), F97 the month's salaries of everyone (still to pay),
// F98 what was paid to the staff over a span, F99 the days away (a day with no mark is a day present). Every one of them is the owner's
// alone (STAFF): a manager and a cashier are refused, with no figure and no name. NOT RUN where it was written (Room needs Gradle):
// CI's :shared:desktopTest is its first run; a failure names the card, so read AnswerRecordFacts / AnswerFacts.salaries and staffMonth first.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset

/**
 * The expected figures are worked out in the test from the rows it wrote (BigDecimal), the month from the calendar (java.time), never
 * read from the code under test. The Staff screen's own sums (`Payroll.month` over the three flows it reads) are asked beside each card.
 * Invented names and amounts; the PIN's hash and salt are written as marker words that no card may ever contain.
 */
class AnswerFiguresStaffTest : AnswerFigureBase() {

    private val hashMarker = "HASH-MARKER-9ZQ"
    private val saltMarker = "SALT-MARKER-4WK"

    private val thisMonth: YearMonth get() = YearMonth.from(Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC))
    private fun first(m: YearMonth): Long = m.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    /** What a person earns in [m] after [away] days of pay cut (an absent day is 1, a half day 0.5): salary x worked / days, to the paisa. */
    private fun earned(salary: String, away: Double, m: YearMonth): Double =
        BigDecimal(salary).multiply(BigDecimal.valueOf(m.lengthOfMonth() - away)).divide(BigDecimal(m.lengthOfMonth()), 2, RoundingMode.HALF_UP).toDouble()

    private class People(val dao: KhataDao, val aslam: Long, val bilal: Long, val chaman: Long, val dilawar: Long)

    /** A day of this month that is not today, [i] days on from today and round the month (so no two of them meet, and none is today). */
    private fun otherDay(i: Int): Long {
        val m = thisMonth
        val t = (dayStart - first(m)) / day
        return first(m) + ((t + i) % m.lengthOfMonth()) * day
    }

    /**
     * Aslam Gill (cashier, 30,000.00; his PIN is a hash and a salt): absent today and on one other day, a half day, a paid leave, so
     * 2.5 days of pay cut; an advance of 5,000.00, a salary payment of 10,000.50 in the last millisecond of the month, one of 7,000.00 in
     * the first millisecond of next month, a deleted advance of 1,111.00 and, last month, a salary payment of 9,999.00 in its last millisecond
     * with one absent day. Bilal Dar (manager, 20,000.00): no mark, an advance of 2,500.25. Dilawar Shah (no login, 24,000.00): one absent
     * day, 30,000.00 paid (more than he earned). Chaman Ali (removed from the list, 15,000.00): one absent day and an advance of 3,000.00.
     */
    private suspend fun people(name: String): People {
        val dao = book(name)
        val m = thisMonth
        val from = first(m)
        val to = first(m.plusMonths(1))
        val lastFrom = first(m.minusMonths(1))
        val aslam = dao.insertStaff(Staff(name = "Aslam Gill", phone = "0300 0000001", monthlySalary = 30_000.0, role = Role.CASHIER,
            pinHash = hashMarker, pinSalt = saltMarker, createdAt = now - 200 * day))
        val bilal = dao.insertStaff(Staff(name = "Bilal Dar", phone = "0300 0000002", monthlySalary = 20_000.0, role = Role.MANAGER,
            pinHash = hashMarker + "2", pinSalt = saltMarker + "2", createdAt = now - 100 * day))
        val chaman = dao.insertStaff(Staff(name = "Chaman Ali", monthlySalary = 15_000.0, isActive = false, role = Role.CASHIER))
        val dilawar = dao.insertStaff(Staff(name = "Dilawar Shah", monthlySalary = 24_000.0))
        fun mark(who: Long, at: Long, status: Int) = StaffAttendance(staffId = who, day = at, status = status)
        dao.markAttendance(mark(aslam, dayStart, Payroll.ABSENT))
        dao.markAttendance(mark(aslam, otherDay(1), Payroll.ABSENT))
        dao.markAttendance(mark(aslam, otherDay(2), Payroll.HALF))
        dao.markAttendance(mark(aslam, otherDay(3), Payroll.LEAVE))
        dao.markAttendance(mark(dilawar, otherDay(4), Payroll.ABSENT))
        dao.markAttendance(mark(chaman, otherDay(5), Payroll.ABSENT))
        dao.markAttendance(mark(aslam, lastFrom + 2 * day, Payroll.ABSENT))
        suspend fun pay(who: Long, amount: Double, kind: Int, at: Long, deleted: Boolean = false, note: String? = null) =
            dao.insertStaffPayment(StaffPayment(staffId = who, amount = amount, kind = kind, timestamp = at, isDeleted = deleted, note = note))
        pay(aslam, 5_000.0, Payroll.ADVANCE, from + 3 * day + 10 * hour, note = "Eid shopping")
        pay(aslam, 10_000.50, Payroll.SALARY, to - 1)
        pay(aslam, 7_000.0, Payroll.SALARY, to)
        pay(aslam, 1_111.0, Payroll.ADVANCE, from + 4 * day, deleted = true)
        pay(aslam, 9_999.0, Payroll.SALARY, from - 1)
        pay(bilal, 2_500.25, Payroll.ADVANCE, from + 5 * day)
        pay(dilawar, 30_000.0, Payroll.SALARY, from + 6 * day)
        pay(chaman, 3_000.0, Payroll.ADVANCE, from + 7 * day)
        return People(dao, aslam, bilal, chaman, dilawar)
    }

    private fun text(card: AnswerCard): String = buildList {
        card.label?.let { add(it) }
        card.figure?.let { add(it) }
        addAll(card.lines)
        card.rows.forEach { r -> add(r.name); add(r.figure); r.sub?.let { add(it) } }
        addAll(card.secrets)
    }.joinToString("\n")

    /** The Staff screen's own month for one person: the three flows it reads, then `Payroll.month`. */
    private suspend fun screenMonth(dao: KhataDao, id: Long, m: YearMonth): Payroll.Month {
        val (from, to, days) = Payroll.monthRange(first(m))
        val person = dao.observeStaff().first().first { it.id == id }
        val marks = dao.observeAttendanceBetween(from, to).first().filter { it.staffId == id }
        val pays = dao.observeStaffPaymentsBetween(from, to).first().filter { it.staffId == id }
        return Payroll.month(person.monthlySalary, days, marks.map { it.status }, pays)
    }

    // ------------------------------------------------------------------------------------------------ F95 who is on the list

    /** F95: the list is the active people, the count is theirs, a person's page is his role, phone, salary and day; the PIN is never read. */
    @Test
    fun theStaffListIsTheActivePeopleAndNoCardEverHoldsAPin() = blocking {
        val p = people("staff-list")
        val screen = p.dao.observeStaff().first()
        assertEquals("the screen lists three: Chaman was removed", listOf("Aslam Gill", "Bilal Dar", "Dilawar Shah"), screen.map { it.name })

        val count = ask(p.dao, Hudhud.Ask.Count(Hudhud.Thing.STAFF))
        assertEquals(screen.size.toDouble(), num(count.figure), 0.0)

        val list = ask(p.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PERSON))
        assertEquals("three on the list", 3.0, num(list.figure), 0.0)
        assertEquals(screen.map { it.name }.toSet(), list.rows.map { it.name }.toSet())
        val roles = list.rows.associate { it.name to it.sub }
        assertEquals(env().getString(W.staff_role_cashier), roles["Aslam Gill"])
        assertEquals(env().getString(W.staff_role_manager), roles["Bilal Dar"])
        assertEquals("a person on the payroll with no login says so", env().getString(W.staff_role_none), roles["Dilawar Shah"])

        val one = ask(p.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PERSON, listOf(p.bilal)))
        assertEquals("Bilal Dar", one.label)
        assertTrue("his salary, as the screen prints it", one.lines.any { it.contains("20,000") && it.startsWith(env().getString(W.staff_salary)) })
        assertEquals("his phone is shown and never said", listOf("0300 0000002"), one.secrets)

        val gone = ask(p.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PERSON, listOf(p.chaman)))
        assertTrue("a removed man named is answered and said removed", gone.lines.contains(env().getString(W.hudhud_l_staff_left)))

        for (card in listOf(count, list, one, gone)) {
            assertFalse("no PIN hash in ${card.label}", text(card).contains(hashMarker))
            assertFalse("no PIN salt in ${card.label}", text(card).contains(saltMarker))
        }
        // The read itself never selects the two columns (KhataDao.staffCardsOnce names its columns).
        assertEquals(4, p.dao.staffCardsOnce().size)
        assertNull("StaffCard has no field for a hash", StaffCardShape.pinFields())
    }

    /** What a [KhataDao.StaffCard] holds, by name: a hash or a salt must never be one of them. */
    private object StaffCardShape {
        fun pinFields(): String? = KhataDao.StaffCard::class.java.declaredFields.map { it.name }.firstOrNull { it.contains("pin", ignoreCase = true) }
    }

    // ------------------------------------------------------------------------------------------------ F96 one person's month

    /** F96: earned after the days away, the advances, the salary paid and what is still to pay, as the Staff screen's card says them. */
    @Test
    fun aPersonsMonthIsWhatHeEarnedLessWhatWasHandedOver() = blocking {
        val p = people("staff-month")
        val m = thisMonth
        val aslamEarned = earned("30000", 2.5, m)
        assertEquals("by hand: 30,000.00 x (days - 2.5) / days", aslamEarned, screenMonth(p.dao, p.aslam, m).earned, 0.0001)
        val aslamDue = dec(aslamEarned.toString(), "-5000", "-10000.50")
        val card = ask(p.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAY, listOf(p.aslam)))
        assertEquals("Aslam Gill", card.label!!.substringBefore(" · "))
        assertEquals("the big figure is what is still to pay", aslamDue, num(card.figure), 0.0001)
        assertEquals(30_000.0, nums(card.lines[0])[0], 0.0)
        assertEquals("earned, advances, salary paid: the deleted advance, next month's payment and last month's are not in", listOf(aslamEarned, 5000.0, 10_000.50), nums(card.lines[1]))
        assertEquals("two absent, one half day, one paid leave", listOf(2.0, 1.0, 1.0), nums(card.lines[2]))
        assertEquals("still to pay", aslamDue, nums(card.lines.last())[0], 0.0001)
        val screen = screenMonth(p.dao, p.aslam, m)
        assertEquals(screen.due, num(card.figure), 0.0001)
        assertEquals(screen.advances, nums(card.lines[1])[1], 0.0)
        assertEquals(screen.paid, nums(card.lines[1])[2], 0.0)

        val bilal = ask(p.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAY, listOf(p.bilal)))
        assertEquals("a manager with no day away: the whole salary less his advance", dec("20000", "-2500.25"), num(bilal.figure), 0.0)
        assertEquals("no counts line when nothing was marked", 3, bilal.lines.size)

        val dilawar = ask(p.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAY, listOf(p.dilawar)))
        val dilawarEarned = earned("24000", 1.0, m)
        assertEquals("paid more than earned: the figure is the surplus, said as such", dec("30000", "-" + dilawarEarned), num(dilawar.figure), 0.0001)
        assertEquals("the state line says the same surplus", num(dilawar.figure), nums(dilawar.lines.last())[0], 0.0001)
        assertTrue("and says it is more than earned", dilawar.lines.last().startsWith(env().getString(W.staff_overpaid, "").trim()))
        assertEquals(AnswerCard.Mood.GOOD, dilawar.mood)

        // Last month: its own days, its own marks, its own payments.
        val last = thisMonth.minusMonths(1)
        val lastCard = ask(p.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAY, listOf(p.aslam), VoiceQuestion.Window.LAST_MONTH))
        val lastEarned = earned("30000", 1.0, last)
        assertEquals(listOf(lastEarned, 0.0, 9_999.0), nums(lastCard.lines[1]))
        assertEquals(dec(lastEarned.toString(), "-9999"), num(lastCard.figure), 0.0001)
        assertEquals(screenMonth(p.dao, p.aslam, last).due, num(lastCard.figure), 0.0001)
    }

    // ------------------------------------------------------------------------------------------------ F97 everyone's month

    /** F97: what is still to pay all the staff; an overpaid person is a row and adds nothing; a removed person is counted in one line. */
    @Test
    fun theMonthsSalariesStillToPayAreTheSumOfThoseWhoAreOwed() = blocking {
        val p = people("staff-owed")
        val m = thisMonth
        val aslamDue = dec(earned("30000", 2.5, m).toString(), "-5000", "-10000.50")
        val bilalDue = dec("20000", "-2500.25")
        val expected = dec(aslamDue.toString(), bilalDue.toString())

        val owed = ask(p.dao, Hudhud.Ask.Status(Hudhud.StatusOf.STAFF))
        assertEquals("still to pay: Aslam's and Bilal's; Dilawar was paid ahead and Chaman is not on the list", expected, num(owed.figure), 0.0001)
        assertEquals(setOf("Aslam Gill", "Bilal Dar"), owed.rows.map { it.name }.toSet())

        val month = ask(p.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAY))
        assertEquals("the pay card of everyone says the same figure", expected, num(month.figure), 0.0001)
        assertEquals("a row each for the three on the list", 3, month.rows.size)
        assertEquals(listOf("Aslam Gill", "Bilal Dar", "Dilawar Shah"), month.rows.map { it.name })
        assertEquals("the removed man had a mark and a payment: counted once, in a line", env().getString(W.hudhud_staff_removed_month, 1), month.lines.single())
        val dilawarRow = month.rows.last()
        assertTrue("Dilawar's row shows him paid ahead, with a minus", dilawarRow.figure.startsWith("−"))

        // The Staff screen: each person's card, summed over those still owed.
        var screenTotal = 0.0
        for (id in listOf(p.aslam, p.bilal, p.dilawar)) screenTotal += maxOf(screenMonth(p.dao, id, m).due, 0.0)
        assertEquals(screenTotal, num(owed.figure), 0.0001)
    }

    /** F97: nobody owed is said so, with no figure. */
    @Test
    fun nobodyOwedIsSaidAndNeverAFigureOfNought() = blocking {
        val dao = book("staff-settled")
        val from = first(thisMonth)
        val id = dao.insertStaff(Staff(name = "Ehsan Butt", monthlySalary = 12_000.0))
        dao.insertStaffPayment(StaffPayment(staffId = id, amount = 12_000.0, kind = Payroll.SALARY, timestamp = from + hour))
        val card = ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.STAFF))
        assertNull(card.figure)
        assertEquals(listOf(env().getString(W.hudhud_salary_none)), card.lines)
        val none = ask(book("staff-empty"), Hudhud.Ask.Status(Hudhud.StatusOf.STAFF))
        assertNull("no staff at all is no figure", none.figure)
    }

    // ------------------------------------------------------------------------------------------------ F98 what was paid

    /** F98: advances and salary handed over in a span: live rows only, the span's own edges, the removed man's payment too. */
    @Test
    fun whatWasPaidToTheStaffIsTheLivePaymentsOfTheSpan() = blocking {
        val p = people("staff-paid")
        val all = dec("5000", "10000.50", "2500.25", "30000", "3000")
        val card = ask(p.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAID))
        assertEquals("this month: the deleted advance, next month's 7,000.00 and last month's 9,999.00 are out", all, num(card.figure), 0.0001)
        assertEquals("advances", dec("5000", "2500.25", "3000"), lineNum(card, 0), 0.0001)
        assertEquals("salary paid", dec("10000.50", "30000"), lineNum(card, 1), 0.0001)
        assertEquals("five payments, newest first", 5, card.rows.size)
        assertTrue("the note written beside a payment is on its row", card.rows.any { it.sub!!.contains("Eid shopping") })

        val aslam = ask(p.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAID, listOf(p.aslam)))
        assertEquals(dec("5000", "10000.50"), num(aslam.figure), 0.0001)
        assertEquals(2, aslam.rows.size)

        val last = ask(p.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAID, emptyList(), VoiceQuestion.Window.LAST_MONTH))
        assertEquals("last month: the payment in its last millisecond", 9_999.0, num(last.figure), 0.0)

        // The Staff screens list the three on the list; their payments add to the card's total less the removed man's 3,000.00.
        val m = thisMonth
        var screenPaid = 0.0
        for (id in listOf(p.aslam, p.bilal, p.dilawar)) screenPaid += screenMonth(p.dao, id, m).let { it.advances + it.paid }
        assertEquals("the screen's cards miss Chaman, who was removed: his advance is in the card and in the drawer", dec(all.toString(), "-3000"), screenPaid, 0.0001)
        val drawerOut = p.dao.staffPaidBetween(first(m) - 1, first(m.plusMonths(1)) - 1)
        assertEquals("the day book and the drawer count every live payment, removed staff too", all, drawerOut, 0.0001)
    }

    // ------------------------------------------------------------------------------------------------ F99 the days away

    /** F99: today's marks (the rest are present), a month's days away split absent / paid leave / half, the removed man named. */
    @Test
    fun theDaysAwayAreTheMarkedDaysAndAnUnmarkedDayIsPresent() = blocking {
        val p = people("staff-away")
        val today = ask(p.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.ATTENDANCE))
        assertEquals("one absent today: Aslam", 1.0, num(today.figure), 0.0)
        assertTrue(today.lines.any { it.contains("Aslam Gill") })
        assertEquals("present: the other two on the list; the removed man is not counted", 2.0, lineNum(today, today.lines.lastIndex), 0.0)

        val month = ask(p.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.ATTENDANCE, emptyList(), VoiceQuestion.Window.THIS_MONTH))
        assertEquals("days away, everyone on the list: Aslam 4 (2 absent, 1 half, 1 paid leave) and Dilawar 1", 5.0, num(month.figure), 0.0)
        assertEquals("absent, paid leave, half day", listOf(3.0, 1.0, 1.0), month.lines.take(3).map { num(it.substringAfterLast(": ")) })
        assertEquals(listOf("Aslam Gill", "Dilawar Shah"), month.rows.map { it.name })
        assertEquals(listOf(4.0, 1.0), month.rows.map { num(it.figure) })

        val aslam = ask(p.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.ATTENDANCE, listOf(p.aslam), VoiceQuestion.Window.THIS_MONTH))
        assertEquals(4.0, num(aslam.figure), 0.0)
        assertEquals("a row for each marked day", 4, aslam.rows.size)
        // The screen's own marks for the month: the same four rows.
        val (from, to, _) = Payroll.monthRange(now)
        assertEquals(4, p.dao.observeAttendanceBetween(from, to).first().count { it.staffId == p.aslam })

        val chaman = ask(p.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.ATTENDANCE, listOf(p.chaman), VoiceQuestion.Window.THIS_MONTH))
        assertEquals("a removed man named is read, and said removed", 1.0, num(chaman.figure), 0.0)
        assertTrue(chaman.lines.contains(env().getString(W.hudhud_staff_removed)))
    }

    // ------------------------------------------------------------------------------------------------ the owner's alone

    /** Every staff card is the owner's alone: a manager and a cashier get the refusal, with no figure, no name, no number. */
    @Test
    fun aManagerAndACashierAreRefusedEveryStaffFigure() = blocking {
        val p = people("staff-roles")
        val asks = listOf(
            Hudhud.Ask.Count(Hudhud.Thing.STAFF),
            Hudhud.Ask.Status(Hudhud.StatusOf.STAFF),
            Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PERSON),
            Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PERSON, listOf(p.aslam)),
            Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAY),
            Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAY, listOf(p.aslam)),
            Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAY, listOf(p.aslam), VoiceQuestion.Window.LAST_MONTH),
            Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAID),
            Hudhud.Ask.Record(Hudhud.RecordFacet.ATTENDANCE),
            Hudhud.Ask.Record(Hudhud.RecordFacet.ATTENDANCE, emptyList(), VoiceQuestion.Window.THIS_MONTH)
        )
        val owner = asks.map { ask(p.dao, it) }
        assertTrue("the control: the owner is told a figure or a name by every one", owner.all { it.figure != null || it.rows.isNotEmpty() || it.lines.size > 1 })
        val sayings = setOf("Aslam Gill", "Bilal Dar", "Dilawar Shah", "0300 0000001", "30,000", "20,000", "24,000", hashMarker, saltMarker)
        for (role in listOf(Role.MANAGER, Role.CASHIER)) {
            Access.signIn(Staff(id = 90, name = "Guest $role", monthlySalary = 1.0, role = role))
            for (a in asks) {
                val card = ask(p.dao, a)
                assertNull("$role, $a: no figure", card.figure)
                assertTrue("$role, $a: no rows", card.rows.isEmpty())
                assertEquals("$role, $a: the owner-only line", listOf(env().getString(W.hudhud_owner_only_exact)), card.lines)
                assertTrue("$role, $a: nothing of the staff", sayings.none { text(card).contains(it) })
            }
        }
        Access.signOut()
    }

    /** A helper's phone has nobody signed in, so every permission reads true there: "how many staff" gave him the count (22 Dec 2026). */
    @Test
    fun aHelperIsNotToldHowManyWorkHere() = blocking {
        val p = people("staff-helper")
        val q = Hudhud.Ask.Count(Hudhud.Thing.STAFF)
        assertEquals("the control: the owner is told", 3.0, num(ask(p.dao, q).figure), 0.0)
        val card = AnswerFacts.count(HudhudRolesEnv(now, viewer = true), p.dao, Hudhud.Thing.STAFF, null, p.dao.partiesWithBalanceOnce())
        assertNull(card.figure)
        assertTrue(card.rows.isEmpty())
        assertEquals(listOf(env().getString(W.hudhud_owner_only_exact)), card.lines)
    }
}
