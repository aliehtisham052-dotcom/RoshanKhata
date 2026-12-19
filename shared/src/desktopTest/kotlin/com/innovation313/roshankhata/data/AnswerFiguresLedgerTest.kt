// Plan item 5B, batch B9, domain A (the core ledger): F05 (a running balance through one entry), F06 (a binned account's worth), F21 (khata cash),
// F29 (dues by age), F30 (who owes), F39/F41 (the Radar's named card and its likely days, through the card), F126 (a customer's account: his
// entries, first entry, last payment), F127 (his credit limit: used and room). NOT RUN where it was written (Room needs Gradle): CI's
// :shared:desktopTest is its first run.
//
// Every expected figure was worked out by a python replay, never by hand and never read from the code under test: each SQL the DAO runs
// (balanceThrough, binnedPartyBalance, binnedPartyEntryCount, khataCashBetween) was replayed in sqlite3 against the schema with this file's exact
// rows, and the aging pieces were worked in python from the rule (a payment clears the oldest first, so what is owed is the newest of what
// was given). Invented names and sums only. The clock is the real day (the base class), so only offsets from it are used.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.flow.first

class AnswerFiguresLedgerTest : AnswerFigureBase() {

    private suspend fun cashEntry(
        dao: KhataDao, who: Long, amount: Double, given: Boolean, at: Long, method: String? = PaymentMethod.CASH, kind: String = EntryKind.NORMAL
    ): Long = dao.insertEntryWithItems(
        LedgerEntry(partyId = who, amount = amount, isGiven = given, entryNumber = "", timestamp = at, paymentMethod = method, entryKind = kind), emptyList()
    )

    // ------------------------------------------------------------------------------------------------ F05

    /**
     * Ali Raza: gave 1,000.10 (40 days ago), got 400.05 and gave 250.00 on the same moment 10 days ago, gave 99.99 three days ago, and an entry of
     * 5,000.00 five days ago that is binned. The balance through each entry counts the live entries up to it, the earlier id first when the moments
     * are equal: 1,000.10, 600.05, 850.05 and 950.04, and 850.05 through the binned one (it is not counted, and what came before it is).
     */
    @Test
    fun aRunningBalanceIsTheLiveEntriesUpToAndIncludingThatOneInTheOrderTheyWereWritten() = blocking {
        val dao = book("ledger-running")
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001"))
        val e1 = entry(dao, ali, 1_000.10, true, now - 40 * day)
        val e2 = entry(dao, ali, 400.05, false, now - 10 * day)
        val e3 = entry(dao, ali, 250.00, true, now - 10 * day)
        val e4 = entry(dao, ali, 99.99, true, now - 3 * day)
        val binned = entry(dao, ali, 5_000.0, true, now - 5 * day)
        dao.softDeleteEntry(binned, now)
        suspend fun through(id: Long, at: Long) = dao.balanceThrough(ali, at, id)
        assertEquals(1_000.10, through(e1, now - 40 * day), 0.0001)
        assertEquals(600.05, through(e2, now - 10 * day), 0.0001)
        assertEquals("the same moment: the later entry adds its own", 850.05, through(e3, now - 10 * day), 0.0001)
        assertEquals(950.04, through(e4, now - 3 * day), 0.0001)
        assertEquals("through a binned entry: what came before it", 850.05, through(binned, now - 5 * day), 0.0001)
        assertEquals("the newest entry's running balance is the account's balance (F04)", dao.liveBalance(ali), through(e4, now - 3 * day), 0.0001)
        // The card of his account says the same balance.
        val card = ask(dao, Hudhud.Ask.Parties(listOf(ali)))
        assertEquals(950.04, num(card.figure), 0.0001)
    }

    // ------------------------------------------------------------------------------------------------ F06

