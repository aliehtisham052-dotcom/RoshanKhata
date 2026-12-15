// Plan item 5B, batch B8, domain Q (what is told by trade): F64 the season book (both screens read the same readers and SeasonBook), F121 which seasons the
// Seasons page shows and where it starts reading, F122 who still owes for a season, F123 the season the owner wrote on an entry and the assistant's trade gate.
// NOT RUN where it was written (Room needs Gradle): CI's :shared:desktopTest is its first run; a failure names the figure, so read KhataDao's
// observeSeasonLinesSince / observeSeasonCarriedIn / seasonTagStarts and SeasonBook.book first. The two screens (phone SeasonsActivity, computer SeasonsPane) are
// not callable from this module: they run exactly the reading written out in [read] below, which is what the test compares with the book worked out by hand.
package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The season is the one running today (cur) and the one before it (prev), whatever day the test runs on. Customers (invented, all of one shop):
 *   Hamid: 10,000.50 on credit 10 days into prev; 4,000.00 on credit and a payment of 6,000.25 on the first morning of cur. The payment settles the OLDEST
 *          credit first: prev 6,000.25 cleared, 4,000.25 out; cur 4,000.00 out.
 *   Bilal: 2,500.75 on credit 20 days into prev, paid in full 40 days into prev: cleared, and the day it was cleared is counted from the harvest's end.
 *   Zubair: 3,000.00 on credit written 20 days BEFORE prev began, tagged by the owner to cur: it is cur's credit (the reading starts early enough to take it in).
 *   Rashid: a Qarz-e-Hasna loan of 5,000.00, a credit of 1,500.00 in cur and a payment of 500.00: the payment goes to the older loan, so cur's 1,500.00 is untouched
 *          and the loan is no season's credit.
 *   Qasim: a credit of 900.00 in cur with no tag (the date decides, and the assistant never turns a date into a season).
 * Left out: a supplier's 9,999.00, a customer in the bin (8,888.00) and an entry deleted (777.00).
 * By hand, cur: 4 customers, 9,400.00 out (4,000.00 + 3,000.00 + 1,500.00 + 900.00), 0.00 back; prev: 2 customers, 12,501.25 out, 8,501.00 back
 * (6,000.25 + 2,500.75), 4,000.25 still out, one customer cleared (Bilal).
 */
class AnswerFiguresSeasonTest : AnswerFigureBase() {

    private class Seasons(val dao: KhataDao, val cur: SeasonBook.Season, val prev: SeasonBook.Season, val hamid: Long, val bilal: Long, val zubair: Long, val rashid: Long,
                          val qasim: Long, val paidAt: Long)

    private suspend fun seasons(name: String): Seasons {
        val dao = book(name)
        val cur = SeasonBook.seasonOf(now)
        val prev = cur.previous()
        val prevStart = SeasonBook.seasonStart(prev)
        val curStart = SeasonBook.seasonStart(cur)
        val hamid = dao.insertParty(party("Hamid Khan", "0300 0000001"))
        val bilal = dao.insertParty(party("Bilal Ahmed", "0300 0000002"))
        val zubair = dao.insertParty(party("Zubair Ali", "0300 0000003"))
        val rashid = dao.insertParty(party("Rashid Mehmood", "0300 0000004"))
        val qasim = dao.insertParty(party("Qasim Raza", "0300 0000005"))
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000006", customer = false))
        val irfan = dao.insertParty(party("Irfan Stores", "0300 0000007"))
        entry(dao, hamid, 10_000.50, given = true, at = prevStart + 10 * day)
        entry(dao, hamid, 4_000.0, given = true, at = curStart + hour)
        entry(dao, hamid, 6_000.25, given = false, at = curStart + 2 * hour)
        dao.softDeleteEntry(entry(dao, hamid, 777.0, given = true, at = curStart + hour), now)
        entry(dao, bilal, 2_500.75, given = true, at = prevStart + 20 * day)
        val paidAt = prevStart + 40 * day
        entry(dao, bilal, 2_500.75, given = false, at = paidAt)
        val tagged = entry(dao, zubair, 3_000.0, given = true, at = prevStart - 20 * day)
        dao.updateEntry(dao.getEntry(tagged)!!.copy(season = cur.key))
        entry(dao, rashid, 5_000.0, given = true, at = curStart + hour, loan = true)
        entry(dao, rashid, 1_500.0, given = true, at = curStart + 2 * hour)
        entry(dao, rashid, 500.0, given = false, at = curStart + 3 * hour)
        entry(dao, nasir, 9_999.0, given = true, at = curStart + hour)
        entry(dao, irfan, 8_888.0, given = true, at = curStart + hour)
        dao.softDeleteParty(irfan, now)
        entry(dao, qasim, 900.0, given = true, at = curStart + hour)
        return Seasons(dao, cur, prev, hamid, bilal, zubair, rashid, qasim, paidAt)
    }

