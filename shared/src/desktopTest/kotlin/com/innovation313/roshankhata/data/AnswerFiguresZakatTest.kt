// Plan item 5B, batch B6, domain P (the Zakat page): F87 the money customers owe that the page counts as certain, F88 the doubtful
// receivables, F89 what the shop owes others, F38 the Qarz-e-Hasna and Hudhud's Qarz card (the one Zakat card the chatbot has), and
// the chain from the typed price, cash and stock to the wealth, the nisab and the Zakat due (F35, F36, F37, F90). NOT RUN where it was
// written (Room needs Gradle): CI's :shared:desktopTest is its first run; a failure names the card, so read the answer code first
// (AnswerFacts.qarz, Zakat.fromParties, KhataDao.observeZakatBalancesByParty).
//
// The app states figures and never a ruling (D15-09): the doubtful debts left out by default, the Qarz-e-Hasna counted as a receivable
// and the deduction of what the shop owes are the app's own documented design, and K701-K703 stay flagged for a qualified Hanafi
// scholar. These tests hold the arithmetic of that design, not a fiqh position.
package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The expected figures are worked out in the test from the rows it wrote (BigDecimal sums and the shares worked by hand), never read from
 * the code under test. The page's four ledger lines are `Zakat.fromParties(observeZakatBalancesByParty())`, which the phone's
 * ZakatActivity and the computer's ZakatPane both call; the chatbot's Qarz card reads the same rows through `Zakat.qarzOf`.
 */
class AnswerFiguresZakatTest : AnswerFigureBase() {

    private class Book(
        val dao: KhataDao, val imran: Long, val twin1: Long, val twin2: Long, val bilal: Long, val nasir: Long,
        val sajid: Long, val rafiq: Long, val zahid: Long, val faisal: Long, val kamran: Long
    )

    /** One khata entry with its recovery mark (the entry form's "doubtful" choice), which the shared `entry` helper does not carry. */
    private suspend fun marked(dao: KhataDao, partyId: Long, amount: Double, given: Boolean, at: Long, recovery: Int, loan: Boolean = false): Long =
        dao.insertEntryWithItems(
            LedgerEntry(partyId = partyId, amount = amount, isGiven = given, entryNumber = "", timestamp = at, isQarzeHasna = loan, recovery = recovery),
            emptyList()
        )

