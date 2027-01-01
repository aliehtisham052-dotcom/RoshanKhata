package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.BookEngine.About
import com.innovation313.roshankhata.data.BookEngine.Answer
import com.innovation313.roshankhata.data.BookEngine.By
import com.innovation313.roshankhata.data.BookEngine.Pick
import com.innovation313.roshankhata.data.BookEngine.Plan
import com.innovation313.roshankhata.data.BookEngine.Side
import com.innovation313.roshankhata.data.BookEngine.Span
import com.innovation313.roshankhata.data.BookEngine.Want
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The book engine over a real book: the 30 questions of scripts/experiments/book_engine/FROZEN_30.md, whose answers were worked out by
 * hand and committed before the engine was written. Every question is a [Plan] made here by hand: this proves the answers, not the
 * understanding of a spoken sentence. Then the engine's whole sums against the screens' own figures, month by month. Invented names only.
 */
class BookEngine30Test : AnswerFigureBase() {

    private fun at(m: Int, d: Int, h: Int = 10, y: Int = if (m >= 10) 2026 else 2027) =
        LocalDate.of(y, m, d).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() + h * hour

    private fun span(m: Int, d: Int, m2: Int, d2: Int) = Span(at(m, d, 0), at(m2, d2, 0))

    private val clock get() = at(1, 14, 12)
    private val jan get() = span(1, 1, 2, 1)
    private val dec get() = span(12, 1, 1, 1)
    private val lastWeek get() = span(1, 4, 1, 11)
    private val thisWeek get() = span(1, 11, 1, 18)

    private class Ids(
        val aslam: Long, val rashid: Long, val naveed: Long, val bilal: Long, val hamza: Long, val imran: Long,
        val sulphur: Long, val urea: Long, val dap: Long
    )