    /**
     * Gone Trader went to the bin with two live entries (gave 1,000.50, got 300.25) and one entry binned on its own five days before (gave 400.00).
     * The bin's worth is what a restore gives back, 700.25 over 2 entries, and the account after the restore holds exactly that.
     */
    @Test
    fun aBinnedAccountsWorthIsWhatARestoreGivesBack() = blocking {
        val dao = book("ledger-bin")
        val gone = dao.insertParty(party("Gone Trader", "0300 0000005"))
        entry(dao, gone, 1_000.50, true, now - 30 * day)
        entry(dao, gone, 300.25, false, now - 20 * day)
        val earlier = entry(dao, gone, 400.00, true, now - 15 * day)
        dao.softDeleteEntry(earlier, now - 5 * day)
        dao.softDeleteEntriesOfParty(gone, now)
        dao.softDeleteParty(gone, now)
        assertEquals(700.25, dao.binnedPartyBalance(gone), 0.0001)
        assertEquals(2, dao.binnedPartyEntryCount(gone))
        dao.restoreParty(gone)
        dao.restoreEntriesOfParty(gone, now)
        assertEquals("after the restore the account holds what the bin said", 700.25, dao.liveBalance(gone), 0.0001)
    }

    // ------------------------------------------------------------------------------------------------ F21

    /**
     * The khata cash of today: money marked Cash on a customer's entry (a supplier's "I got" is goods on credit, not cash, unless it was written as
     * Money), over [from, to): the first moment is in, the last is out; a binned account, a binned entry, a bank entry and an unmarked entry are out.
     * Money IN today by the replay: 700.50 + 150.25 + 120.00 = 970.75 (Bilal's cash, Shazia's cash at the first moment, a supplier's cash handed back as
     * Money); money OUT: 90.00 + 40.00 = 130.00.
     */
    @Test
    fun khataCashIsTheEntriesMarkedCashOfTheSpanAndASupplierGoodsOnCreditIsNone() = blocking {
        val dao = book("ledger-khata-cash")
        val bilal = dao.insertParty(party("Bilal Khan", "0300 0000002"))
        val shazia = dao.insertParty(party("Shazia Bibi", "0300 0000003"))
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000004", customer = false))
        val gone = dao.insertParty(party("Gone Cash", "0300 0000006", binned = true))
        cashEntry(dao, bilal, 700.50, false, now)
        cashEntry(dao, bilal, 300.00, false, now, method = PaymentMethod.BANK)
        cashEntry(dao, bilal, 200.00, false, now, method = null)
        cashEntry(dao, shazia, 150.25, false, dayStart)
        cashEntry(dao, shazia, 80.00, false, dayEnd)
        cashEntry(dao, nasir, 1_000.0, false, now)
        cashEntry(dao, nasir, 120.00, false, now, kind = EntryKind.MONEY)
        cashEntry(dao, bilal, 90.00, true, now)
        cashEntry(dao, nasir, 40.00, true, now)
        cashEntry(dao, gone, 55.00, false, now)
        dao.softDeleteEntry(cashEntry(dao, bilal, 60.00, false, now), now)
        assertEquals("cash in", 970.75, dao.khataCashOver(false, dayStart, dayEnd), 0.0001)
        assertEquals("cash out", 130.00, dao.khataCashOver(true, dayStart, dayEnd), 0.0001)
    }

    // ------------------------------------------------------------------------------------------------ F30

    /** Who owes: a customer whose balance is a coin or more; a settled one, a sliver under half a coin, a supplier and a customer paid ahead are not. */
    @Test
    fun whoOwesIsTheCustomersWhoseBalanceIsAtLeastHalfACoin() = blocking {
        fun p(id: Long, balance: Double, customer: Boolean = true) = PartyWithBalance(id, "P$id", null, customer, null, balance)
        val parties = listOf(p(1, 1_100.05), p(2, 0.0), p(3, 0.004), p(4, 0.005), p(5, -150.0), p(6, 2_000.0, customer = false))
        assertEquals(listOf(1L, 4L), LedgerLines.owing(parties))
        // Through the book: the lines read are the owing customers' alone.
        val dao = book("ledger-owing")
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001"))
        val settled = dao.insertParty(party("Zero Stores", "0300 0000002"))
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000003", customer = false))
        entry(dao, ali, 1_100.05, true, now - day)
        entry(dao, settled, 300.0, true, now - 2 * day); entry(dao, settled, 300.0, false, now - day)
        entry(dao, nasir, 1_000.0, false, now - day)
        val live = dao.partiesWithBalanceOnce()
        assertEquals(listOf(ali), LedgerLines.owing(live))
        assertEquals(listOf(ali), LedgerLines.owingOf(dao, live).map { it.partyId }.distinct())
    }