    /**
     * The invented book, every row by hand:
     * - Imran Seeds: an opening balance 500, gave 5,000.50, got 1,000.10 (a binned 7,777.77 entry too): certain 4,500.40.
     * - Twin Khan (one): doubtful 3,000.30 and a Qarz-e-Hasna 700.70: doubtful 3,000.30, Qarz 700.70.
     * - Twin Khan (two, the same name): gave 2,000.20 and a Qarz-e-Hasna 1,500.15: certain 2,000.20, Qarz 1,500.15.
     * - Bilal Traders: the shop got 2,500.25 from him (his advance): the shop owes 2,500.25.
     * - Nasir Agro, a supplier: the shop got goods of 4,000.40 on credit: the shop owes 4,000.40.
     * - Sajid Feeds: gave 1,000 certain and got 400 against a doubtful one (the doubtful kind is 400 in the red): he owes 600 in all, so
     *   the certain kind is cut to 600 (the red lowers each kind in proportion: 600 / 1,000).
     * - Rafiq Store: a Qarz-e-Hasna 800.80 and 300.30 paid back as an ordinary payment: he owes 500.50, all of it Qarz (share 0.625).
     * - Zahid Kisan: a Qarz-e-Hasna 800 and 800 paid back as an ordinary payment: nothing.
     * - Faisal Dairy: two loans 1,250.10 + 2,500.20 and 3,750.30 paid back (the sum is 3,750.2999… in binary): nothing, to the paisa.
     * - Kamran Agro, binned with his entries left live (live sync): gave 9,999.99, counted nowhere.
     */
    private suspend fun ledger(name: String): Book {
        val dao = book(name)
        val imran = dao.insertParty(party("Imran Seeds", "0300 0000001"))
        val twin1 = dao.insertParty(party("Twin Khan", "0300 0000002"))
        val twin2 = dao.insertParty(party("Twin Khan", "0300 0000003"))
        val bilal = dao.insertParty(party("Bilal Traders", "0300 0000004"))
        val nasir = dao.insertParty(party("Nasir Agro", "0300 0000005", customer = false))
        val sajid = dao.insertParty(party("Sajid Feeds", "0300 0000006"))
        val rafiq = dao.insertParty(party("Rafiq Store", "0300 0000007"))
        val zahid = dao.insertParty(party("Zahid Kisan", "0300 0000008"))
        val faisal = dao.insertParty(party("Faisal Dairy", "0300 0000009"))
        val kamran = dao.insertParty(party("Kamran Agro", "0300 0000010"))
        entry(dao, imran, 500.0, true, now - 60 * day, kind = EntryKind.OPENING)
        entry(dao, imran, 5_000.50, true, now - 50 * day)
        entry(dao, imran, 1_000.10, false, now - 20 * day)
        dao.softDeleteEntry(entry(dao, imran, 7_777.77, true, now - 10 * day), now)
        marked(dao, twin1, 3_000.30, true, now - 40 * day, Recovery.DOUBTFUL)
        marked(dao, twin1, 700.70, true, now - 30 * day, Recovery.CERTAIN, loan = true)
        entry(dao, twin2, 2_000.20, true, now - 40 * day)
        entry(dao, twin2, 1_500.15, true, now - 30 * day, loan = true)
        entry(dao, bilal, 2_500.25, false, now - 25 * day)
        entry(dao, nasir, 4_000.40, false, now - 25 * day)
        entry(dao, sajid, 1_000.0, true, now - 45 * day)
        marked(dao, sajid, 400.0, false, now - 15 * day, Recovery.DOUBTFUL)
        entry(dao, rafiq, 800.80, true, now - 35 * day, loan = true)
        entry(dao, rafiq, 300.30, false, now - 12 * day)
        entry(dao, zahid, 800.0, true, now - 35 * day, loan = true)
        entry(dao, zahid, 800.0, false, now - 12 * day)
        entry(dao, faisal, 1_250.10, true, now - 35 * day, loan = true)
        entry(dao, faisal, 2_500.20, true, now - 34 * day, loan = true)
        entry(dao, faisal, 3_750.30, false, now - 12 * day)
        entry(dao, kamran, 9_999.99, true, now - 5 * day)
        dao.softDeleteParty(kamran, now)
        return Book(dao, imran, twin1, twin2, bilal, nasir, sajid, rafiq, zahid, faisal, kamran)
    }

    /** F87, F88, F89, F38: the four lines of the page's 'from your ledger' part, to the paisa. */
    @Test
    fun theFourLedgerLinesOfThePageAreTheSplitOfEachPartysOwnRows() = blocking {
        val b = ledger("zakat-ledger")
        val screen = Zakat.fromParties(b.dao.observeZakatBalancesByParty().first())
        val certain = dec("4500.40", "2000.20", "600.00")
        val qarz = dec("700.70", "1500.15", "500.50")
        val payables = dec("2500.25", "4000.40")
        assertEquals("F87 by hand: Imran 4,500.40 + the second Twin Khan 2,000.20 + Sajid's cut 600", 7_100.60, certain, 0.0001)
        assertEquals("F87", certain, screen.certainReceivables, 0.0001)
        assertEquals("F88: the first Twin Khan's doubtful 3,000.30 (Sajid's red doubtful kind gives none)", 3_000.30, screen.doubtfulReceivables, 0.0001)
        assertEquals("F38 by hand: 700.70 + 1,500.15 + Rafiq's 500.50", 2_701.35, qarz, 0.0001)
        assertEquals("F38", qarz, screen.qarzeHasnaGiven, 0.0001)
        assertEquals("F89 by hand: Bilal's advance and Nasir's credit", 6_500.65, payables, 0.0001)
        assertEquals("F89", payables, screen.payables, 0.0001)
    }