    /** What both screens run (SeasonsActivity and SeasonsPane): the window, the reading's first day, the three readers and the book. */
    private suspend fun read(dao: KhataDao): Pair<SeasonBook.Season, List<SeasonBook.PartySeason>> {
        val first = SeasonBook.window(now)
        val since = SeasonBook.readFrom(first, dao.seasonTagStarts(SeasonBook.seasonStart(first)))
        val lines = dao.observeSeasonLinesSince(since).first()
        val carried = dao.observeSeasonCarriedIn(since).first()
        return first to SeasonBook.book(lines, carriedIn = carried.associate { it.partyId to it.net }).filter { it.season >= first }
    }

    private fun daysFromHarvestEnd(season: SeasonBook.Season, at: Long): Int {
        val end = LocalDate.ofEpochDay(Math.floorDiv(SeasonBook.harvestEnd(season), day))
        return (LocalDate.ofEpochDay(Math.floorDiv(at, day)).toEpochDay() - end.toEpochDay()).toInt()
    }

    /** F121: the page shows the season running now and the one before it, and starts reading early enough to take in a credit tagged to a shown season. */
    @Test
    fun thePageShowsThisSeasonAndTheOneBeforeAndReadsFromTheFirstCreditTagged() = blocking {
        val s = seasons("season-window")
        val (first, rows) = read(s.dao)
        assertEquals("the one before this", s.prev, first)
        assertEquals(setOf(s.cur, s.prev), rows.map { it.season }.toSet())
        // The tag's day is before the window's first day: the reading starts there, never later.
        val windowStart = SeasonBook.seasonStart(first)
        val tags = s.dao.seasonTagStarts(windowStart)
        assertEquals("one tagged credit that began before the window", listOf(s.cur.key), tags.map { it.season })
        assertEquals(windowStart - 20 * day, SeasonBook.readFrom(first, tags))
        // Zubair's credit is in cur's figures, so the page counts him there and not in prev.
        assertEquals(setOf(s.cur), rows.filter { it.partyId == s.zubair }.map { it.season }.toSet())
        assertFalse("no credit of a supplier, a binned customer or a deleted entry", rows.any { it.given in listOf(9_999.0, 8_888.0, 777.0) })
    }

    /** F64: the season's figures, by hand: customers, what went out, what is back, what is still out, who finished and how long after the harvest. */
    @Test
    fun theSeasonCardsAreTheBookWorkedOutByHand() = blocking {
        val s = seasons("season-cards")
        val (_, rows) = read(s.dao)
        val summaries = SeasonBook.summaries(rows)
        assertEquals("newest first", listOf(s.cur, s.prev), summaries.map { it.season })
        val cur = summaries[0]
        assertEquals(4, cur.customers)
        assertEquals("4,000.00 + 3,000.00 + 1,500.00 + Qasim's 900.00", 9_400.0, dec("4000", "3000", "1500", "900"), 0.0)
        assertEquals(9_400.0, cur.given, 0.0001)
        assertEquals("the payments went to older credit", 0.0, cur.cleared, 0.0001)
        assertEquals(9_400.0, cur.outstanding, 0.0001)
        assertEquals(0, cur.clearedCustomers)
        assertNull("no one cleared: no median", cur.medianDaysAfterHarvest)
        val prev = summaries[1]
        assertEquals(2, prev.customers)
        assertEquals("10,000.50 + 2,500.75", 12_501.25, dec("10000.50", "2500.75"), 0.0)
        assertEquals(12_501.25, prev.given, 0.0001)
        assertEquals("6,000.25 + 2,500.75", 8_501.0, dec("6000.25", "2500.75"), 0.0)
        assertEquals(8_501.0, prev.cleared, 0.0001)
        assertEquals(4_000.25, prev.outstanding, 0.0001)
        assertEquals("Bilal only", 1, prev.clearedCustomers)
        assertEquals("one cleared customer: his own days from the harvest's end", daysFromHarvestEnd(s.prev, s.paidAt), prev.medianDaysAfterHarvest!!)
        // The loan is owed but is no season's credit: Rashid's cur credit is 1,500.00 and none of it was paid.
        val rashid = rows.single { it.partyId == s.rashid }
        assertEquals(1_500.0, rashid.given, 0.0)
        assertEquals(0.0, rashid.cleared, 0.0)
        // The customer's own balance is what he owes in all: the loan, the credit less the payment.
        assertEquals("5,000.00 + 1,500.00 - 500.00", 6_000.0, s.dao.partiesWithBalanceOnce().first { it.id == s.rashid }.balance, 0.0001)
    }