    // ------------------------------------------------------------------------------------------------ F29

    /**
     * Dues by age: what is still owed is the newest of what was given (a payment clears the oldest first). Python's replay of the rule: Ali owes
     * 2,300.00 (500.00 is 10 days old, 1,800.00 of the 2,000.00 is 45 days old), Shazia 350.00 (100.00 at 2 days, 250.00 at 95 days), Zubair 1,000.00
     * (400.00 at exactly 30 days is in the first bucket, 600.00 at 31 days in the second); the shop owes Nasir 3,500.00 (1,000.00 at 35 days, 2,500.00 at
     * 70 days). The first bucket ends on day 30, the next on 60, the next on 90.
     */
    @Test
    fun duesByAgeLayTheBalanceOverTheNewestGivenAndKeepTheBucketEdges() = blocking {
        val dao = book("ledger-aging")
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001"))
        val shazia = dao.insertParty(party("Shazia Bibi", "0300 0000002"))
        val zubair = dao.insertParty(party("Zubair Khan", "0300 0000003"))
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000004", customer = false))
        entry(dao, ali, 1_000.0, true, now - 100 * day); entry(dao, ali, 2_000.0, true, now - 45 * day)
        entry(dao, ali, 500.0, true, now - 10 * day); entry(dao, ali, 1_200.0, false, now - 5 * day)
        entry(dao, shazia, 300.0, true, now - 95 * day); entry(dao, shazia, 100.0, true, now - 2 * day); entry(dao, shazia, 50.0, false, now - day)
        entry(dao, zubair, 400.0, true, now - 30 * day); entry(dao, zubair, 600.0, true, now - 31 * day)
        entry(dao, nasir, 5_000.0, false, now - 70 * day); entry(dao, nasir, 1_000.0, false, now - 35 * day); entry(dao, nasir, 2_500.0, true, now - 20 * day)

        val report = Aging.compute(dao, now)
        val rows = report.receivable.associateBy { it.partyId }
        assertEquals(listOf(2_300.0, 350.0, 1_000.0), listOf(ali, shazia, zubair).map { rows.getValue(it).balance })
        assertEquals(listOf(500.0, 1_800.0, 0.0, 0.0), rows.getValue(ali).buckets)
        assertEquals(listOf(100.0, 0.0, 0.0, 250.0), rows.getValue(shazia).buckets)
        assertEquals("30 days is in the first bucket, 31 in the second", listOf(400.0, 600.0, 0.0, 0.0), rows.getValue(zubair).buckets)
        assertEquals(now - 45 * day, rows.getValue(ali).oldest)
        assertEquals("the over-90 first, then the larger balance", listOf(shazia, ali, zubair), report.receivable.map { it.partyId })
        assertEquals(listOf(1_000.0, 2_400.0, 0.0, 250.0), report.receivableTotals)
        val owed = report.payable.single()
        assertEquals(nasir, owed.partyId)
        assertEquals(3_500.0, owed.balance, 0.0)
        assertEquals("a supplier's is laid over what the shop got", listOf(0.0, 1_000.0, 2_500.0, 0.0), owed.buckets)
        assertEquals(listOf(0.0, 1_000.0, 2_500.0, 0.0), report.payableTotals)
        for (r in report.receivable + report.payable) assertEquals("the buckets add up to the balance", r.balance, r.buckets.sum(), 0.0001)
    }