    /** F38: Hudhud's Qarz card is the page's Qarz line, party by party, two parties of one name told apart by id. */
    @Test
    fun theQarzCardIsThePagesQarzLinePartyByParty() = blocking {
        val b = ledger("zakat-qarz")
        val screen = Zakat.fromParties(b.dao.observeZakatBalancesByParty().first())
        val card = ask(b.dao, Hudhud.Ask.Qarz)
        assertEquals("the card's figure is the page's Qarz line", screen.qarzeHasnaGiven, num(card.figure), 0.0001)
        assertEquals("by hand", 2_701.35, num(card.figure), 0.0001)
        assertEquals("the second Twin Khan, then the first, then Rafiq: Zahid and Faisal settled, Kamran binned", listOf(b.twin2, b.twin1, b.rafiq), card.rows.map { it.partyId })
        assertEquals(listOf(1_500.15, 700.70, 500.50), card.rows.map { num(it.figure) })
        assertEquals("the rows add up to the figure", num(card.figure), card.rows.sumOf { num(it.figure) }, 0.0001)
    }

    /** F87 to F89 and F38: a party in the bin, with his entries left live by live sync, is in no line; out of the bin he is back. */
    @Test
    fun aBinnedPartyAndABinnedEntryAreInNoLine() = blocking {
        val b = ledger("zakat-bin")
        val before = Zakat.fromParties(b.dao.observeZakatBalancesByParty().first())
        assertEquals("Kamran's 9,999.99 is in no line and Imran's binned 7,777.77 neither", 7_100.60, before.certainReceivables, 0.0001)
        val rows = b.dao.observeZakatBalancesByParty().first()
        assertFalse("no row for the binned party", rows.any { it.partyId == b.kamran })
        // The same party restored: his live entry counts at once (it was never binned with him).
        b.dao.restoreParty(b.kamran)
        val after = Zakat.fromParties(b.dao.observeZakatBalancesByParty().first())
        assertEquals("certain with Kamran back", dec("7100.60", "9999.99"), after.certainReceivables, 0.0001)
        assertEquals("the other three lines do not move", before.payables, after.payables, 0.0001)
        assertEquals(before.qarzeHasnaGiven, after.qarzeHasnaGiven, 0.0001)
        assertEquals(before.doubtfulReceivables, after.doubtfulReceivables, 0.0001)
    }

    /** F36 and F90 on the invented book: the wealth from the typed cash and stock, with and without the doubtful debts, and the verdict. */
    @Test
    fun theWealthTheNisabAndTheDueFollowTheTypedFiguresAndTheLedger() = blocking {
        val b = ledger("zakat-wealth")
        val inputs = Zakat.fromParties(b.dao.observeZakatBalancesByParty().first())
        val cashAndStock = 10_000.10
        val wealth = Zakat.zakatableWealth(inputs, cashAndStock)
        val withDoubtful = Zakat.zakatableWealth(inputs, cashAndStock, includeDoubtful = true)
        assertEquals("F36 by hand: 10,000.10 + 7,100.60 + 2,701.35 - 6,500.65", dec("10000.10", "7100.60", "2701.35", "-6500.65"), wealth, 0.0001)
        assertEquals("13,301.40", 13_301.40, wealth, 0.0001)
        assertEquals("F36 with the doubtful ticked: + 3,000.30", 16_301.70, withDoubtful, 0.0001)

        // F35: the nisab is the weight times the typed price: 52.5 tola of silver at 250 a tola.
        val nisab = Zakat.nisab(250.0, gold = false, perTola = true)
        assertEquals("F35 by hand: 52.5 x 250", 13_125.0, nisab, 0.0001)
        assertTrue("F90: 13,301.40 reaches 13,125", Zakat.meetsNisab(wealth, nisab))
        assertEquals("F37: 2.5% of the whole wealth", 332.535, Zakat.zakatDue(wealth, nisab), 0.0001)
        // A dearer metal: 260 a tola gives 13,650, which the wealth does not reach, so nothing is due, until the doubtful are ticked.
        val dearer = Zakat.nisab(260.0, gold = false, perTola = true)
        assertEquals(13_650.0, dearer, 0.0001)
        assertFalse(Zakat.meetsNisab(wealth, dearer))
        assertEquals("below the nisab nothing is due", 0.0, Zakat.zakatDue(wealth, dearer), 0.0)
        assertTrue(Zakat.meetsNisab(withDoubtful, dearer))
        assertEquals("2.5% of 16,301.70", 407.5425, Zakat.zakatDue(withDoubtful, dearer), 0.0001)
    }