    private suspend fun seed(dao: KhataDao): Ids {
        suspend fun man(name: String, village: String?, customer: Boolean = true) =
            dao.insertParty(Party(name = name, village = village, isCustomer = customer, createdAt = at(10, 1)))
        val aslam = man("Aslam", "Chak 12"); val rashid = man("Rashid", "Chak 12"); val naveed = man("Naveed", "Chak 12")
        val bilal = man("Bilal", "Kot"); val hamza = man("Hamza", "Kot"); val yasir = man("Yasir", "Chak 12")
        val madina = man("Madina Traders", null, false); val kisan = man("Kisan Depot", null, false); val purana = man("Purana Depot", null, false)
        suspend fun goods(name: String, unit: String, company: String, kind: String) =
            dao.insertProduct(product(name, unit).copy(company = company, category = kind))
        val sulphur = goods("Sulphur", "bag", "Engro", "Pesticide"); val dap = goods("DAP", "bori", "Engro", "Fertilizer")
        val urea = goods("Urea", "bori", "FFC", "Fertilizer"); val zinc = goods("Zinc", "bag", "FMC", "Fertilizer")

        fun b(id: Long, name: String, q: Double, unit: String, rate: Double) = BillItem(billId = 0, productName = name, quantity = q, unit = unit, rate = rate, productId = id)
        suspend fun bill(who: Long, total: Double, day: Long, vararg items: BillItem) = dao.insertSupplierBill(
            LedgerEntry(partyId = who, amount = total, isGiven = false, entryNumber = "", timestamp = day),
            SupplierBill(partyId = who, totalAmount = total, billDate = day, createdAt = day), items.toList())
        bill(madina, 420_000.0, at(12, 1), b(urea, "Urea", 50.0, "bori", 4_000.0), b(dap, "DAP", 20.0, "bori", 11_000.0))
        bill(madina, 93_000.0, at(1, 5), b(sulphur, "Sulphur", 40.0, "bag", 900.0), b(dap, "DAP", 5.0, "bori", 11_500.0))
        bill(kisan, 137_500.0, at(1, 8), b(sulphur, "Sulphur", 10.0, "bag", 850.0), b(zinc, "Zinc", 10.0, "bag", 600.0), b(urea, "Urea", 30.0, "bori", 4_100.0))
        bill(purana, 100.0, at(1, 10), b(zinc, "Zinc", 1.0, "bag", 100.0))

        entry(dao, bilal, 1_000.0, true, at(10, 10))
        entry(dao, naveed, 15_000.0, true, at(11, 1))
        entry(dao, aslam, 45_000.0, true, at(12, 10), listOf(line(urea, "Urea", 10.0, "bori", 4_500.0)))
        entry(dao, rashid, 50_000.0, true, at(12, 12), listOf(line(dap, "DAP", 4.0, "bori", 12_500.0)))
        entry(dao, bilal, 14_700.0, true, at(12, 20), listOf(line(dap, "DAP", 1.0, "bori", 12_500.0), line(sulphur, "Sulphur", 2.0, "bag", 1_100.0)))
        entry(dao, hamza, 5_500.0, true, at(1, 2), listOf(line(sulphur, "Sulphur", 5.0, "bag", 1_100.0)))
        entry(dao, aslam, 12_400.0, true, at(1, 6), listOf(line(sulphur, "Sulphur", 3.0, "bag", 1_100.0), line(urea, "Urea", 2.0, "bori", 4_600.0)))
        entry(dao, naveed, 27_600.0, true, at(1, 9), listOf(line(urea, "Urea", 6.0, "bori", 4_600.0)))
        entry(dao, bilal, 3_200.0, true, at(1, 9), listOf(line(zinc, "Zinc", 4.0, "bag", 800.0)))
        walkIn(dao, at(1, 11), listOf(soldLine(sulphur, "Sulphur", 1.0, "bag", 1_200.0)), 1_200.0)
        // The traps: a loan, a deleted sale, a customer and a supplier in the recycle bin, goods brought back.
        entry(dao, bilal, 7_000.0, true, at(1, 5), loan = true)
        dao.softDeleteEntry(entry(dao, rashid, 99_999.0, true, at(1, 7)))
        entry(dao, yasir, 13_800.0, true, at(1, 8), listOf(line(urea, "Urea", 3.0, "bori", 4_600.0)))
        entry(dao, rashid, 12_500.0, false, at(1, 6), listOf(line(dap, "DAP", 1.0, "bori", 12_500.0)))

        val first = entry(dao, bilal, 1_000.0, false, at(10, 10, 11))
        entry(dao, aslam, 20_000.0, false, at(12, 15)); entry(dao, rashid, 30_000.0, false, at(12, 20))
        entry(dao, aslam, 5_000.0, false, at(1, 3)); entry(dao, hamza, 5_500.0, false, at(1, 10)); entry(dao, aslam, 8_000.0, false, at(1, 12))

        suspend fun spent(what: String, amount: Double, day: Long) =
            dao.insertCashEntry(CashEntry(amount = amount, isIncome = false, category = what, timestamp = day))
        spent("Rent", 25_000.0, at(12, 5)); spent("Electricity", 8_400.0, at(12, 20)); spent("Rent", 25_000.0, at(1, 5))
        spent("Tea", 1_500.0, at(1, 7)); spent("Electricity", 9_100.0, at(1, 9))

        suspend fun cheque(who: Long, amount: Double, got: Boolean, due: Long, status: Int = ChequeStatus.PENDING) =
            dao.insertCheque(Cheque(partyId = who, amount = amount, isReceived = got, dueDate = due, status = status))
        cheque(aslam, 10_000.0, true, at(1, 15)); cheque(hamza, 4_000.0, true, at(1, 17)); cheque(naveed, 6_000.0, true, at(1, 25))
        cheque(madina, 50_000.0, false, at(1, 16)); cheque(rashid, 7_000.0, true, at(1, 10), ChequeStatus.BOUNCED)

        val plan = dao.insertPlan(PaymentPlan(partyId = bilal, totalAmount = 12_000.0, installmentAmount = 3_000.0, nextDueDate = at(1, 5)))
        dao.insertInstallment(Installment(planId = plan, amount = 3_000.0, ledgerEntryId = first, paidAt = at(12, 5)))
        dao.insertPlan(PaymentPlan(partyId = aslam, totalAmount = 6_000.0, installmentAmount = 2_000.0, nextDueDate = at(1, 20)))

        val imran = dao.insertStaff(Staff(name = "Imran", monthlySalary = 15_000.0))
        for (d in listOf(at(12, 30, 0), at(1, 4, 0), at(1, 8, 0), at(1, 11, 0))) dao.saveAttendanceRow(StaffAttendance(staffId = imran, day = d, status = Payroll.ABSENT))
        dao.saveAttendanceRow(StaffAttendance(staffId = imran, day = at(1, 12, 0), status = Payroll.HALF))
        dao.insertStaffPayment(StaffPayment(staffId = imran, amount = 15_000.0, kind = Payroll.SALARY, timestamp = at(1, 1)))
        dao.insertStaffPayment(StaffPayment(staffId = imran, amount = 2_000.0, kind = Payroll.ADVANCE, timestamp = at(1, 6)))
        dao.insertStaffPayment(StaffPayment(staffId = imran, amount = 1_500.0, kind = Payroll.ADVANCE, timestamp = at(1, 11)))

        dao.softDeleteParties(listOf(yasir, purana))
        return Ids(aslam, rashid, naveed, bilal, hamza, imran, sulphur, urea, dap)
    }