    /** F122: who still owes for a season, biggest first, as the page's list opens it. */
    @Test
    fun theOwingListIsTheCustomersWithSomethingLeftBiggestFirst() = blocking {
        val s = seasons("season-owing")
        val (_, rows) = read(s.dao)
        fun owing(season: SeasonBook.Season) = rows.filter { it.season == season && Money.isPositive(it.outstanding) }.sortedByDescending { it.outstanding }
        assertEquals("cur: Hamid 4,000.00, Zubair 3,000.00, Rashid 1,500.00, Qasim 900.00", listOf(s.hamid, s.zubair, s.rashid, s.qasim), owing(s.cur).map { it.partyId })
        assertEquals(listOf(4_000.0, 3_000.0, 1_500.0, 900.0), owing(s.cur).map { it.outstanding })
        assertEquals("prev: Hamid's 4,000.25; Bilal paid in full and is not listed", listOf(s.hamid), owing(s.prev).map { it.partyId })
        assertEquals(4_000.25, owing(s.prev).single().outstanding, 0.0001)
        assertEquals("the list adds up to the card's outstanding", 9_400.0, dec(*owing(s.cur).map { it.outstanding.toString() }.toTypedArray()), 0.0001)
    }

    /** The assistant tells the season the OWNER wrote on an entry (never one worked out from the date), and only where the shop keeps seasons. */
    @Test
    fun theAssistantTellsTheSeasonAnEntryWasTaggedToOnlyInAShopThatKeepsSeasons() = blocking {
        val s = seasons("season-entry")
        val seasonShop = object : AnswerEnv by env() {
            override fun seasons(): Boolean = true
            override fun seasonName(season: SeasonBook.Season): String = "Season " + season.key
        }
        suspend fun lastEntry(env: AnswerEnv, id: Long): AnswerCard =
            AnswerBook.answer(env, s.dao, Hudhud.Ask.Person(listOf(id), Hudhud.Facet.LAST_ENTRY), s.dao.partiesWithBalanceOnce())
        fun text(card: AnswerCard) = card.lines.joinToString(" | ").filter { Character.getType(it) != Character.FORMAT.toInt() }

        assertTrue("Zubair's credit was tagged to cur: told", text(lastEntry(seasonShop, s.zubair)).contains("Season " + s.cur.key))
        assertFalse("Qasim's credit has no tag: the date is never turned into a season", text(lastEntry(seasonShop, s.qasim)).contains("Season "))
        assertFalse("a payment is no credit: no season on it", text(lastEntry(seasonShop, s.hamid)).contains("Season "))
        assertFalse("a shop that does not keep seasons is never told one", text(lastEntry(env(), s.zubair)).contains("Season"))
        // The line is no private figure: a cashier is told it as the customer's page shows it.
        Access.signIn(Staff(id = 87, name = "Guest cashier", monthlySalary = 1.0, role = Role.CASHIER))
        assertTrue(text(lastEntry(seasonShop, s.zubair)).contains("Season " + s.cur.key))
        Access.signOut()
    }
}