    // ------------------------------------------------------------------------------------------------ F39 and F41 through the card

    /**
     * Hamid Raza paid back three credits of 1,000.00 in 30 days each (payment days 120, 85 and 50 days ago: 35 days apart), and has owed 500.00 since 9
     * days: his usual gap is 35, he has waited 9, so his next payment is likely from 18 days to 34 days from today. The card says that window; the
     * Radar's reading says typical 30 days, oldest open 9 days. (Python's replay of the rule: typical 30, window 18 to 34.)
     */
    @Test
    fun theRadarCardNamesTheLikelyWindowOfHisUsualGap() = blocking {
        val dao = book("ledger-radar")
        val hamid = dao.insertParty(party("Hamid Raza", "0300 0000001"))
        fun at(daysAgo: Int) = dayStart - daysAgo * day + 10 * hour
        entry(dao, hamid, 1_000.0, true, at(150)); entry(dao, hamid, 1_000.0, false, at(120))
        entry(dao, hamid, 1_000.0, true, at(115)); entry(dao, hamid, 1_000.0, false, at(85))
        entry(dao, hamid, 1_000.0, true, at(80)); entry(dao, hamid, 1_000.0, false, at(50))
        entry(dao, hamid, 500.0, true, at(9))
        val reading = PaymentRadar.read(LedgerLines.of(dao, listOf(hamid)), now, null)
        assertEquals(3, reading.repaid); assertEquals(30, reading.typicalDays); assertEquals(9, reading.oldestOpenDays)
        assertEquals(500.0, reading.balance, 0.0001)
        val card = ask(dao, Hudhud.Ask.WhenPays(listOf(hamid)))
        val expected = env().getString(W.hudhud_andaza_pay, DateWords.format("d MMM", dayStart + 18 * day), DateWords.format("d MMM", dayStart + 34 * day))
        assertEquals("the likely window, said as an estimate (BC-1483, Track E)", expected, card.lines.first())
    }

    // ------------------------------------------------------------------------------------------------ F126

    /**
     * A customer's account as his page counts it: Ali Raza has 4 live entries, 3 given (1,350.09 together) and 1 got (400.05), his first entry
     * 40 days ago, his last payment 400.05, his last entry 99.99 given. The card's counts and sums are the ones the page's own list adds up to.
     */
    @Test
    fun aCustomersEntriesAndLastPaymentAreWhatHisPageListsAndAddsUp() = blocking {
        val dao = book("ledger-account")
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001"))
        entry(dao, ali, 1_000.10, true, now - 40 * day)
        entry(dao, ali, 400.05, false, now - 10 * day)
        entry(dao, ali, 250.00, true, now - 9 * day)
        entry(dao, ali, 99.99, true, now - 3 * day)
        dao.softDeleteEntry(entry(dao, ali, 5_000.0, true, now - 5 * day), now)

        val page = dao.observeEntriesWithItems(ali).first().map { it.entry }
        val card = ask(dao, Hudhud.Ask.Person(listOf(ali), Hudhud.Facet.ENTRIES))
        assertEquals("the count of the page's list", page.size.toDouble(), num(card.figure), 0.0)
        assertEquals(4.0, num(card.figure), 0.0)
        assertEquals("gave: how many, and the sum", listOf(3.0, 1_350.09), lineNums(card, 1))
        assertEquals("got: how many, and the sum", listOf(1.0, 400.05), lineNums(card, 2))
        assertEquals(page.filter { it.isGiven }.sumOf { it.amount }, lineNums(card, 1)[1], 0.0051)

        val last = ask(dao, Hudhud.Ask.Person(listOf(ali), Hudhud.Facet.LAST_PAYMENT))
        assertEquals("his last payment is the newest 'I got'", 400.05, num(last.figure), 0.0)
        val lastEntry = ask(dao, Hudhud.Ask.Person(listOf(ali), Hudhud.Facet.LAST_ENTRY))
        assertEquals("his last entry is the newest of all", 99.99, num(lastEntry.figure), 0.0)
        assertTrue(lastEntry.lines.first().contains(env().getString(W.i_gave)))

        val nobody = dao.insertParty(party("Fresh Face", "0300 0000009"))
        assertNull("no entry, no payment", ask(dao, Hudhud.Ask.Person(listOf(nobody), Hudhud.Facet.LAST_PAYMENT)).figure)

        // A supplier's sums are what the shop owes or paid: told to the owner and a manager, to a cashier the counts only (BC-864).
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000008", customer = false))
        entry(dao, nasir, 7_500.25, true, now - 4 * day)
        entry(dao, nasir, 2_000.00, false, now - 2 * day)
        val owner = ask(dao, Hudhud.Ask.Person(listOf(nasir), Hudhud.Facet.ENTRIES))
        assertEquals(listOf(1.0, 7_500.25), lineNums(owner, 1))
        Access.signIn(Staff(id = 94, name = "Guest Cashier", monthlySalary = 1.0, role = Role.CASHIER))
        try {
            val told = ask(dao, Hudhud.Ask.Person(listOf(nasir), Hudhud.Facet.ENTRIES))
            assertEquals("the counts stay", 2.0, num(told.figure), 0.0)
            assertEquals(listOf(1.0), lineNums(told, 1))
            assertEquals(listOf(1.0), lineNums(told, 2))
            assertFalse("no sum on a supplier's card for a cashier: ${told.lines}", told.lines.any { it.contains("7,500") || it.contains("2,000") })
            assertEquals("a customer's own sums are his page's, shown", listOf(3.0, 1_350.09), lineNums(ask(dao, Hudhud.Ask.Person(listOf(ali), Hudhud.Facet.ENTRIES)), 1))
        } finally {
            Access.signOut()
        }
    }

