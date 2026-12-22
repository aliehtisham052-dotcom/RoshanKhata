package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The three small sums on their cards (22 Dec 2026, BC-2101; F135 to F137): expenses by kind, the average sale, one product's margin, each against
 * a figure the test adds up itself, and a cashier told none of them. Invented names and sums.
 */
class AnswerSmallSumsTest : AnswerFigureBase() {

    private val spent = Hudhud.Ask.Cashbook(VoiceQuestion.Window.TODAY, spent = true)
    private val average = Hudhud.Ask.Counter(Hudhud.CounterFacet.BIGGEST, VoiceQuestion.Window.TODAY, average = true)

    private suspend fun cash(dao: KhataDao, amount: String, category: String, at: Long = now - hour, income: Boolean = false) =
        dao.insertCashEntry(CashEntry(amount = amount.toDouble(), isIncome = income, category = category, timestamp = at))

    @Test fun `what the expenses went on - the rows add up to the figure, the biggest first`() = blocking {
        val dao = book("sums-spent")
        cash(dao, "500.25", "Bijli"); cash(dao, "1200", "Kiraya"); cash(dao, "300.50", "Bijli"); cash(dao, "90", "Chai")
        cash(dao, "60", "Petrol"); cash(dao, "50", "Internet"); cash(dao, "40", "Marammat"); cash(dao, "30", "Kaghaz")
        cash(dao, "9999", "Sale", income = true)                      // money in: no expense
        cash(dao, "700", "Kiraya", at = dayStart - hour)              // yesterday
        dao.softDeleteCashEntry(cash(dao, "8888", "Kiraya"), now)     // in the recycle bin
        val card = ask(dao, spent)
        assertEquals(dec("500.25", "1200", "300.50", "90", "60", "50", "40", "30"), num(card.figure), 0.0)
        assertEquals("Kiraya", card.rows[0].name)
        assertEquals(1200.0, num(card.rows[0].figure), 0.0)
        assertEquals("Bijli", card.rows[1].name)
        assertEquals(dec("500.25", "300.50"), num(card.rows[1].figure), 0.0)
        assertEquals("five kinds and the rest", 6, card.rows.size)
        assertEquals("the rows are the figure", num(card.figure), card.rows.sumOf { num(it.figure) }, 1e-9)
        assertTrue(card.lines[0], card.lines[0].contains("Kiraya") && num(card.lines[0]) == 1200.0)
        val empty = ask(book("sums-spent-none"), spent)
        assertNull("no figure of nought", empty.figure)
        assertTrue(empty.lines.isNotEmpty())
    }

    @Test fun `the average sale is the day's sales over their count, on credit and in cash alike`() = blocking {
        val dao = book("sums-average")
        val ali = dao.insertParty(party("Kamran Traders", "0300 1234567"))
        entry(dao, ali, 1000.0, given = true, at = now - hour)
        entry(dao, ali, 400.0, given = false, at = now - hour)               // a payment: no sale
        entry(dao, ali, 5000.0, given = true, at = now - hour, loan = true)  // Qarz-e-Hasna: no sale
        walkIn(dao, now - hour, listOf(soldLine(null, "Rope", 1.0, "piece", 250.0)), 250.0)
        walkIn(dao, now - 2 * hour, listOf(soldLine(null, "Rope", 1.0, "piece", 100.0)), 100.0)
        val card = ask(dao, average)
        assertEquals((1000.0 + 250.0 + 100.0) / 3, num(card.figure), 0.005)
        assertEquals(listOf(1350.0, 3.0), nums(card.lines.single()))
        assertNull("no sale, no figure", ask(book("sums-average-none"), average).figure)
    }

    @Test fun `one product's margin from its own cost and cash price, and none guessed`() = blocking {
        val dao = book("sums-margin")
        fun p(name: String, cost: Double?, sale: Double?) = product(name, "bag", cost = cost).copy(salePrice = sale)
        val urea = dao.insertProduct(p("Urea", 800.0, 1000.0)); val dap = dao.insertProduct(p("DAP", null, 9000.0))
        val zinc = dao.insertProduct(p("Zinc", 500.0, null)); val old = dao.insertProduct(p("Old Spray", 500.0, 400.0))
        suspend fun of(vararg id: Long) = ask(dao, Hudhud.Ask.Goods(id.toList(), Hudhud.GoodsFacet.COST, margin = true))
        val card = of(urea)
        assertEquals("20 percent of the price", 20.0, num(card.figure), 0.0)
        assertEquals("left on each", 200.0, num(card.lines[0].substringAfterLast(": ")), 0.0)
        assertEquals(listOf(800.0, 1000.0), nums(card.lines[1]))
        assertNull("no cost", of(dap).figure); assertNull("no price", of(zinc).figure)
        val loss = of(old)
        assertEquals("a loss is a loss", -25.0, num(loss.figure), 0.0)
        assertEquals(AnswerCard.Mood.CARE, loss.mood)
        val two = of(urea, zinc)
        assertTrue("several of one name are chosen, no figure", two.choice && two.figure == null && two.rows.size == 2)
        assertEquals(Hudhud.Ask.Goods(listOf(urea), Hudhud.GoodsFacet.COST, margin = true), two.rows.first { it.name == "Urea" }.ask)
    }

    @Test fun `a cashier is told none of the three`() = blocking {
        val dao = book("sums-cashier")
        cash(dao, "777", "Kiraya")
        walkIn(dao, now - hour, listOf(soldLine(null, "Rope", 1.0, "piece", 777.0)), 777.0)
        val urea = dao.insertProduct(product("Urea", "bag", cost = 777.0).copy(salePrice = 1777.0))
        Access.signIn(Staff(id = 82, name = "Guest cashier", monthlySalary = 1.0, role = Role.CASHIER))
        for (a in listOf(spent, average, Hudhud.Ask.Goods(listOf(urea), Hudhud.GoodsFacet.COST, margin = true))) {
            val card = ask(dao, a)
            assertNull("$a", card.figure)
            assertTrue("$a", card.rows.isEmpty())
            assertFalse("$a", (card.lines + listOf(card.label.orEmpty())).any { it.contains("777") })
        }
    }

    /** The asks these narrow write themselves as they did, so no kept answer and no golden heading moved. */
    @Test fun `a plain ask is written as before`() {
        assertEquals("Cashbook(window=TODAY)", Hudhud.Ask.Cashbook(VoiceQuestion.Window.TODAY).toString())
        assertEquals("Goods(ids=[1], facet=COST, window=null)", Hudhud.Ask.Goods(listOf(1L), Hudhud.GoodsFacet.COST).toString())
        assertEquals("Counter(facet=BIGGEST, window=null, ids=[])", Hudhud.Ask.Counter(Hudhud.CounterFacet.BIGGEST).toString())
    }
}
