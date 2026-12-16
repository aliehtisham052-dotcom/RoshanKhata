// Plan item 5B, batch B9, domain A: F39 (the Payment Radar's reading of one customer), F40 (the shop's typical days), F41 (the likely payment
// days), F42 (a customer's own rhythm) and F63 (how many customers pay late). Plain Kotlin, no book, no Room, so it runs in the harness.
//
// The figures below were NOT worked out by hand and NOT read from the code under test: a separate python replay of the rules (credit paid back
// oldest first, the median of the gaps, the day of the month he keeps to) was run over these invented rows, and its numbers are written
// here. Names and sums are invented. Every day is counted in UTC from a fixed "now" (16 Dec 2026, 12:00), so the answers are the same on
// every machine.
package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class LedgerPaceFiguresTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val day = 24L * 60 * 60 * 1000
    private val hour = 60L * 60 * 1000

    private fun at(y: Int, m: Int, d: Int, h: Int): Long =
        Calendar.getInstance(utc).apply { clear(); set(y, m - 1, d, h, 0, 0) }.timeInMillis

    /** 16 Dec 2026, 12:00 UTC: the moment every figure is read at. */
    private val now = at(2026, 12, 16, 12)
    private val today = at(2026, 12, 16, 0)

    /** [n] days before today, at ten in the morning. */
    private fun ago(n: Int): Long = today - n * day + 10 * hour

    private var nextId = 1L
    private fun gave(who: Long, amount: Double, t: Long) = LedgerPoint(who, t, amount, true, nextId++)
    private fun got(who: Long, amount: Double, t: Long) = LedgerPoint(who, t, amount, false, nextId++)

    private val bilal = 1L
    private val shazia = 2L
    private val noor = 3L
    private val hamid = 4L
    private val zubair = 5L

    /** Bilal: pays back in 30, 25 and 20 days; owes 2,500.25 since 9 days. */
    private val bilalRows = listOf(
        gave(bilal, 5_000.50, ago(100)), got(bilal, 5_000.50, ago(70)),
        gave(bilal, 3_000.00, ago(60)), got(bilal, 3_000.00, ago(35)),
        gave(bilal, 4_000.00, ago(30)), got(bilal, 4_000.00, ago(10)),
        gave(bilal, 2_500.25, ago(9))
    )

    /** Shazia: pays every 20 days, but her last payment is 40 days old: late by her own habit. Owes 2,000.25. */
    private val shaziaRows = listOf(
        gave(shazia, 6_000.00, ago(130)), got(shazia, 6_000.00, ago(100)),
        gave(shazia, 5_000.00, ago(95)), got(shazia, 5_000.00, ago(80)),
        gave(shazia, 4_500.75, ago(75)), got(shazia, 4_500.75, ago(60)),
        gave(shazia, 3_000.25, ago(58)), got(shazia, 1_000.00, ago(40))
    )

    /** Noor: pays on the 17th of each month, four months running; owes 1,800.75 since 1 December. */
    private val noorRows = listOf(
        gave(noor, 2_000.00, at(2026, 7, 17, 9)), got(noor, 2_000.00, at(2026, 8, 17, 9)),
        gave(noor, 2_200.00, at(2026, 8, 18, 9)), got(noor, 2_200.00, at(2026, 9, 17, 9)),
        gave(noor, 2_400.00, at(2026, 9, 18, 9)), got(noor, 2_400.00, at(2026, 10, 17, 9)),
        gave(noor, 2_600.00, at(2026, 10, 18, 9)), got(noor, 2_600.00, at(2026, 11, 17, 9)),
        gave(noor, 1_800.75, at(2026, 12, 1, 9))
    )

    /** Hamid: one credit of 7,000.00, 100 days old, never paid. */
    private val hamidRows = listOf(gave(hamid, 7_000.00, ago(100)))

    /** Zubair: two credits paid back (30 and 25 days), a new one of 500.00 three days old. */
    private val zubairRows = listOf(
        gave(zubair, 1_000.00, ago(90)), got(zubair, 1_000.00, ago(60)),
        gave(zubair, 1_500.00, ago(50)), got(zubair, 1_500.00, ago(25)),
        gave(zubair, 500.00, ago(3))
    )

    private val everyone = bilalRows + shaziaRows + noorRows + hamidRows + zubairRows

    private fun owes(id: Long, rows: List<LedgerPoint>, name: String) = PartyWithBalance(
        id, name, null, true, null, rows.filter { it.partyId == id }.sumOf { if (it.isGiven) it.amount else -it.amount }
    )

    private val parties = listOf(owes(bilal, everyone, "Bilal"), owes(shazia, everyone, "Shazia"), owes(noor, everyone, "Noor"),
        owes(hamid, everyone, "Hamid"), owes(zubair, everyone, "Zubair"))

    // ------------------------------------------------------------------------------------------------ F40

    /** The shop's normal is the median of every customer's last 12 repaid lots: 15, 15, 20, 25, 25, 29, 30, 30, 30, 30, 30, 31 is 30; below 8 lots there is none. */
    @Test
    fun theShopsTypicalDaysIsTheMedianOfEveryRepaidLotAndNothingBelowEight() {
        assertEquals(30, PaymentRadar.shopTypicalDays(everyone))
        assertEquals("12 repaid lots over five customers", 12, everyone.groupBy { it.partyId }.values.sumOf { PaymentRadar.book(it).repaidDays.size })
        assertNull("Hamid and Zubair repaid 2 lots between them", PaymentRadar.shopTypicalDays(hamidRows + zubairRows))
        // Seven repaid lots are too few (Bilal 3, Shazia 3, one of Zubair's); the eighth (his second) gives the normal: 15, 15, 20, 25, 25, 30, 30, 30 is 25.
        assertNull("7 lots", PaymentRadar.shopTypicalDays(bilalRows + shaziaRows + zubairRows.take(2)))
        assertEquals("8 lots", 25, PaymentRadar.shopTypicalDays(bilalRows + shaziaRows + zubairRows))
    }

    // ------------------------------------------------------------------------------------------------ F42

    /** Each customer's own rhythm: his usual days between payments, the days waited, and whether that is late. */
    @Test
    fun aCustomersRhythmIsTheMedianGapBetweenHisPaymentDaysAndHowLongHeHasWaited() {
        val bilalHabit = PaymentHabit.of(bilalRows, now, utc)!!
        assertEquals("payment days 70, 35 and 10 days ago: gaps 35 and 25, the middle two meet half up", 30, bilalHabit.typicalDays)
        assertEquals("his debt began 9 days ago, after his last payment", 9, bilalHabit.waitingDays)
        assertFalse(bilalHabit.isLate)

        val shaziaHabit = PaymentHabit.of(shaziaRows, now, utc)!!
        assertEquals(20, shaziaHabit.typicalDays)
        assertEquals("waited since her last payment, 40 days ago", 40, shaziaHabit.waitingDays)
        assertTrue("40 is more than 1.5 x 20 and 20 over", shaziaHabit.isLate)

        val noorHabit = PaymentHabit.of(noorRows, now, utc)!!
        assertEquals("17 Aug, 17 Sep, 17 Oct, 17 Nov: 31, 30 and 31 days apart", 31, noorHabit.typicalDays)
        assertEquals("his debt began on 1 December", 15, noorHabit.waitingDays)
        assertFalse(noorHabit.isLate)

        assertNull("owes, but never paid: no habit", PaymentHabit.of(hamidRows, now, utc))
        assertNull("two payment days are not a habit", PaymentHabit.of(zubairRows, now, utc))
        assertEquals("the map holds the three with a habit", setOf(bilal, shazia, noor), PaymentHabit.forAll(everyone, now, utc).keys)
    }

    // ------------------------------------------------------------------------------------------------ F39

    /** The Radar's reading of each customer: the lots repaid, his pace, how long the oldest unpaid amount has waited, the light. */
    @Test
    fun theRadarReadsEachCustomerFromHisOwnLotsAgainstTheShopsNormal() {
        val shop = PaymentRadar.shopTypicalDays(everyone)
        val b = PaymentRadar.read(bilalRows, now, shop, tz = utc)
        assertEquals(3, b.repaid); assertEquals(25, b.typicalDays); assertEquals(9, b.oldestOpenDays)
        assertEquals(2_500.25, b.balance, 0.0001); assertEquals(PaymentRadar.Light.GREEN, b.light); assertFalse(b.behindHabit)

        val s = PaymentRadar.read(shaziaRows, now, shop, tz = utc)
        assertEquals(3, s.repaid); assertEquals(15, s.typicalDays); assertEquals("her unpaid credit began 58 days ago", 58, s.oldestOpenDays)
        assertEquals(2_000.25, s.balance, 0.0001); assertEquals(PaymentRadar.Light.AMBER, s.light)
        assertTrue("behind her own rhythm, as Follow-up says it", s.behindHabit)

        val n = PaymentRadar.read(noorRows, now, shop, tz = utc)
        assertEquals(4, n.repaid); assertEquals(30, n.typicalDays); assertEquals(15, n.oldestOpenDays)
        assertEquals(1_800.75, n.balance, 0.0001); assertEquals(PaymentRadar.Light.GREEN, n.light)

        val h = PaymentRadar.read(hamidRows, now, shop, tz = utc)
        assertEquals(0, h.repaid); assertNull("no lot repaid: no pace", h.typicalDays); assertEquals(100, h.oldestOpenDays)
        assertEquals("100 days is over twice the normal of 30 but not over four times", PaymentRadar.Light.AMBER, h.light)

        val z = PaymentRadar.read(zubairRows, now, shop, tz = utc)
        assertEquals(2, z.repaid); assertNull("two lots: not enough to trust", z.typicalDays); assertEquals(3, z.oldestOpenDays)
        assertEquals(PaymentRadar.Light.NONE, z.light)

        // The light uses the shop's normal: with none, a month stands in, and the same lots read the same.
        assertEquals(PaymentRadar.Light.AMBER, PaymentRadar.read(shaziaRows, now, null, tz = utc).light)
        // Radar and Follow-up never disagree on who is behind (BC-264).
        for ((rows, who) in listOf(bilalRows to bilal, shaziaRows to shazia, noorRows to noor)) {
            assertEquals("behind: $who", PaymentHabit.of(PaymentRadar.settled(rows), now, utc)!!.isLate, PaymentRadar.read(rows, now, shop, tz = utc).behindHabit)
        }
    }

    // ------------------------------------------------------------------------------------------------ F41

    /** The likely payment days: the day of the month he keeps to, else his usual gap from his last payment. */
    @Test
    fun theLikelyPaymentDaysAreTheDayOfTheMonthHeKeepsToElseHisUsualGap() {
        val shop = PaymentRadar.shopTypicalDays(everyone)
        val n = PaymentRadar.read(noorRows, now, shop, tz = utc)
        assertEquals("the 17th", 17, n.payDay)
        assertEquals("two days before the 17th is the 15th, but not before today (the 16th)", today, n.nextFrom)
        assertEquals("to the end of the 18th: the 17th, two days of grace, ending at the start of the 19th", at(2026, 12, 19, 0), n.nextTo)
        assertTrue("today, the 16th, is inside", n.likelyNow(now))

        val b = PaymentRadar.read(bilalRows, now, shop, tz = utc)
        assertNull("no day of the month: his pay days are not in three months of four", b.payDay)
        assertEquals("his gap is 30, he has waited 9: due in 21 days (6 Jan), a week either side", at(2026, 12, 30, 0), b.nextFrom)
        assertEquals(at(2027, 1, 13, 0), b.nextTo)
        assertFalse("not today", b.likelyNow(now))

        val s = PaymentRadar.read(shaziaRows, now, shop, tz = utc)
        assertNull("past her rhythm she is late, not likely", s.nextFrom)
        assertNull(s.nextTo)
        assertFalse(s.likelyNow(now))

        // The morning list: who owes and is in his usual days today.
        val owing = everyone.filter { it.partyId in setOf(bilal, shazia, noor, hamid, zubair) }
        assertEquals(setOf(noor), PaymentRadar.likelyNow(owing, shop, emptyMap(), now, utc))
        // A promised day still ahead is his word: not on the list before it.
        assertEquals(emptySet<Long>(), PaymentRadar.likelyNow(owing, shop, mapOf(noor to today + 5 * day), now, utc))
    }

    // ------------------------------------------------------------------------------------------------ F63

    /** How many customers pay late: owing, with a habit that says late, and no promised day still ahead. */
    @Test
    fun theLateCountIsTheOwingCustomersBehindTheirOwnHabitWithNoPromiseAhead() {
        assertEquals("only Shazia", 1, FollowUpRank.lateCount(parties, everyone, emptyMap(), now, utc))
        assertEquals("she named a day 5 days ahead: not counted", 0, FollowUpRank.lateCount(parties, everyone, mapOf(shazia to today + 5 * day), now, utc))
        assertEquals("the day she named has come: counted again", 1, FollowUpRank.lateCount(parties, everyone, mapOf(shazia to today - 3 * day), now, utc))
        val settled = parties.map { if (it.id == shazia) it.copy(balance = 0.0) else it }
        assertEquals("she has paid up", 0, FollowUpRank.lateCount(settled, everyone, emptyMap(), now, utc))
        assertEquals("a customer with no lines has no habit", 0, FollowUpRank.lateCount(listOf(owes(9L, emptyList(), "Nobody").copy(balance = 100.0)), emptyList(), emptyMap(), now, utc))
        assertNotNull(PaymentHabit.forAll(everyone, now, utc)[shazia])
    }
}
