// Plan item 5B, batch B4, domain H (payment plans, qist): F73 a plan's progress (paid so far, what is left), F74 the open plans (how
// many, how many due, the total still to come), F75 an instalment is one khata payment and closes the plan when it is paid up, F76 the
// plans completed over a span. H had no formula before this batch: F73-F76 were written from the schema (payment_plans, installments)
// and the Plans screen's row. NOT RUN where it was written (Room needs Gradle): CI's :shared:desktopTest is its first run; a failure
// names the card, so read the answer code first (AnswerFacts.plans, AnswerRecordFacts.plan / plansClosed, KhataDao.recordPlanPayment).
package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The expected figures are worked out in the test from the plans and instalments it wrote (BigDecimal sums), never read from the code
 * under test. A plan is a promise, not a debt: making one moves no balance. Each instalment is one "I got" in the khata of its own
 * amount, so what the customer owes falls by the instalments and by nothing else, and no instalment is counted twice.
 */
class AnswerFiguresPlanTest : AnswerFigureBase() {

    private class Plans(
        val dao: KhataDao, val imran: Long, val twin1: Long, val twin2: Long, val bilal: Long, val sajid: Long, val rafiq: Long, val zahid: Long,
        val imranPlan: Long, val sajidPlan: Long, val zahidPlan: Long
    )

    /**
     * Open: Imran 6,000.60 with 2,000.20 and 1,000.10 paid (late since yesterday), Twin Khan 3,750.30 with 1,250.10 paid (due today),
     * the other Twin Khan 900 with nothing paid (due tomorrow), Bilal 500.50 with no day set. Completed: Sajid 3,750.30 in two
     * instalments today (1,250.10 + 2,500.20, which is 3,750.2999… in binary), Zahid 400 with 450.50 paid today (more than agreed),
     * Rafiq 1,000 in the last millisecond of last month. In the recycle bin: a second plan of Sajid's, 7,777.77.
     */
    private suspend fun plans(name: String): Plans {
        val dao = book(name)
        val imran = dao.insertParty(party("Imran Seeds", "0300 0000001"))
        val twin1 = dao.insertParty(party("Twin Khan", "0300 0000002"))
        val twin2 = dao.insertParty(party("Twin Khan", "0300 0000003"))
        val bilal = dao.insertParty(party("Bilal Traders", "0300 0000005"))
        val sajid = dao.insertParty(party("Sajid Feeds", "0300 0000006"))
        val rafiq = dao.insertParty(party("Rafiq Store", "0300 0000007"))
        val zahid = dao.insertParty(party("Zahid Kisan", "0300 0000008"))
        entry(dao, imran, 10_000.0, true, now - 40 * day)                       // goods on credit: Imran owes 10,000
        suspend fun plan(who: Long, total: Double, due: Long?, each: Double? = null) =
            dao.insertPlan(PaymentPlan(partyId = who, totalAmount = total, installmentAmount = each, nextDueDate = due, createdAt = now - 30 * day))
        val p1 = plan(imran, 6000.60, dayStart - 1, each = 2000.20)
        assertEquals("a plan made is no money moved", 10_000.0, dao.liveBalance(imran), 0.0001)
        dao.recordPlanPayment(p1, imran, 2000.20, 0.0, "Instalment", null, now - 10 * day)
        dao.recordPlanPayment(p1, imran, 1000.10, 2000.20, "Instalment", "second", now - 2 * day)
        val p2 = plan(twin1, 3750.30, dayEnd - 1)
        dao.recordPlanPayment(p2, twin1, 1250.10, 0.0, "Instalment", null, now - 3 * day)
        plan(twin2, 900.0, dayEnd)
        plan(bilal, 500.50, null)
        val p5 = plan(sajid, 3750.30, dayStart)
        dao.recordPlanPayment(p5, sajid, 1250.10, 0.0, "Instalment", null, now - 2 * hour)
        dao.recordPlanPayment(p5, sajid, 2500.20, 1250.10, "Instalment", null, now - hour)
        dao.softDeletePlan(plan(sajid, 7777.77, dayStart), now)
        val p7 = plan(zahid, 400.0, null)
        dao.recordPlanPayment(p7, zahid, 450.50, 0.0, "Instalment", null, now - hour)
        val p8 = plan(rafiq, 1000.0, null)
        dao.recordPlanPayment(p8, rafiq, 1000.0, 0.0, "Instalment", null, monthEdge(0) - 1)
        return Plans(dao, imran, twin1, twin2, bilal, sajid, rafiq, zahid, p1, p5, p7)
    }

