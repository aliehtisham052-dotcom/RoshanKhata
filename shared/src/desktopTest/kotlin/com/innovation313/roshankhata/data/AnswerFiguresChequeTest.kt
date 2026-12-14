// Plan item 5B, batch B4, domain G (cheques): F58 a cheque is due from its day on, F70 the pending cheques (how many, the sums received
// and given, how many due), F71 the bounced and the cleared ones and a customer's own, F72 a cleared cheque is one khata payment, once.
// NOT RUN where it was written (Room needs Gradle): CI's :shared:desktopTest is its first run; a failure names the card, so read the
// answer code first (AnswerFacts.cheques / chequesIn / cheque, AnswerRecordFacts.cheques, KhataDao.clearCheque / settleCheque).
package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The expected figures are worked out in the test from the cheques it wrote (BigDecimal sums), never read from the code under test.
 * A cheque is not money until it clears: a pending, bounced or cancelled one moves no balance and is in no drawer, and a cleared one
 * is one khata entry of its own amount, written once.
 */
class AnswerFiguresChequeTest : AnswerFigureBase() {

    private class Book(val dao: KhataDao, val imran: Long, val twin1: Long, val twin2: Long, val nasir: Long, val twin2Pending: Long)

    /**
     * Ten cheques. Pending: three received (1,500.50 late, 2,500.25 due today, 700.70 dated tomorrow) and two given (4,000.40 due now,
     * 300.30 in ten days). One in the recycle bin, one bounced, two cleared (one received, one given), one cancelled.
     */
    private suspend fun cheques(name: String): Book {
        val dao = book(name)
        val imran = dao.insertParty(party("Imran Seeds", "0300 0000001"))
        val twin1 = dao.insertParty(party("Twin Khan", "0300 0000002"))
        val twin2 = dao.insertParty(party("Twin Khan", "0300 0000003"))
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000004", customer = false))
        suspend fun cheque(who: Long, amount: Double, received: Boolean, due: Long, number: String) =
            dao.insertCheque(Cheque(partyId = who, amount = amount, isReceived = received, chequeNumber = number, bankName = "Test Bank",
                dueDate = due, createdAt = now - 5 * day))
        cheque(imran, 1500.50, true, dayStart - 1, "100001")                 // the last millisecond of yesterday: due, and late
        cheque(twin1, 2500.25, true, dayEnd - 1, "100002")                   // the last millisecond of today: due today
        val ahead = cheque(twin2, 700.70, true, dayEnd, "100003")            // the first moment of tomorrow: not due yet
        cheque(nasir, 4000.40, false, now, "100004")                         // given, due now
        cheque(nasir, 300.30, false, dayStart + 10 * day, "100005")          // given, in ten days
        dao.softDeleteCheque(cheque(imran, 999.99, true, now, "100006"), now)                                    // binned: in no figure
        assertTrue(dao.settleCheque(cheque(imran, 800.80, true, dayStart - 3 * day, "100007"), ChequeStatus.BOUNCED, now))
        assertNotNull(dao.clearCheque(cheque(twin1, 600.60, true, dayStart - 2 * day, "100008"), "Cheque cleared", now))
        assertNotNull(dao.clearCheque(cheque(nasir, 5000.0, false, dayStart - 2 * day, "100009"), "Cheque cleared", now))
        assertTrue(dao.settleCheque(cheque(twin2, 150.15, true, dayStart - day, "100010"), ChequeStatus.CANCELLED, now))
        return Book(dao, imran, twin1, twin2, nasir, ahead)
    }

    /** F70 and F58: the pending cheques, by the way they go, and how many are due. */
    @Test
    fun thePendingChequesAreCountedOnceWithTheirSumsAndThoseDue() = blocking {
        val b = cheques("cheques-pending")
        val card = ask(b.dao, Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES))
        assertEquals("five pending", 5.0, num(card.figure), 0.0)
        assertEquals("received: three, 1,500.50 + 2,500.25 + 700.70", listOf(3.0, dec("1500.50", "2500.25", "700.70")), lineNums(card, 0))
        assertEquals("by hand", 4701.45, lineNums(card, 0)[1], 0.0001)
        assertEquals("given: two, 4,000.40 + 300.30", listOf(2.0, dec("4000.40", "300.30")), lineNums(card, 1))
        assertEquals("due today or passed: yesterday's, today's and the one given due now", 3.0, lineNum(card, 2), 0.0)

        // The Cheques screen's own list (both platforms read observeCheques): the same five pending, the same amounts.
        val screen = b.dao.observeCheques().first()
        val pending = screen.filter { it.status == ChequeStatus.PENDING }
        assertEquals(num(card.figure), pending.size.toDouble(), 0.0)
        assertEquals(lineNums(card, 0)[1], pending.filter { it.isReceived }.sumOf { it.amount }, 0.0001)
        assertEquals(lineNums(card, 1)[1], pending.filter { !it.isReceived }.sumOf { it.amount }, 0.0001)
        assertEquals("nine live cheques on the screen: the binned one is not there", 9, screen.size)