    /** F90 edges, F35 units, F36 floor: pure arithmetic of the page, no book. */
    @Test
    fun theNisabVerdictAndTheUnitsAtTheirEdges() {
        // Exactly the nisab is above it; a paisa less is below.
        assertTrue(Zakat.meetsNisab(13_125.0, 13_125.0))
        assertEquals(328.125, Zakat.zakatDue(13_125.0, 13_125.0), 0.0001)
        assertFalse(Zakat.meetsNisab(13_124.99, 13_125.0))
        assertEquals(0.0, Zakat.zakatDue(13_124.99, 13_125.0), 0.0)
        // No price typed: nisab 0, no verdict and nothing due, whatever the wealth.
        assertEquals(0.0, Zakat.nisab(0.0, gold = false, perTola = true), 0.0)
        assertFalse(Zakat.meetsNisab(1_000_000.0, 0.0))
        assertEquals(0.0, Zakat.zakatDue(1_000_000.0, 0.0), 0.0)
        // The weights of the page: silver 612.36 g or 52.5 tola, gold 87.48 g or 7.5 tola, times the price quoted per that unit.
        assertEquals(612.36 * 21.0, Zakat.nisab(21.0, gold = false, perTola = false), 0.0001)
        assertEquals(12_859.56, Zakat.nisab(21.0, gold = false, perTola = false), 0.0001)
        assertEquals(87.48 * 20_000.0, Zakat.nisab(20_000.0, gold = true, perTola = false), 0.0001)
        assertEquals(7.5 * 400_000.0, Zakat.nisab(400_000.0, gold = true, perTola = true), 0.0001)
        // The wealth never goes below nought: what the shop owes can be more than everything it has.
        val owing = ZakatInputs(certainReceivables = 100.0, doubtfulReceivables = 50.0, qarzeHasnaGiven = 25.0, payables = 900.0)
        assertEquals(0.0, Zakat.zakatableWealth(owing, 300.0), 0.0)
        assertEquals(0.0, Zakat.zakatableWealth(owing, 300.0, includeDoubtful = true), 0.0)
        // And one paisa above nought is one paisa: 100 + 25 + 300 - 424.99.
        assertEquals(0.01, Zakat.zakatableWealth(owing.copy(payables = 424.99), 300.0), 0.0001)
    }

    /** F38 and F87 to F89: a book with no loan has no Qarz figure on the card, and an empty book gives the page four noughts. */
    @Test
    fun anEmptyBookAndABookWithNoLoanSayNoQarz() = blocking {
        val empty = book("zakat-empty")
        val none = Zakat.fromParties(empty.observeZakatBalancesByParty().first())
        assertEquals(0.0, none.certainReceivables, 0.0)
        assertEquals(0.0, none.doubtfulReceivables, 0.0)
        assertEquals(0.0, none.qarzeHasnaGiven, 0.0)
        assertEquals(0.0, none.payables, 0.0)
        assertNull("no figure on the card when nothing is lent without profit", ask(empty, Hudhud.Ask.Qarz).figure)

        val plain = book("zakat-no-loan")
        val ali = plain.insertParty(party("Ali Raza", "0300 0000011"))
        entry(plain, ali, 1_000.10, true, now - 3 * day)
        assertEquals(1_000.10, Zakat.fromParties(plain.observeZakatBalancesByParty().first()).certainReceivables, 0.0001)
        assertNull(ask(plain, Hudhud.Ask.Qarz).figure)
    }
}