    /** F74: the open plans, those due, and the total still to come; the Plans screen's rows say the same. */
    @Test
    fun theOpenPlansAreCountedOnceWithWhatIsLeftAndThoseDue() = blocking {
        val b = plans("plans-open")
        val left = dec("6000.60", "-2000.20", "-1000.10", "3750.30", "-1250.10", "900", "500.50")
        assertEquals("by hand: 3,000.30 + 2,500.20 + 900 + 500.50", 6901.0, left, 0.0001)
        val card = ask(b.dao, Hudhud.Ask.Status(Hudhud.StatusOf.PLANS))
        assertEquals("four open plans", 4.0, num(card.figure), 0.0)
        assertEquals("due today or passed: Imran's and the first Twin Khan's", 2.0, lineNum(card, 0), 0.0)
        assertEquals("still to come", left, lineNum(card, 1), 0.0001)

        // The Plans screen (both platforms read observePlans): the same four open rows, the same sum of what is left.
        val screen = b.dao.observePlans().first()
        val open = screen.filter { !it.isClosed }
        assertEquals(num(card.figure), open.size.toDouble(), 0.0)
        assertEquals(lineNum(card, 1), open.sumOf { it.remaining }, 0.0001)
        assertEquals("seven live plans on the screen: the binned one is not there", 7, screen.size)
        assertEquals("three completed", 3, screen.count { it.isClosed })
        // The bell's daily count reads the real clock; it is the same two unless midnight passed while the test ran.
        if (DayMath.startOfDay(System.currentTimeMillis()) == dayStart) assertEquals(2, LedgerAlerts.dueCounts(b.dao).plans)
    }

