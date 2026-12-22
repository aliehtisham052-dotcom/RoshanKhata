// Plan item 5B, domain A (customer/supplier party): F01-F03 (to get, to give, net), F04 (one party's balance), F18 (money received),
// F65 (concentration). NOT RUN where it was written (Room needs Gradle): CI's :shared:desktopTest is its first run; a failure names the
// card, so read the answer code (AnswerBook.figure / named, AnswerFacts.collected, AnswerAdvisor.concentration) before blaming the test.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Every figure is worked out in the test from the rows the test wrote, never read from the code under test. The ledger (all amounts
 * invented):
 *  - Ali Raza: gave 1,000.10, a Qarz-e-Hasna loan of 500 (it IS in the balance), got 400.05, and a gave of 9,999 that is binned.
 *    He owes 1,100.05.
 *  - Sana Bibi (two customers of that name, phones ...11 and ...12): the first gave 200 and has an OPENING balance of 25 (it IS in the
 *    balance), got 50 -> 175; the second gave 75.50 -> 75.50. Two men, one name: each keeps his own figure.
 *  - Zero Stores: gave 300, got 300 -> settled. Ahead Mart: gave 100, got 250 -> the shop owes 150 (a customer paid ahead).
 *  - Gone Trader: in the recycle bin, with a live row of 5,000 that no total may count.
 *  - Nasir Agro (supplier): a credit bill, "I got" 1,000 -> the shop owes 1,000. Karim Feeds (supplier): the shop paid 40 ahead.
 */
class AnswerFiguresPartyTest : AnswerFigureBase() {

    private class Ids(val ali: Long, val sana1: Long, val sana2: Long, val zero: Long, val ahead: Long, val nasir: Long, val karim: Long)

    private suspend fun seed(dao: KhataDao): Ids {
        val ali = dao.insertParty(party("Ali Raza", "0300 0000001"))
        val sana1 = dao.insertParty(party("Sana Bibi", "0300 0000001"))
        val sana2 = dao.insertParty(party("Sana Bibi", "0300 0000002"))
        val zero = dao.insertParty(party("Zero Stores", "0300 0000003"))
        val ahead = dao.insertParty(party("Ahead Mart", "0300 0000004"))
        val gone = dao.insertParty(party("Gone Trader", "0300 0000005", binned = true))
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000006", customer = false))
        val karim = dao.insertParty(party("Karim Feeds", "0300 0000007", customer = false))

        entry(dao, ali, 1000.10, true, now - 40 * day)
        entry(dao, ali, 500.0, true, now - 30 * day, loan = true)
        entry(dao, ali, 400.05, false, now - 10 * day)
        val binnedEntry = entry(dao, ali, 9_999.0, true, now - 5 * day)
        dao.softDeleteEntry(binnedEntry, now)

        entry(dao, sana1, 200.0, true, now - 20 * day)
        entry(dao, sana1, 25.0, true, now - 60 * day, kind = EntryKind.OPENING)
        entry(dao, sana1, 50.0, false, now - 3 * day)
        entry(dao, sana2, 75.50, true, now - 2 * day)

        entry(dao, zero, 300.0, true, now - 9 * day)
        entry(dao, zero, 300.0, false, now - 8 * day)
        entry(dao, ahead, 100.0, true, now - 9 * day)
        entry(dao, ahead, 250.0, false, now - 8 * day)

        entry(dao, gone, 5_000.0, true, now - 7 * day)
        entry(dao, nasir, 1_000.0, false, now - 6 * day)
        entry(dao, karim, 40.0, true, now - 6 * day)
        return Ids(ali, sana1, sana2, zero, ahead, nasir, karim)
    }

    // The balances the story comes to, by hand: "I gave" counts up, "I got" counts down, every kind of entry counts.
    private val aliOwes = dec("1000.10", "500", "-400.05")   // 1,100.05
    private val sana1Owes = dec("200", "25", "-50")          // 175.00
    private val sana2Owes = dec("75.50")                     // 75.50