    /** An answer as one short text, so a frozen answer and a given one are read side by side. */
    private fun told(a: Answer): String {
        fun n(v: Double) = java.math.BigDecimal(v).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        fun day(t: Long) = java.time.Instant.ofEpochMilli(t).atZone(ZoneOffset.UTC).toLocalDate().toString()
        fun l(x: BookEngine.Line) = listOfNotNull(x.name, x.at?.let { day(it) }, n(x.value), x.unit).joinToString(" ")
        return when (a) {
            is Answer.Figure -> listOfNotNull(n(a.value), a.unit, "(${a.records})").joinToString(" ")
            is Answer.Rows -> a.lines.joinToString(", ") { l(it) } + (if (a.noName.isEmpty()) "" else " + no name " + a.noName.joinToString(", ") { l(it) }) +
                (if (a.untold == 0) "" else " + untold ${a.untold}")
            is Answer.Day -> "${day(a.at)} ${n(a.amount)}"
            is Answer.Change -> "${n(a.now)} against ${n(a.before)}: ${n(a.by)}"
            Answer.None -> "none"
            Answer.NotWritten -> "not written"
            Answer.Refused -> "refused"
        }
    }

    @Test
    fun theThirtyQuestionsHaveTheirFrozenAnswers() = blocking {
        val dao = book("thirty")
        val x = seed(dao)
        val sulphur = setOf(x.sulphur)
        val two = Span(at(11, 14, 0), Long.MAX_VALUE)
        val owed = Plan(About.BALANCE, by = By.WHO, side = Side.IN)
        val asked: List<Triple<Int, Plan, String>> = listOf(
            Triple(1, Plan(About.PAYMENT, Want.DATE, pick = Pick.LAST, who = setOf(x.aslam)), "2027-01-12 8000"),
            Triple(2, Plan(About.PAYMENT, who = setOf(x.aslam), span = jan), "13000 (2)"),
            Triple(3, Plan(About.SALE, Want.QUANTITY, By.WHO, items = sulphur, span = jan), "Hamza 5 bag, Aslam 3 bag + no name 1 bag"),
            Triple(4, Plan(About.SALE, Want.QUANTITY, By.WHO, Pick.MOST, items = sulphur), "Hamza 5 bag + no name 1 bag"),
            Triple(5, Plan(About.SALE, Want.AMOUNT, By.WHO, Pick.LEAST, company = "Engro", span = dec), "Bilal 14700"),
            Triple(6, Plan(About.PURCHASE, Want.AMOUNT, By.COMPANY, Pick.LEAST, span = jan), "FMC 6000 + no name -500"),
            Triple(7, Plan(About.SALE, Want.AMOUNT, By.COMPANY, Pick.MOST, span = jan), "FFC 36800 + no name -100"),
            Triple(8, Plan(About.SALE, Want.QUANTITY, By.WHO, items = setOf(x.urea), butNot = Plan(About.PAYMENT)), "Naveed 6 bori"),
            Triple(9, Plan(About.PEOPLE, Want.COUNT, By.WHO, customers = true, butNot = Plan(About.SALE, span = dec)), "Hamza 1, Naveed 1"),
            Triple(10, owed.copy(butNot = Plan(About.PAYMENT, span = two)), "Naveed 42600, Bilal 24900"),
            Triple(11, owed.copy(pick = Pick.MOST), "Naveed 42600"),
            Triple(12, owed.copy(pick = Pick.MOST, who = setOf(x.rashid, x.aslam)), "Aslam 24400"),
            Triple(13, owed.copy(by = null, village = "Chak 12"), "74500 (3)"),
            Triple(14, owed.copy(over = 24_500.0), "Naveed 42600, Bilal 24900"),
            Triple(15, Plan(About.SALE, by = By.DAY, pick = Pick.MOST, span = jan), "2027-01-09 30800"),
            Triple(16, Plan(About.PAYMENT, by = By.MONTH, pick = Pick.MOST), "2026-12-01 50000"),
            Triple(17, Plan(About.SALE, span = jan, against = dec), "49900 against 109700: -59800"),
            Triple(18, Plan(About.EXPENSE, category = "Electricity", span = dec), "8400 (1)"),
            Triple(19, Plan(About.EXPENSE, by = By.CATEGORY, pick = Pick.MOST, span = jan), "Rent 25000"),
            Triple(20, Plan(About.PURCHASE, Want.RATE, pick = Pick.LAST, items = sulphur), "Kisan Depot 2027-01-08 850 bag"),
            Triple(21, Plan(About.PURCHASE, Want.RATE, By.WHO, Pick.LEAST, items = sulphur), "Kisan Depot 2027-01-08 850 bag"),
            Triple(22, Plan(About.CHEQUE, side = Side.IN, status = ChequeStatus.PENDING, span = thisWeek), "14000 (2)"),
            Triple(23, Plan(About.CHEQUE, by = By.WHO, status = ChequeStatus.BOUNCED), "Rashid 7000"),
            Triple(24, Plan(About.INSTALMENT, by = By.WHO, status = BookFacts.MISSED), "Bilal 3000"),
            Triple(25, Plan(About.RETURN, span = lastWeek), "12500 (1)"),
            Triple(26, Plan(About.ATTENDANCE, Want.COUNT, who = setOf(x.imran), status = Payroll.ABSENT, span = jan), "3 (3)"),
            Triple(27, Plan(About.STAFF_PAY, who = setOf(x.imran), status = Payroll.ADVANCE, span = jan), "3500 (2)"),
            Triple(28, Plan(About.SALE, Want.DATE, pick = Pick.FIRST, who = setOf(x.aslam)), "2026-12-10 45000"),
            Triple(29, Plan(About.STOCK, Want.QUANTITY, items = setOf(x.dap)), "21 bori (1)"),
            Triple(30, Plan(About.REASON), "not written")
        )
        val given = asked.map { (i, plan, _) -> "$i ${told(BookFacts.answer(dao, plan, clock))}" }
        given.forEach { println("BOOK30 $it") }
        assertEquals(asked.joinToString("\n") { "${it.first} ${it.third}" }, given.joinToString("\n"))
    }

