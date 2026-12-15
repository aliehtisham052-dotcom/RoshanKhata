package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Plan item 5B, batch B6, domain P: the Zakat page's four ledger lines (F87 certain, F88 doubtful, F89 what the shop owes, F38
 * Qarz-e-Hasna) worked from the rows the page's query hands back, party by party. Plain Kotlin, no database: the same invented book as
 * AnswerFiguresZakatTest, with each party's three kinds already summed as `observeZakatBalancesByParty` sums them. The expected figures
 * are the test's own decimal arithmetic.
 *
 * The app states figures, not rulings (D15-09): which debts are deducted, whether a doubtful debt counts and whether a Qarz-e-Hasna is
 * a receivable are the app's documented design; a binding answer is a qualified scholar's.
 */
class ZakatPageFiguresTest {

    private fun dec(vararg parts: String): Double =
        parts.fold(BigDecimal.ZERO) { sum, p -> sum.add(BigDecimal(p)) }.setScale(2, RoundingMode.HALF_UP).toDouble()

    private fun row(id: Long, certain: Double = 0.0, doubtful: Double = 0.0, qarz: Double = 0.0) = PartyZakatBalance(id, certain, doubtful, qarz)

    /** Each party's kinds as the query sums them: certain = given - got of the plain rows, doubtful the same of the marked rows, qarz of the loans. */
    private val book = listOf(
        row(1, certain = dec("500", "5000.50", "-1000.10")),                       // Imran Seeds
        row(2, doubtful = 3_000.30, qarz = 700.70),                                  // Twin Khan, the first
        row(3, certain = 2_000.20, qarz = 1_500.15),                                 // Twin Khan, the second
        row(4, certain = -2_500.25),                                                 // Bilal Traders: the shop got his advance
        row(5, certain = -4_000.40),                                                 // Nasir Agro, a supplier: goods on credit
        row(6, certain = 1_000.0, doubtful = -400.0),                                // Sajid Feeds
        row(7, certain = -300.30, qarz = 800.80),                                    // Rafiq Store: a loan, part paid back as ordinary payments
        row(8, certain = -800.0, qarz = 800.0),                                      // Zahid Kisan: a loan paid back whole
        row(9, certain = -3_750.30, qarz = 1_250.10 + 2_500.20)                      // Faisal Dairy: two loans, paid back whole (3,750.2999… in binary)
    )

    @Test
    fun theFourLinesAreTheSplitOfEachPartysOwnRows() {
        val z = Zakat.fromParties(book)
        assertEquals("Imran 4,500.40 + the second Twin Khan 2,000.20 + Sajid's cut 600", 7_100.60, z.certainReceivables, 0.0001)
        assertEquals("the first Twin Khan's doubtful kind; Sajid's red doubtful kind gives none", 3_000.30, z.doubtfulReceivables, 0.0001)
        assertEquals("700.70 + 1,500.15 + Rafiq's 500.50", 2_701.35, z.qarzeHasnaGiven, 0.0001)
        assertEquals("Bilal's advance and Nasir's credit", 6_500.65, z.payables, 0.0001)
    }

    @Test
    fun aLoanPaidBackAsOrdinaryPaymentsIsCountedOnceNotTwice() {
        // Rafiq: 800.80 lent and 300.30 paid back: he owes 500.50, all of it the loan (share 500.50 / 800.80 = 0.625).
        assertEquals(500.50, Zakat.qarzOf(row(7, certain = -300.30, qarz = 800.80)), 0.0001)
        assertEquals("paid back whole: nothing", 0.0, Zakat.qarzOf(row(8, certain = -800.0, qarz = 800.0)), 0.0)
        // Two loans paid back by one ordinary payment of their sum: nothing to the paisa, whatever the binary sum is.
        assertEquals(0.0, Zakat.qarzOf(row(9, certain = -3_750.30, qarz = 1_250.10 + 2_500.20)), 0.0001)
        // Nor does the page's Qarz line differ from the sum of the parties taken one by one (the chatbot's Qarz card reads them one by one).
        assertEquals(Zakat.fromParties(book).qarzeHasnaGiven, book.sumOf { Zakat.qarzOf(it) }, 0.0001)
    }

    @Test
    fun theLinesDoNotDependOnTheOrderOfTheParties() {
        val one = Zakat.fromParties(book)
        val two = Zakat.fromParties(book.reversed())
        assertEquals(one.certainReceivables, two.certainReceivables, 0.0001)
        assertEquals(one.doubtfulReceivables, two.doubtfulReceivables, 0.0001)
        assertEquals(one.qarzeHasnaGiven, two.qarzeHasnaGiven, 0.0001)
        assertEquals(one.payables, two.payables, 0.0001)
    }

    @Test
    fun aDebtOwedToOnePartyIsNeverNettedAgainstAnothersCredit() {
        // 500 owed by one customer and 300 owed to another is both a receivable and a payable, never 200 and nothing.
        val z = Zakat.fromParties(listOf(row(1, certain = 500.0), row(2, certain = -300.0)))
        assertEquals(500.0, z.certainReceivables, 0.0)
        assertEquals(300.0, z.payables, 0.0)
        // Two parties of the same name are two rows.
        val twins = Zakat.fromParties(listOf(row(1, certain = 100.0), row(2, certain = 100.0)))
        assertEquals(200.0, twins.certainReceivables, 0.0)
    }

    @Test
    fun theDoubtfulKindIsCountedOnlyWhenTheOwnerAsksAndTheWealthNeverGoesBelowNought() {
        val z = Zakat.fromParties(book)
        val plain = Zakat.zakatableWealth(z, 10_000.10)
        val with = Zakat.zakatableWealth(z, 10_000.10, includeDoubtful = true)
        assertEquals(dec("10000.10", "7100.60", "2701.35", "-6500.65"), plain, 0.0001)
        assertEquals(dec("10000.10", "7100.60", "2701.35", "-6500.65", "3000.30"), with, 0.0001)
        assertEquals(3_000.30, with - plain, 0.0001)
        assertEquals("what is owed can be more than everything: the wealth is nought", 0.0, Zakat.zakatableWealth(ZakatInputs(10.0, 0.0, 0.0, 500.0), 0.0), 0.0)
    }

    @Test
    fun theNisabVerdictAndTheDueAtTheEdges() {
        assertTrue("exactly the nisab is above it", Zakat.meetsNisab(13_125.0, 13_125.0))
        assertEquals(328.125, Zakat.zakatDue(13_125.0, 13_125.0), 0.0001)
        assertEquals("a paisa below the nisab nothing is due", 0.0, Zakat.zakatDue(13_124.99, 13_125.0), 0.0)
        assertEquals("no price typed: no nisab", 0.0, Zakat.nisab(0.0, gold = false, perTola = true), 0.0)
        assertEquals("no nisab: no due", 0.0, Zakat.zakatDue(1_000_000.0, 0.0), 0.0)
        assertEquals("52.5 tola of silver at 250 a tola", 13_125.0, Zakat.nisab(250.0, gold = false, perTola = true), 0.0001)
        assertEquals("612.36 g of silver at 21 a gram", 12_859.56, Zakat.nisab(21.0, gold = false, perTola = false), 0.0001)
        assertEquals("7.5 tola of gold at 400,000 a tola", 3_000_000.0, Zakat.nisab(400_000.0, gold = true, perTola = true), 0.0001)
        assertEquals("87.48 g of gold at 20,000 a gram", 1_749_600.0, Zakat.nisab(20_000.0, gold = true, perTola = false), 0.0001)
    }
}