    /**
     * F74 and D15-02 (15 Dec 2026): an open plan already paid up is not due. Kashif Dairy's plan of 1,200.40 (due yesterday) took its
     * one instalment by live sync, which writes the khata entry and the instalment row and closes nothing; Rehan Agro's 800.80 (due
     * yesterday) has nothing paid. Before: the card said 2 due, the bell 1. After: both say 1 (Rehan's). Still open, both.
     */
    @Test
    fun anOpenPlanAlreadyPaidUpIsNotDueOnTheCardAsOnTheBell() = blocking {
        val dao = book("plans-paid-up-open")
        val kashif = dao.insertParty(party("Kashif Dairy", "0300 0000001"))
        val rehan = dao.insertParty(party("Rehan Agro", "0300 0000002"))
        val paidUp = dao.insertPlan(PaymentPlan(partyId = kashif, totalAmount = 1_200.40, nextDueDate = dayStart - 1, createdAt = now - 30 * day))
        val e = entry(dao, kashif, 1_200.40, false, now - 2 * hour)
        dao.insertInstallment(Installment(planId = paidUp, amount = 1_200.40, ledgerEntryId = e, paidAt = now - 2 * hour))
        dao.insertPlan(PaymentPlan(partyId = rehan, totalAmount = 800.80, nextDueDate = dayStart - 1, createdAt = now - 30 * day))
        assertFalse("live sync closed nothing", dao.getPlan(paidUp)!!.isClosed)

        val card = ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.PLANS))
        assertEquals("two open plans", 2.0, num(card.figure), 0.0)
        assertEquals("due: Rehan's only; Kashif's has nothing left to pay", 1.0, lineNum(card, 0), 0.0)
        assertEquals("still to come: Rehan's 800.80 and Kashif's nought", dec("800.80", "1200.40", "-1200.40"), lineNum(card, 1), 0.0001)
        // The bell's daily count reads the real clock; it is the same one unless midnight passed while the test ran.
        if (DayMath.startOfDay(System.currentTimeMillis()) == dayStart) assertEquals(1, LedgerAlerts.dueCounts(dao).plans)
    }

    /** F74: no open plan is no figure, never a nought. */
    @Test
    fun aBookWithNoOpenPlanGivesNoFigure() = blocking {
        val dao = book("plans-none")
        assertNull(ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.PLANS)).figure)
        val imran = dao.insertParty(party("Imran Seeds", "0300 0000001"))
        val id = dao.insertPlan(PaymentPlan(partyId = imran, totalAmount = 250.25, createdAt = now - day))
        assertEquals(1.0, num(ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.PLANS)).figure), 0.0)
        dao.recordPlanPayment(id, imran, 250.25, 0.0, "Instalment", null, now)
        assertNull("paid up: no longer open", ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.PLANS)).figure)
        assertNull(ask(dao, Hudhud.Ask.Record(Hudhud.RecordFacet.PLAN, listOf(imran))).figure)
    }

    /** F73: one customer's plan says the screen row's own figures: paid so far of the total, what is left, and his instalments. */
    @Test
    fun aCustomersPlanSaysWhatIsPaidAndWhatIsLeft() = blocking {
        val b = plans("plans-one")
        val paid = dec("2000.20", "1000.10")
        val left = dec("6000.60", "-2000.20", "-1000.10")
        assertEquals("by hand", 3000.30, left, 0.0001)
        val card = ask(b.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.PLAN, listOf(b.imran)))
        assertEquals("what is left", left, num(card.figure), 0.0001)
        assertEquals("paid so far of the total", listOf(paid, 6000.60), nums(card.lines[0]))
        assertEquals("left, said again on its line", left, num(card.lines[1]), 0.0001)
        assertEquals("each instalment as agreed", 2000.20, lineNum(card, 2), 0.0001)
        assertEquals("two instalments", 2.0, lineNum(card, 5), 0.0)
        assertEquals("newest first", listOf(1000.10, 2000.20), card.rows.map { num(it.figure) })

        // The Plans screen's row for him (Paid x of y, z left) reads the same PlanProgress.
        val row = b.dao.observePlans().first().single { it.id == b.imranPlan }
        assertEquals(paid, row.paidSoFar, 0.0001)
        assertEquals(6000.60, row.totalAmount, 0.0001)
        assertEquals(left, row.remaining, 0.0001)
        assertFalse(row.isClosed)

        // Two customers share the name Twin Khan: each card is his own plan, by his id.
        val twin1 = ask(b.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.PLAN, listOf(b.twin1)))
        assertEquals(dec("3750.30", "-1250.10"), num(twin1.figure), 0.0001)
        val twin2 = ask(b.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.PLAN, listOf(b.twin2)))
        assertEquals(900.0, num(twin2.figure), 0.0001)
        assertTrue("nothing paid yet: no instalment row", twin2.rows.isEmpty())

        // A completed plan has nothing left to say as a figure; its line still says paid of total.
        val sajid = ask(b.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.PLAN, listOf(b.sajid)))
        assertNull(sajid.figure)
        assertEquals(listOf(3750.30, 3750.30), nums(sajid.lines[0]))
        // Paid more than agreed: what is left is nought, never a minus.
        val zahid = b.dao.observePlans().first().single { it.id == b.zahidPlan }
        assertEquals(450.50, zahid.paidSoFar, 0.0001)
        assertEquals(0.0, zahid.remaining, 0.0)
    }

    /** F75: an instalment is one khata payment of its own amount, and the plan closes when it is paid up, to the paisa. */
    @Test
    fun anInstalmentIsOneKhataPaymentAndThePlanClosesWhenPaidUp() = blocking {
        val b = plans("plans-money")
        // Imran owed 10,000 and paid two instalments: the plan itself took nothing off.
        assertEquals(dec("10000", "-2000.20", "-1000.10"), b.dao.liveBalance(b.imran), 0.0001)
        assertEquals("by hand", 6999.70, b.dao.liveBalance(b.imran), 0.0001)
        // The others had no dues: each stands paid ahead by exactly his instalments.
        assertEquals(-1250.10, b.dao.liveBalance(b.twin1), 0.0001)
        assertEquals(0.0, b.dao.liveBalance(b.twin2), 0.0)
        assertEquals(dec("-1250.10", "-2500.20"), b.dao.liveBalance(b.sajid), 0.0001)
        assertEquals(-450.50, b.dao.liveBalance(b.zahid), 0.0001)
        // Every instalment row points at one khata entry of the same amount, and no entry is used twice.
        val rows = b.dao.allInstallmentsForBackup()
        assertEquals(7, rows.size)
        assertEquals(7, rows.map { it.ledgerEntryId }.toSet().size)
        for (r in rows) {
            val e = b.dao.getEntry(r.ledgerEntryId)!!
            assertEquals(r.amount, e.amount, 0.0)
            assertFalse("an instalment is an I got", e.isGiven)
            assertEquals(r.paidAt, e.timestamp)
        }
        // What Hudhud says Imran owes is the khata's figure, the instalments taken off once.
        val toGet = ask(b.dao, Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET))
        assertEquals(6999.70, num(toGet.figure), 0.0001)

        // 1,250.10 + 2,500.20 is 3,750.2999… in binary: the plan of 3,750.30 is paid up all the same, and closed at that moment.
        val sajid = b.dao.getPlan(b.sajidPlan)!!
        assertTrue(sajid.isClosed)
        assertEquals(now - hour, sajid.closedAt)
        assertTrue("paid over the total closes it too", b.dao.getPlan(b.zahidPlan)!!.isClosed)
        val imran = b.dao.getPlan(b.imranPlan)!!
        assertFalse("3,000.30 still to come", imran.isClosed)
        assertNull(imran.closedAt)
        // An instalment taken in cash is cash in the drawer, once: today's three (1,250.10 + 2,500.20 + 450.50).
        val drawer = DayCloseMath.drawerByTheBooks(b.dao, now)
        assertEquals(dec("1250.10", "2500.20", "450.50"), drawer.kIn, 0.0001)
        assertEquals(dec("1250.10", "2500.20", "450.50"), num(ask(b.dao, Hudhud.Ask.Drawer).figure), 0.0001)
    }

    /** F76: the plans completed, over the month, last month and ever, by the day each closed. */
    @Test
    fun thePlansCompletedAreCountedByTheDayTheyClosed() = blocking {
        val b = plans("plans-closed")
        val ever = ask(b.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.PLAN_CLOSED))
        assertEquals("Sajid's, Zahid's and Rafiq's", 3.0, num(ever.figure), 0.0)
        assertEquals("each plan's agreed total, once", listOf(400.0, 1000.0, 3750.30), ever.rows.map { num(it.figure) }.sorted())
        val month = ask(b.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.PLAN_CLOSED, window = VoiceQuestion.Window.THIS_MONTH))
        assertEquals("closed today: Sajid's and Zahid's", 2.0, num(month.figure), 0.0)
        val last = ask(b.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.PLAN_CLOSED, window = VoiceQuestion.Window.LAST_MONTH))
        assertEquals("closed in the last millisecond of last month: Rafiq's", 1.0, num(last.figure), 0.0)
        assertEquals(listOf(1000.0), last.rows.map { num(it.figure) })
        val today = ask(b.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.PLAN_CLOSED, window = VoiceQuestion.Window.TODAY))
        assertEquals(2.0, num(today.figure), 0.0)
        // One customer's completed plans: Sajid's one (his binned plan was never completed and is not there).
        val sajid = ask(b.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.PLAN_CLOSED, listOf(b.sajid)))
        assertEquals(1.0, num(sajid.figure), 0.0)
        assertNull("an open plan is not a completed one", ask(b.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.PLAN_CLOSED, listOf(b.imran))).figure)
    }
}