    /** F02, F03 and F01: what the shop will get, what it will give, and the net the Home hero shows. */
    @Test
    fun toGetToGiveAndTheNetAreTheSumsOfTheLiveBalances() = blocking {
        val dao = book("party-totals")
        val ids = seed(dao)
        val parties = dao.partiesWithBalanceOnce()
        assertEquals("the binned party is in no list", 7, parties.size)
        assertTrue(parties.none { it.name == "Gone Trader" })

        val toGet = dec("1100.05", "175", "75.50", "40")     // the three customers, and Karim's 40 paid ahead (suppliers are netted in)
        val toGive = dec("150", "1000")                      // Ahead Mart's 150 and Nasir's 1,000
        val getCard = ask(dao, Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET))
        val giveCard = ask(dao, Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GIVE))
        assertEquals("F02 to get", toGet, num(getCard.figure), 0.0001)
        assertEquals("F03 to give", toGive, num(giveCard.figure), 0.0001)

        // F01: the Home hero reads the live list (observePartiesWithBalance) and nets the two sides.
        val home = dao.observePartiesWithBalance().first()
        assertEquals("F01 net", dec("1390.55", "-1150"), PartyTotals.of(home.map { it.balance }).net, 0.0001)
        assertEquals("F01 is the two cards' difference", num(getCard.figure) - num(giveCard.figure), PartyTotals.of(home.map { it.balance }).net, 0.0001)
        assertEquals(ids.ali, parties.first { it.name == "Ali Raza" }.id)
    }

    /** A book with nobody in it has no record to sum: said in words, never "Rs 0" (Marhala 6, BC-375). */
    @Test
    fun anEmptyBookGivesNoFigureForToGetOrToGive() = blocking {
        val dao = book("party-empty")
        for (kind in listOf(VoiceQuestion.Kind.TO_GET, VoiceQuestion.Kind.TO_GIVE)) {
            val card = ask(dao, Hudhud.Ask.Figure(kind))
            assertNull("$kind: no figure", card.figure)
            assertTrue("$kind: it says so in words", card.lines.isNotEmpty())
        }
    }

    /** F04: one party's balance, by the DAO's own SUM and by the card of a man asked by name; two of one name are asked which. */
    @Test
    fun aPartysBalanceIsHisOwnEvenWhenTwoShareAName() = blocking {
        val dao = book("party-balance")
        val ids = seed(dao)
        val expected = mapOf(ids.ali to aliOwes, ids.sana1 to sana1Owes, ids.sana2 to sana2Owes, ids.zero to 0.0,
            ids.ahead to -150.0, ids.nasir to -1000.0, ids.karim to 40.0)
        for ((id, owes) in expected) assertEquals("liveBalance of $id", owes, dao.liveBalance(id), 0.0001)

        val env = env()
        val first = ask(dao, Hudhud.Ask.Parties(listOf(ids.sana1)))
        assertEquals("the first Sana alone", sana1Owes, num(first.figure), 0.0001)
        assertEquals(env.getString(W.hudhud_side_get), first.lines.first())
        val second = ask(dao, Hudhud.Ask.Parties(listOf(ids.sana2)))
        assertEquals("the second Sana alone", sana2Owes, num(second.figure), 0.0001)

        val ahead = ask(dao, Hudhud.Ask.Parties(listOf(ids.ahead)))
        assertEquals("a customer paid ahead: the amount without a sign, the side in words", 150.0, num(ahead.figure), 0.0001)
        assertEquals(env.getString(W.hudhud_side_give), ahead.lines.first())

        val settled = ask(dao, Hudhud.Ask.Parties(listOf(ids.zero)))
        assertEquals(0.0, num(settled.figure), 0.0001)
        assertEquals(env.getString(W.settled), settled.lines.first())

        val both = ask(dao, Hudhud.Ask.Parties(listOf(ids.sana1, ids.sana2)))
        assertTrue("two of one name: a choice, never one man's balance", both.choice)
        assertNull(both.figure)
        assertEquals(setOf(ids.sana1, ids.sana2), both.rows.map { it.partyId }.toSet())
    }

    /** F65: the largest party's share of all that is owed to the shop (balances above nought), and the three who owe most, each as he owes. */
    @Test
    fun theConcentrationIsTheLargestShareOfWhatIsOwed() = blocking {
        val dao = book("party-concentration")
        val ids = seed(dao)
        val owedTotal = BigDecimal("1100.05").add(BigDecimal("175")).add(BigDecimal("75.50")).add(BigDecimal("40"))   // 1,390.55
        val share = BigDecimal("1100.05").multiply(BigDecimal(100)).divide(owedTotal, MathContext(16, RoundingMode.HALF_UP))
            .setScale(2, RoundingMode.HALF_UP).toDouble()
        val card = ask(dao, Hudhud.Ask.Advise(Hudhud.AdviseOf.CONCENTRATION))
        assertEquals("the share", share, num(card.figure), 0.0051)
        assertEquals("the total owed", owedTotal.toDouble(), lineNum(card, 1), 0.0001)
        assertEquals("the three who owe most, by name and by their own balances",
            listOf(ids.ali, ids.sana1, ids.sana2), card.rows.map { it.partyId })
        assertEquals(listOf(aliOwes, sana1Owes, sana2Owes), card.rows.map { num(it.figure) })
        assertNotNull(card.rows.first().sub)
    }

    // ------------------------------------------------------------------------------------------------ F18, money received

    private class Rec(val at: Long, val amount: Double, val walkIn: Boolean)

    /**
     * F18: what came in from customers over a span: their "I got" entries that are money (not a goods return, not an opening balance,
     * not a supplier's, not binned) and the counter's walk-in income (cashbook category "Sale", not binned, not an expense, not another
     * category). The first moment of the span is in, the last is out; a zero is in the sum and changes nothing. The paise are summed, then
     * rounded once.
     */
    @Test
    fun theMoneyReceivedCountsExactlyTheMoneyRowsOfTheSpan() = blocking {
        val dao = book("party-received")
        val bashir = dao.insertParty(party("Bashir Ahmad", "0300 0000001"))
        val twin1 = dao.insertParty(party("Raza Khan", "0300 0000002"))
        val twin2 = dao.insertParty(party("Raza Khan", "0300 0000003"))
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000004", customer = false))
        val counted = ArrayList<Rec>()
        suspend fun money(who: Long, amount: Double, at: Long) { entry(dao, who, amount, false, at); counted += Rec(at, amount, false) }

        money(bashir, 100.10, dayStart)                   // the first moment of today: in today
        money(bashir, 20.20, dayStart - 1)                // the last millisecond of yesterday: not in today
        money(twin1, 30.30, dayEnd - 1)                   // the last millisecond of today: dated tonight, not yet in today so far
        money(twin2, 40.40, dayEnd)                       // the first moment of tomorrow: not in today
        money(twin1, 0.0, now)                            // a zero: counted, adds nothing
        money(bashir, 11.11, monthEdge(0))                // the first moment of the month
        money(bashir, 22.22, monthEdge(0) - 1)            // the last millisecond of last month
        money(bashir, 33.33, monthEdge(1) - 1)            // the last millisecond of the month
        money(bashir, 44.44, monthEdge(1))                // the first moment of next month
        // Not money from a customer:
        entry(dao, bashir, 500.0, false, now, items = listOf(line(null, "Urea", 1.0, "bag", 500.0)))    // a goods return
        entry(dao, nasir, 700.0, false, now)                                                              // a supplier's "I got"
        entry(dao, bashir, 60.0, false, now, kind = EntryKind.OPENING)                                    // an advance brought in from before
        dao.softDeleteEntry(entry(dao, bashir, 999.0, false, now), now)                                   // binned
        // The counter's walk-in income, and the cashbook rows that are not it:
        dao.insertCashEntry(CashEntry(amount = 250.05, isIncome = true, category = "Sale", timestamp = now))
        counted += Rec(now, 250.05, true)
        dao.insertCashEntry(CashEntry(amount = 77.0, isIncome = true, category = "Other", timestamp = now))
        dao.insertCashEntry(CashEntry(amount = 5.0, isIncome = false, category = "Sale", timestamp = now))
        dao.insertCashEntry(CashEntry(amount = 9.0, isIncome = true, category = "Sale", timestamp = now, isDeleted = true))

        fun expected(from: Long, to: Long, walk: Boolean?): Double =
            counted.filter { it.at >= from && it.at < to && (walk == null || it.walkIn == walk) }
                .fold(BigDecimal.ZERO) { s, r -> s.add(BigDecimal.valueOf(r.amount)) }.setScale(2, RoundingMode.HALF_UP).toDouble()

        // Today and this month are so far (MonthWindow; BC-1360/BC-1361 fixed 16 Dec 2026): money dated tonight or later this month
        // is in neither until its time comes.
        val today = ask(dao, Hudhud.Ask.Collected(VoiceQuestion.Window.TODAY))
        assertEquals(expected(dayStart, now + 1, null), num(today.figure), 0.0001)
        // The hand figures hold unless today is the first day of the month (then a month-edge row falls in today too).
        if (monthEdge(0) < dayStart && monthEdge(1) > dayEnd) {
            assertEquals("today so far by hand: 100.10 + 0 + 250.05", dec("100.10", "0", "250.05"), num(today.figure), 0.0001)
            assertEquals("from customers", 100.10, lineNum(today, 0), 0.0001)
            assertEquals("walk-in", 250.05, lineNum(today, 1), 0.0001)
        }

        val month = ask(dao, Hudhud.Ask.Collected(VoiceQuestion.Window.THIS_MONTH))
        assertEquals(expected(monthEdge(0), now + 1, null), num(month.figure), 0.0001)
        assertEquals(expected(monthEdge(0), now + 1, false), lineNum(month, 0), 0.0001)
        assertEquals(expected(monthEdge(0), now + 1, true), lineNum(month, 1), 0.0001)

        val yesterday = ask(dao, Hudhud.Ask.Collected(VoiceQuestion.Window.YESTERDAY))
        assertEquals(expected(dayStart - day, dayStart, null), num(yesterday.figure), 0.0001)
    }

    /** The paise: 0.1 + 0.2 style sums are rounded once, to the shop's coin, never shown as 0.30000000000000004. */
    @Test
    fun paiseAreSummedThenRoundedOnce() = blocking {
        val dao = book("party-paise")
        val who = dao.insertParty(party("Paisa Test", "0300 0000001"))
        entry(dao, who, 10.10, false, dayStart + hour)
        entry(dao, who, 20.20, false, dayStart + 2 * hour)
        entry(dao, who, 30.30, false, dayStart + 3 * hour)
        val card = ask(dao, Hudhud.Ask.Collected(VoiceQuestion.Window.TODAY))
        assertEquals(dec("10.10", "20.20", "30.30"), num(card.figure), 0.0001)   // 60.60
        assertEquals(60.60, lineNum(card, 0), 0.0001)
    }
}