    // ------------------------------------------------------------------------------------------------ F127

    /**
     * A credit limit: Ali Raza owes 950.04 against a limit of 2,000.00, so 1,049.96 of room (python: 2,000.00 - 950.04). Bilal Khan owes 700.50 against
     * 500.00: no room, over by 200.50. A customer with no limit has no room figure.
     */
    @Test
    fun theCreditRoomIsTheLimitLessTheBalanceAndOverTheLimitIsSaidWithTheExcess() = blocking {
        val dao = book("ledger-limit")
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001").copy(creditLimit = 2_000.00))
        val bilal = dao.insertParty(party("Bilal Khan", "0300 0000002").copy(creditLimit = 500.00))
        val free = dao.insertParty(party("No Limit Stores", "0300 0000003"))
        entry(dao, ali, 1_000.10, true, now - 40 * day); entry(dao, ali, 400.05, false, now - 10 * day)
        entry(dao, ali, 250.00, true, now - 9 * day); entry(dao, ali, 99.99, true, now - 3 * day)
        entry(dao, bilal, 3_200.50, true, now - 20 * day); entry(dao, bilal, 2_500.00, false, now - 2 * day)
        entry(dao, free, 100.0, true, now - day)

        val aliRoom = ask(dao, Hudhud.Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(ali)))
        assertEquals(1_049.96, num(aliRoom.figure), 0.0)
        assertEquals("the limit, then the room", 2_000.0, lineNum(aliRoom, 0), 0.0)
        val bilalRoom = ask(dao, Hudhud.Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(bilal)))
        assertEquals("over the limit there is no room", 0.0, num(bilalRoom.figure), 0.0)
        assertEquals("over by 200.50", 200.50, nums(bilalRoom.lines[1]).single(), 0.0)
        assertNull(ask(dao, Hudhud.Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(free))).figure)
        // At exactly the limit there is no room and no excess: the card is calm (D28, decided 16 Dec 2026: at the limit is not over; the party
        // list's badge says "at the limit" by the same rule, CreditLimit.state).
        val noor = dao.insertParty(party("Noor Bibi", "0300 0000004").copy(creditLimit = 600.00))
        entry(dao, noor, 600.00, true, now - day)
        val atLimit = ask(dao, Hudhud.Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(noor)))
        assertEquals(0.0, num(atLimit.figure), 0.0)
        assertEquals(AnswerCard.Mood.CALM, atLimit.mood)
        assertEquals(AnswerCard.Mood.CARE, bilalRoom.mood)
        // His own card says the limit and the balance too.
        val limitCard = ask(dao, Hudhud.Ask.Person(listOf(ali), Hudhud.Facet.LIMIT))
        assertEquals(2_000.0, num(limitCard.figure), 0.0)
    }

    /**
     * BC-1370 (fixed 16 Dec 2026, batch F3; found in batch B9): the account card's "Limit used" was the unrounded quotient, printed with every digit
     * the division has. Invented: Ali owes 1,100.05 against a limit of 3,000.00; 1,100.05 / 3,000.00 x 100 is 36.66833333333333 and the card said
     * "Limit used: 36.66833333333333%". The rule chosen is two decimals, half up, worked in decimals ([CreditLimit.usedPercent]), not the whole
     * percent of Insights: the line sits beside the limit and its "at" and "over" (D28), and a whole percent says 100% for every balance from
     * 2,985.00 to 3,014.99 of a 3,000.00 limit, 15.00 of room or 14.99 over alike. Python (decimals, half up): 36.67; Hamid owes 2,999.85 of
     * 3,000.00 (99.995 would print 100.00: the card says 99.99, he is under), Noor 600.00 of 600.00 says 100%, Bilal 500.01 of 500.00 100.01%
     * (100.002 would print 100.00: he is over), a customer who is owed money 0%.
     */
    @Test
    fun theLimitUsedPercentIsTwoDecimalsHalfUpAndNeverContradictsTheLimit() = blocking {
        val dao = book("ledger-limit-percent")
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001").copy(creditLimit = 3_000.00))
        entry(dao, ali, 1_100.05, true, now - day)
        val hamid = dao.insertParty(party("Hamid Bakers", "0300 0000002").copy(creditLimit = 3_000.00))
        entry(dao, hamid, 2_999.85, true, now - day)
        val noor = dao.insertParty(party("Noor Bibi", "0300 0000003").copy(creditLimit = 600.00))
        entry(dao, noor, 600.00, true, now - day)
        val bilal = dao.insertParty(party("Bilal Khan", "0300 0000004").copy(creditLimit = 500.00))
        entry(dao, bilal, 500.01, true, now - day)
        val zubair = dao.insertParty(party("Zubair Mart", "0300 0000005").copy(creditLimit = 800.00))
        entry(dao, zubair, 45.50, false, now - day)
        suspend fun used(id: Long) = ask(dao, Hudhud.Ask.Person(listOf(id), Hudhud.Facet.LIMIT)).lines.last().substringAfterLast(": ")
        assertEquals("36.67%", used(ali))
        assertEquals("just under the limit is under it", "99.99%", used(hamid))
        assertEquals("at the limit", "100%", used(noor))
        assertEquals("just over the limit is over it", "100.01%", used(bilal))
        assertEquals("owed money uses none of it", "0%", used(zubair))
        // D28: at the limit the account card is calm, over it is care; the room card says the same.
        assertEquals(AnswerCard.Mood.CALM, ask(dao, Hudhud.Ask.Person(listOf(noor), Hudhud.Facet.LIMIT)).mood)
        assertEquals(AnswerCard.Mood.CARE, ask(dao, Hudhud.Ask.Person(listOf(bilal), Hudhud.Facet.LIMIT)).mood)
        assertEquals(AnswerCard.Mood.CARE, ask(dao, Hudhud.Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(bilal))).mood)
        assertEquals("over by 0.01", 0.01, nums(ask(dao, Hudhud.Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(bilal))).lines[1]).single(), 0.0)
        assertEquals(CreditLimit.State.AT, CreditLimit.state(600.00, 600.00))
        assertEquals(CreditLimit.State.OVER, CreditLimit.state(500.01, 500.00))
    }
}