        // F58, the one rule of the bell, the Home chip and the 9:00 notice: pending and dated before the end of today.
        val own = b.dao.pendingChequesOnce()
        assertEquals(3, own.count { ChequesDue.isDue(it, ChequesDue.endOfToday(now)) })
        assertEquals("only yesterday's is late", 1, own.count { ChequesDue.isDue(it, ChequesDue.endOfToday(now)) && ChequesDue.isLate(it, now) })
        assertEquals(dayEnd, ChequesDue.endOfToday(now))
        val summary = ChequesDue.summarise(own, emptyMap(), now)
        assertEquals(2, summary.received)
        assertEquals(dec("1500.50", "2500.25"), summary.receivedTotal, 0.0001)
        assertEquals(1, summary.issued)
        assertEquals(4000.40, summary.issuedTotal, 0.0001)
        assertEquals(1, summary.late)

        // One customer's cheque still good to deposit: his own amount (the one dated tomorrow).
        val valid = ask(b.dao, Hudhud.Ask.Cheque(Hudhud.ChequeAsk.VALID, listOf(b.twin2)))
        assertEquals(700.70, num(valid.figure), 0.0001)
    }

    /** F70: no pending cheque is no figure, never a nought. */
    @Test
    fun aBookWithNoPendingChequeGivesNoFigure() = blocking {
        val dao = book("cheques-none")
        assertNull(ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES)).figure)
        val imran = dao.insertParty(party("Imran Seeds", "0300 0000001"))
        val id = dao.insertCheque(Cheque(partyId = imran, amount = 250.25, isReceived = true, dueDate = now))
        assertEquals(1.0, num(ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES)).figure), 0.0)
        assertNotNull(dao.clearCheque(id, "Cheque cleared", now))
        assertNull("cleared: no longer pending", ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES)).figure)
        assertNull(ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES, Hudhud.ChequeState.BOUNCED)).figure)
    }

    /** F71: the bounced and the cleared cheques, and one customer's own by the way each stands. */
    @Test
    fun theBouncedTheClearedAndACustomersOwnChequesAreTheScreensRows() = blocking {
        val b = cheques("cheques-states")
        val bounced = ask(b.dao, Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES, Hudhud.ChequeState.BOUNCED))
        assertEquals(1.0, num(bounced.figure), 0.0)
        assertEquals(listOf(1.0, 800.80), lineNums(bounced, 0))
        assertEquals("none given bounced: a count of nought and no amount", listOf(0.0), lineNums(bounced, 1))
        assertEquals(listOf(800.80), bounced.rows.map { num(it.figure) })

        val cleared = ask(b.dao, Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES, Hudhud.ChequeState.CLEARED))
        assertEquals(2.0, num(cleared.figure), 0.0)
        assertEquals(listOf(1.0, 600.60), lineNums(cleared, 0))
        assertEquals(listOf(1.0, 5000.0), lineNums(cleared, 1))

        // Imran: one pending and one bounced; the one in the bin is not his any more.
        val imran = ask(b.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.CHEQUE, listOf(b.imran)))
        assertEquals(2.0, num(imran.figure), 0.0)
        assertEquals(listOf(1.0, 1.0), listOf(lineNum(imran, 0), lineNum(imran, 1)))
        assertEquals("newest due day first: the pending 1,500.50, then the bounced 800.80", listOf(1500.50, 800.80), imran.rows.map { num(it.figure) })
        // Two customers share the name Twin Khan: each card is his own cheques, by his id.
        val twin1 = ask(b.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.CHEQUE, listOf(b.twin1)))
        assertEquals(listOf(2500.25, 600.60), twin1.rows.map { num(it.figure) })
        val twin2 = ask(b.dao, Hudhud.Ask.Record(Hudhud.RecordFacet.CHEQUE, listOf(b.twin2)))
        assertEquals(listOf(700.70, 150.15), twin2.rows.map { num(it.figure) })
        // The whole list as recorded: every live cheque, the binned one left out.
        val kinds = ask(b.dao, Hudhud.Ask.Cheque(Hudhud.ChequeAsk.KIND))
        assertEquals(9.0, num(kinds.figure), 0.0)

        // The screen's list holds the same rows in each state.
        val screen = b.dao.observeCheques().first()
        assertEquals(1, screen.count { it.status == ChequeStatus.BOUNCED })
        assertEquals(2, screen.count { it.status == ChequeStatus.CLEARED })
        assertEquals(1, screen.count { it.status == ChequeStatus.CANCELLED })
    }

    /** F72: only clearing moves money, by the cheque's own amount, once; and a cheque is never cash in the drawer. */
    @Test
    fun aChequeMovesTheBalanceOnlyWhenItClearsAndOnlyOnce() = blocking {
        val dao = book("cheques-money")
        val imran = dao.insertParty(party("Imran Seeds", "0300 0000001"))
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000004", customer = false))
        entry(dao, imran, 2000.0, true, now - 2 * day)                         // goods sold on credit: he owes 2,000
        entry(dao, nasir, 9000.0, false, now - 2 * day)                        // goods bought on credit: the shop owes 9,000
        val got = dao.insertCheque(Cheque(partyId = imran, amount = 600.60, isReceived = true, dueDate = now))
        val bad = dao.insertCheque(Cheque(partyId = imran, amount = 800.80, isReceived = true, dueDate = now))
        val gave = dao.insertCheque(Cheque(partyId = nasir, amount = 5000.0, isReceived = false, dueDate = now))
        assertEquals("a pending cheque is not money", 2000.0, dao.liveBalance(imran), 0.0001)
        assertEquals(-9000.0, dao.liveBalance(nasir), 0.0001)

        assertTrue(dao.settleCheque(bad, ChequeStatus.BOUNCED, now))
        assertEquals("a bounced cheque is still owed", 2000.0, dao.liveBalance(imran), 0.0001)

        val entryId = dao.clearCheque(got, "Cheque cleared", now)
        assertNotNull(entryId)
        assertEquals("2,000 less the 600.60 that cleared", dec("2000", "-600.60"), dao.liveBalance(imran), 0.0001)
        assertEquals("by hand", 1399.40, dao.liveBalance(imran), 0.0001)
        assertNull("a cleared cheque does not clear again", dao.clearCheque(got, "Cheque cleared", now))
        assertFalse("nor bounce after it cleared", dao.settleCheque(got, ChequeStatus.BOUNCED, now))
        assertEquals(1399.40, dao.liveBalance(imran), 0.0001)
        val stored = dao.getCheque(got)!!
        assertEquals(ChequeStatus.CLEARED, stored.status)
        assertEquals("the cheque points at its one khata entry", entryId, stored.ledgerEntryId)
        assertEquals(PaymentMethod.CHEQUE, dao.getEntry(entryId!!)!!.paymentMethod)

        assertNotNull(dao.clearCheque(gave, "Cheque cleared", now))
        assertEquals("9,000 owed less the 5,000 cheque that cleared", -4000.0, dao.liveBalance(nasir), 0.0001)

        // The balances Hudhud tells are these: what Imran owes is to get, what Nasir is owed is to give.
        val toGet = ask(dao, Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET))
        val toGive = ask(dao, Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GIVE))
        assertEquals(1399.40, num(toGet.figure), 0.0001)
        assertEquals(4000.0, num(toGive.figure), 0.0001)
        // No cheque is cash: the drawer by the books holds nothing of them.
        val drawer = DayCloseMath.drawerByTheBooks(dao, now)
        assertEquals(0.0, drawer.kIn, 0.0)
        assertEquals(0.0, drawer.kOut, 0.0)
        assertEquals(0.0, drawer.expected, 0.0)
    }

    /**
     * BC-1051 (fixed 14 Dec 2026). A customer sent to the recycle bin keeps his pending cheque as a live row; the Cheques screen and
     * the Home chip leave it out (their queries ask the party's bin flag) and pendingChequesOnce did not, so Hudhud's cheques card, the
     * bell and the notices still counted it: 2 cheques 4,000.75 against the screen's 1 cheque 1,500.50. With nobody in the bin the card
     * reads as it always did.
     */
    @Test
    fun aBinnedCustomersPendingChequeIsOnNoCardAsItIsOnNoScreen() = blocking {
        val dao = book("cheques-binned-party")
        val imran = dao.insertParty(party("Imran Seeds", "0300 0000001"))
        val bilal = dao.insertParty(party("Bilal Traders", "0300 0000005"))
        dao.insertCheque(Cheque(partyId = imran, amount = 1500.50, isReceived = true, dueDate = now))
        dao.insertCheque(Cheque(partyId = bilal, amount = 2500.25, isReceived = true, dueDate = now))
        // Nobody binned: both cheques, on the card as on the screen.
        val both = ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES))
        assertEquals(listOf(2.0, 4000.75), lineNums(both, 0))
        assertEquals(2, dao.observeCheques().first().count { it.status == ChequeStatus.PENDING })

        assertTrue(dao.softDeleteParties(listOf(bilal), now).isEmpty())
        assertEquals("the screen lists Imran's alone", 1, dao.observeCheques().first().count { it.status == ChequeStatus.PENDING })
        val card = ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES))
        assertEquals("the card said 2", 1.0, num(card.figure), 0.0)
        assertEquals("the card said 2 and 4,000.75", listOf(1.0, 1500.50), lineNums(card, 0))
        assertEquals("due: Imran's alone", 1.0, lineNum(card, 2), 0.0)
        assertEquals(listOf(imran), dao.pendingChequesOnce().map { it.partyId })
        // The bell's daily count and the 9:00 notice read the same query (the real clock: skipped if midnight passed meanwhile).
        if (DayMath.startOfDay(System.currentTimeMillis()) == dayStart) {
            assertEquals(1, LedgerAlerts.dueCounts(dao).cheques)
            val notice = Automations.cheques(dao, System.currentTimeMillis())
            assertEquals(1, notice.count)
            assertEquals(1500.50, notice.receivedTotal, 0.0001)
        }
        // Back from the bin, his cheque counts again: nothing was lost.
        dao.restoreParty(bilal)
        assertEquals(listOf(2.0, 4000.75), lineNums(ask(dao, Hudhud.Ask.Status(Hudhud.StatusOf.CHEQUES)), 0))
    }
}