    @Test
    fun aWholeSumIsTheScreensOwnFigure() = blocking {
        val dao = book("agree")
        seed(dao)
        suspend fun sum(about: About, s: Span) = (BookFacts.answer(dao, Plan(about, span = s), clock) as? Answer.Figure)?.value ?: 0.0
        for (m in listOf(span(10, 1, 11, 1), span(11, 1, 12, 1), dec, jan, lastWeek, span(1, 9, 1, 10))) {
            assertEquals("sales $m", dao.salesTotalBetween(m.from, m.to), sum(About.SALE, m), 0.001)
            assertEquals("payments $m", dao.customerReceivedBetween(m.from, m.to), sum(About.PAYMENT, m), 0.001)
            assertEquals("expenses $m", dao.cashbookExpensesBetween(m.from - 1, m.to - 1), sum(About.EXPENSE, m), 0.001)
            assertEquals("bills $m", dao.purchaseBillTotals(m.from, m.to - 1).sumOf { it.total }, sum(About.PURCHASE, m), 0.001)
        }
        val screen = dao.partiesWithBalanceOnce().filter { it.isCustomer && it.balance > 0 }.sumOf { it.balance }
        val told = BookFacts.answer(dao, Plan(About.BALANCE, side = Side.IN, customers = true), clock) as Answer.Figure
        assertEquals("to get", screen, told.value, 0.001)
    }

    @Test
    fun aCashierIsToldNoFigure() = blocking {
        val dao = book("cashier")
        seed(dao)
        Access.switchCounterMode(true)
        Access.signIn(Staff(id = 9, name = "Hamid", monthlySalary = 1.0, role = Role.CASHIER))
        for (about in About.values().filter { it != About.REASON }) assertEquals("$about", Answer.Refused, BookFacts.answer(dao, Plan(about), clock))
    }
}
