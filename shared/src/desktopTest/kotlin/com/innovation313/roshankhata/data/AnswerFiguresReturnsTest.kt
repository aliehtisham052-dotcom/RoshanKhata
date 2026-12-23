// Plan item 5B, batch B8, domain E (goods that came back over the counter): F46 what a return credits, F109 the returns of a span (the card and the counter's
// list), F110 what one returned unit is worth (the paid rate), F111 what a return does to the customer's balance and the cash, F112 the goods that came back,
// F113 why they came back and how the money went back, F114 the voided bills and returns. NOT RUN where it was written (Room needs Gradle): CI's
// :shared:desktopTest is its first run; a failure names the figure, so read AnswerFacts.returns, AnswerCounterFacts (returnGoods, returnReasons, returnWays,
// voided) and KhataDao.postReturn first. The two repros of batch B8 (BC-1312 the goods' worth, BC-1313 the 500-row cap) run since batch F2 (15 Dec 2026): the
// goods are priced so a return's lines add to its total, and the reasons, ways and voided cards count in SQL over the whole span.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * The shop is invented. Shazia (a customer) bought 3 bags of Urea at 100.00 with 20.00 off, paid 100.00 and left 180.00 on her account (the ticket is 280.00).
 * A walk-in bought 2 kg of Seed at 250.25 (500.50, paid in cash). Today, by hand:
 *   R1 Shazia brings back 1 bag, "Damaged", the credit stays on her account: (300 - 20) / 300 x 100 = 93.3333 a bag, so 93.33;
 *   R2 she brings back the other 2 bags, "damaged " (a trailing space), 100.00 handed back in cash: the last of the ticket credits what is left of it,
 *      280.00 - 93.33 = 186.67 (not 2 x 93.33 = 186.66); her account is 180.00 - 93.33 - 186.67 + 100.00 = 0.00;
 *   R3 the walk-in brings back 1 kg of Seed, "Wrong item", all 250.25 handed back in cash;
 *   R4 a walk-in return with no receipt (2 kg at 30.00, 60.00) that is voided at once: it counts in no figure and shows in the voided card;
 * and the rows that must not be in today: R5 one millisecond before today (11.11), R6 the first moment of tomorrow (22.22), and R7, a customer's return that
 * is counted nowhere because the customer is in the bin (the live-sync race: his entries stay live).
 * So today: 3 returns, worth 93.33 + 186.67 + 250.25 = 530.25, refunded 0.00 + 100.00 + 250.25 = 350.25.
 */
class AnswerFiguresReturnsTest : AnswerFigureBase() {

    private class Shop(
        val dao: KhataDao, val shazia: Long, val irfan: Long, val t1: Long, val t2: Long,
        val r1: Long, val r2: Long, val r3: Long, val r4: Long, val r5: Long, val r6: Long, val r7: Long
    )

    private fun retLine(saleItemId: Long?, name: String, qty: Double, unit: String?, rate: Double) =
        SaleReturnItem(returnId = 0, saleItemId = saleItemId, itemName = name, quantity = qty, unit = unit, rate = rate)

    private suspend fun back(
        dao: KhataDao, who: Long?, name: String?, saleId: Long?, lines: List<SaleReturnItem>, method: String, refund: Double, reason: String, at: Long
    ): Long = dao.postReturn(
        SaleReturn(saleId = saleId, partyId = who, customerName = name, timestamp = at, total = 0.0, refundMethod = method, refundAmount = refund, reason = reason),
        lines
    )

    /** A customer's ticket paid in part (a customer may owe the rest). */
    private suspend fun ticket(dao: KhataDao, who: Long, name: String, at: Long, lines: List<SaleItem>, paid: Double, discount: Double = 0.0, tax: Double? = null,
                               roundToWhole: Boolean = false): Long = dao.postSale(
        Sale(partyId = who, customerName = name, timestamp = at, subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, discountAmount = discount, taxPercent = tax),
        lines, listOf(SalePayment(saleId = 0, method = PaymentMethod.CASH, amount = paid)), roundToWhole = roundToWhole
    )

    private fun sum(values: List<Double>): Double =
        values.fold(BigDecimal.ZERO) { s, v -> s.add(BigDecimal.valueOf(v)) }.setScale(2, RoundingMode.HALF_UP).toDouble()

    private suspend fun balanceOf(dao: KhataDao, id: Long): Double = dao.partiesWithBalanceOnce().first { it.id == id }.balance

    private fun plain(text: String?): String = text.orEmpty().filter { Character.getType(it) != Character.FORMAT.toInt() }

    private fun everything(card: AnswerCard): String = plain(
        (listOfNotNull(card.label, card.figure) + card.lines + card.rows.flatMap { listOf(it.name, it.figure, it.sub) } + card.secrets).joinToString(" | ")
    )

    /** None of the day's money figures is written in [text]. */
    private fun noAmount(text: String): Boolean = listOf("530.25", "350.25", "250.25", "186.67", "93.33", "Rs 280", "Rs 100", "Rs 60").none { text.contains(it) }

    private suspend fun shop(name: String): Shop {
        val dao = book(name)
        val shazia = dao.insertParty(party("Shazia", "0300 0000001"))
        val irfan = dao.insertParty(party("Irfan Stores", "0300 0000002"))
        val urea = dao.insertProduct(product("Urea", "bag"))
        val seed = dao.insertProduct(product("Seed", "kg"))
        val t1 = ticket(dao, shazia, "Shazia", now - 6 * hour, listOf(soldLine(urea, "Urea", 3.0, "bag", 100.0)), paid = 100.0, discount = 20.0)
        val t2 = walkIn(dao, now - 5 * hour, listOf(soldLine(seed, "Seed", 2.0, "kg", 250.25)), paid = 500.50)
        val urea1 = dao.saleItems(t1).single().id
        val seed1 = dao.saleItems(t2).single().id
        val r1 = back(dao, shazia, "Shazia", t1, listOf(retLine(urea1, "Urea", 1.0, "bag", 0.0)), SaleReturn.ACCOUNT, 0.0, "Damaged", now - 3 * hour)
        val r2 = back(dao, shazia, "Shazia", t1, listOf(retLine(urea1, "Urea", 2.0, "bag", 0.0)), PaymentMethod.CASH, 100.0, "damaged ", now - 2 * hour)
        val r3 = back(dao, null, null, t2, listOf(retLine(seed1, "Seed", 1.0, "kg", 0.0)), PaymentMethod.CASH, 250.25, "Wrong item", now - 90 * 60_000L)
        val r4 = back(dao, null, null, null, listOf(retLine(null, "Seed", 2.0, "kg", 30.0)), PaymentMethod.CASH, 60.0, "Torn", now - hour)
        assertTrue("R4 is voided at once", dao.voidReturn(r4, "Entered twice"))
        pastTheClock()
        val r5 = back(dao, null, null, null, listOf(retLine(null, "Seed", 1.0, "kg", 11.11)), PaymentMethod.CASH, 11.11, "Old", dayStart - 1)
        val r6 = back(dao, null, null, null, listOf(retLine(null, "Seed", 1.0, "kg", 22.22)), PaymentMethod.CASH, 22.22, "Early", dayEnd)
        val r7 = back(dao, irfan, "Irfan Stores", null, listOf(retLine(null, "Seed", 1.0, "kg", 33.33)), SaleReturn.ACCOUNT, 0.0, "Spoilt", now - 30 * 60_000L)
        dao.softDeleteParty(irfan, now)
        return Shop(dao, shazia, irfan, t1, t2, r1, r2, r3, r4, r5, r6, r7)
    }

    /** F109: the returns card counts the finished, counted returns of the span, adds their worth and what went back, and its rows are the counter's list. */
    @Test
    fun theReturnsCardCountsWhatTheCounterListsAndAddsItsWorthAndRefund() = blocking {
        val s = shop("returns-card")
        val card = ask(s.dao, Hudhud.Ask.Returns())
        assertEquals("R1, R2 and R3: not the voided one, not either edge, not the binned customer's", 3.0, num(card.figure), 0.0)
        assertEquals("by hand: 93.33 + 186.67 + 250.25", 530.25, dec("93.33", "186.67", "250.25"), 0.0)
        assertEquals("the worth line", 530.25, lineNum(card, 0), 0.0001)
        assertEquals("by hand: 0.00 + 100.00 + 250.25", 350.25, dec("0", "100.00", "250.25"), 0.0)
        assertEquals("the refunded line", 350.25, lineNum(card, 1), 0.0001)

        // The counter's own list: the same three rows, and each row's total is the card's row figure.
        val listed = s.dao.countedReturnsBetween(dayStart, dayEnd).filter { it.status == SaleStatus.DONE }
        assertEquals(3, listed.size)
        assertEquals(530.25, sum(listed.map { it.total }), 0.0001)
        assertEquals(350.25, sum(listed.map { it.refundAmount }), 0.0001)
        assertEquals(3, card.rows.size)
        for (row in card.rows) {
            val number = row.sub!!.substringBefore(" · ")
            assertEquals("the card's row is the list's row $number", listed.first { it.returnNumber == number }.total, num(row.figure), 0.0001)
        }
        assertEquals("newest first: the walk-in, then Shazia twice", listOf(env().getString(W.hudhud_walk_in), "Shazia", "Shazia"), card.rows.map { it.name })

        // The whole list keeps what the figures leave out: the voided return and the binned customer's, so his ticket can still be opened.
        val whole = s.dao.returnsBetween(dayStart, dayEnd)
        assertEquals("R1 R2 R3 R4 (voided) and R7 (binned customer)", 5, whole.size)
        assertEquals(setOf(s.r4), whole.filter { it.status == SaleStatus.VOID }.map { it.id }.toSet())
        assertEquals(4, s.dao.countedReturnsBetween(dayStart, dayEnd).size)

        // Yesterday: one return, the one a millisecond before today.
        val yesterday = ask(s.dao, Hudhud.Ask.Returns(VoiceQuestion.Window.YESTERDAY))
        assertEquals(1.0, num(yesterday.figure), 0.0)
        assertEquals(11.11, lineNum(yesterday, 0), 0.0001)
        assertEquals(11.11, lineNum(yesterday, 1), 0.0001)
        assertNull("nothing came back on a day with none: no figure", ask(book("returns-empty"), Hudhud.Ask.Returns()).figure)
    }

    /** F46 and F110: a return credits what was paid for the goods, and the return that brings the last of a ticket back credits exactly what is left of it. */
    @Test
    fun aReturnCreditsWhatWasPaidAndTheLastOneTheRemainder() = blocking {
        val s = shop("returns-credit")
        val r1 = s.dao.getReturn(s.r1)!!
        val r2 = s.dao.getReturn(s.r2)!!
        assertEquals("one bag: 100 x (300 - 20) / 300 = 93.3333, to the paisa", 93.33, r1.total, 0.0)
        assertEquals("the paid rate is kept whole", 280.0 / 3.0, s.dao.returnItems(s.r1).single().rate, 1e-9)
        assertEquals("the last two bags: 280.00 - 93.33, not 2 x 93.33", 186.67, r2.total, 0.0)
        assertEquals("the two returns add up to what the ticket was", s.dao.getSale(s.t1)!!.grandTotal, sum(listOf(r1.total, r2.total)), 0.0)
        assertEquals(280.0, s.dao.getSale(s.t1)!!.grandTotal, 0.0)
        assertEquals("the walk-in's one kilo is half of 500.50", 250.25, s.dao.getReturn(s.r3)!!.total, 0.0)
        assertEquals("no receipt: its lines as typed, 2 x 30.00", 60.0, s.dao.getReturn(s.r4)!!.total, 0.0)

        // Tax on top: a ticket of 100.00 and 50.00 with 10% on the ticket (165.00). Urea back is 110.00, the rest is what is left: 55.00.
        val bilal = s.dao.insertParty(party("Bilal", "0300 0000003"))
        val urea = s.dao.insertProduct(product("Urea B", "bag"))
        val seed = s.dao.insertProduct(product("Seed B", "kg"))
        val t3 = ticket(s.dao, bilal, "Bilal", now - 4 * hour, listOf(soldLine(urea, "Urea B", 1.0, "bag", 100.0), soldLine(seed, "Seed B", 1.0, "kg", 50.0)), paid = 165.0, tax = 10.0)
        assertEquals(165.0, s.dao.getSale(t3)!!.grandTotal, 0.0)
        val lines3 = s.dao.saleItems(t3)
        val a = back(s.dao, bilal, "Bilal", t3, listOf(retLine(lines3[0].id, "Urea B", 1.0, "bag", 0.0)), SaleReturn.ACCOUNT, 0.0, "Wrong pack", now - 3 * hour)
        val b = back(s.dao, bilal, "Bilal", t3, listOf(retLine(lines3[1].id, "Seed B", 1.0, "kg", 0.0)), SaleReturn.ACCOUNT, 0.0, "Wrong pack", now - 2 * hour)
        assertEquals("100.00 and its 10%", 110.0, s.dao.getReturn(a)!!.total, 0.0)
        assertEquals("what is left of 165.00", 55.0, s.dao.getReturn(b)!!.total, 0.0)
        assertEquals(165.0, sum(listOf(s.dao.getReturn(a)!!.total, s.dao.getReturn(b)!!.total)), 0.0)

        // Round-off: 2 kg at 100.25 is 200.50, rung to the whole rupee 201.00 (round-off 0.50). Each kilo carries half the round-off: 100.50 and 100.50.
        val t4 = ticket(s.dao, bilal, "Bilal", now - 4 * hour, listOf(soldLine(seed, "Seed B", 2.0, "kg", 100.25)), paid = 201.0, roundToWhole = true)
        assertEquals(201.0, s.dao.getSale(t4)!!.grandTotal, 0.0)
        val kilo = s.dao.saleItems(t4).single().id
        val c = back(s.dao, bilal, "Bilal", t4, listOf(retLine(kilo, "Seed B", 1.0, "kg", 0.0)), SaleReturn.ACCOUNT, 0.0, "Too much", now - 3 * hour)
        val d = back(s.dao, bilal, "Bilal", t4, listOf(retLine(kilo, "Seed B", 1.0, "kg", 0.0)), SaleReturn.ACCOUNT, 0.0, "Too much", now - 2 * hour)
        assertEquals(100.50, s.dao.getReturn(c)!!.total, 0.0)
        assertEquals(100.50, s.dao.getReturn(d)!!.total, 0.0)
        assertEquals("a kilo more than was sold is refused", true, runCatching {
            back(s.dao, bilal, "Bilal", t4, listOf(retLine(kilo, "Seed B", 1.0, "kg", 0.0)), SaleReturn.ACCOUNT, 0.0, "Again", now - hour)
        }.isFailure)
    }

    /** F111: a customer's return is a khata "I got" and a cash refund an "I gave"; a walk-in's refund is cashbook money out; a void takes every row back. */
    @Test
    fun aReturnMovesTheCustomersBalanceAndTheCashByWhatWasCredited() = blocking {
        val s = shop("returns-books")
        assertEquals("180.00 owed after the ticket, less 93.33, less 186.67, plus the 100.00 handed back: nothing owed either way", 0.0,
            balanceOf(s.dao, s.shazia), 0.0001)
        assertEquals("by hand", 0.0, dec("280", "-100", "-93.33", "-186.67", "100"), 0.0)
        // His return, written before the bin and left live by the race, is still in his own entries.
        assertEquals(-33.33, s.dao.observeEntries(s.irfan).first().sumOf { if (it.isGiven) it.amount else -it.amount }, 0.0001)
        val cash = s.dao.cashbookRowsBetween(dayStart, dayEnd)
        val refunds = cash.filter { it.category == CashCategory.RETURN }
        assertEquals("only the walk-in's finished return is in today's cash; the voided one's row went to the bin, the edges are other days", listOf(250.25), refunds.map { it.amount })
        assertFalse(refunds.single().isIncome)
        assertEquals("the walk-in's ticket came in as cash income", 500.50, cash.filter { it.category == CashCategory.SALE }.sumOf { it.amount }, 0.0001)
        // The slip says what the card says: the same total, and where the money went.
        val r2 = s.dao.getReturn(s.r2)!!
        val slip = ReturnReceiptText.lines(env().words, "Sunrise Traders", r2, s.dao.returnItems(s.r2), "S-1", balanceOf(s.dao, s.shazia))
        val total = slip.first { it.kind == ReturnReceiptText.Kind.TOTAL }
        assertEquals(186.67, num(total.text.substringAfterLast(": ")), 0.0)
        assertTrue("a cash refund opens the drawer", ReturnReceiptText.cashOut(r2))
        assertFalse(ReturnReceiptText.cashOut(s.dao.getReturn(s.r1)!!))
    }

    /** F112, F113 and F114: the goods, the reasons, the ways and the voided, each a tally the test works out from the returns it wrote. */
    @Test
    fun theGoodsTheReasonsTheWaysAndTheVoidedAreTheTalliesOfTheSpan() = blocking {
        val s = shop("returns-tallies")
        // Goods: 3 bags of Urea (93.33 + 186.67 = 280.00) and 1 kg of Seed (250.25), the larger worth first.
        val goods = ask(s.dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.RETURN_GOODS))
        assertEquals("two kinds of goods", 2.0, num(goods.figure), 0.0)
        assertEquals(listOf("Urea", "Seed"), goods.rows.map { it.name })
        assertEquals(3.0, num(goods.rows[0].figure), 0.0)
        assertEquals(280.0, num(goods.rows[0].sub), 0.0001)
        assertEquals(1.0, num(goods.rows[1].figure), 0.0)
        assertEquals(250.25, num(goods.rows[1].sub), 0.0001)
        assertTrue(goods.money)

        // Reasons: "Damaged" and "damaged " are one reason, counted twice, worth 93.33 + 186.67; "Wrong item" once, 250.25. The reason shown is the first met, newest first.
        val why = ask(s.dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.RETURN_REASONS))
        assertEquals(3.0, num(why.figure), 0.0)
        assertEquals(listOf(2.0, 280.0), lineNums(why, 0))
        assertEquals("damaged", why.lines[0].substringBefore(":"))
        assertEquals(listOf(1.0, 250.25), lineNums(why, 1))
        assertEquals(3, why.rows.size)
        assertEquals("the rows are the returns, each with its total", listOf(250.25, 186.67, 93.33), why.rows.map { num(it.figure) })

        // Ways: cash twice (100.00 and 250.25), the account once (nothing handed back); the figure is the money that went back.
        val ways = ask(s.dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.RETURN_WAYS))
        assertEquals("what was handed back", 350.25, num(ways.figure), 0.0001)
        assertEquals("3 returns worth 530.25", listOf(3.0, 530.25), lineNums(ways, 0))
        assertEquals("cash: 2 returns, 350.25", listOf(2.0, 350.25), lineNums(ways, 1))
        assertEquals("the account: 1 return, 0 handed back", listOf(1.0, 0.0), lineNums(ways, 2))

        // The voided: R4 only (60.00), no bill was voided.
        val voided = ask(s.dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.VOIDED))
        assertEquals(1.0, num(voided.figure), 0.0)
        assertEquals("no bill voided", listOf(0.0, 0.0), lineNums(voided, 0))
        assertEquals("one return voided, 60.00", listOf(1.0, 60.0), lineNums(voided, 1))
        assertEquals(60.0, num(voided.rows.single().figure), 0.0)
        assertTrue("the reason written is on the row", plain(voided.rows.single().sub).contains("Entered twice"))
    }

    /** Role limits: the count and the names to every role, the money to the owner and a manager; the four other cards are the owner's and a manager's. */
    @Test
    fun aCashierIsToldHowManyReturnsAndNothingInMoneyAndAManagerIsToldAll() = blocking {
        val s = shop("returns-roles")
        Access.signIn(Staff(id = 81, name = "Guest manager", monthlySalary = 1.0, role = Role.MANAGER))
        val manager = ask(s.dao, Hudhud.Ask.Returns())
        assertEquals(530.25, lineNum(manager, 0), 0.0001)
        assertEquals(350.25, ask(s.dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.RETURN_WAYS)).let { num(it.figure) }, 0.0001)
        Access.signOut()

        Access.signIn(Staff(id = 82, name = "Guest cashier", monthlySalary = 1.0, role = Role.CASHIER))
        val cashier = ask(s.dao, Hudhud.Ask.Returns())
        assertEquals("how many came back: told", 3.0, num(cashier.figure), 0.0)
        assertTrue("no worth and no refund line", cashier.lines.isEmpty())
        assertTrue("no row carries a sum", cashier.rows.all { it.figure.isEmpty() })
        assertTrue("no amount anywhere on the card", noAmount(everything(cashier)))
        for (facet in listOf(Hudhud.CounterFacet.RETURN_GOODS, Hudhud.CounterFacet.RETURN_REASONS, Hudhud.CounterFacet.RETURN_WAYS, Hudhud.CounterFacet.VOIDED)) {
            val refused = ask(s.dao, Hudhud.Ask.Counter(facet))
            assertNull("$facet: no figure for a cashier", refused.figure)
            assertTrue("$facet: no row", refused.rows.isEmpty())
            assertTrue("$facet: no amount at all", noAmount(everything(refused)))
        }
        Access.signOut()
    }

    /**
     * BC-1312 (fixed 15 Dec 2026, batch F2). The goods card's worth was quantity x the stored paid rate (93.3333 a bag), added and rounded once; a return's
     * total is rounded at its own end. Bilal brings back one bag of a 3-bag ticket (3 x 100.00 with 20.00 off, 280.00) twice: the two returns are
     * 93.33 + 93.33 = 186.66 and the returns card says so; the goods card said 2 bags worth 186.67. Now each line is worth its own quantity x rate rounded
     * to the paisa and the last line of a return takes what is left of the return's total ([ReturnTallies.goods]). The third bag finishes the ticket and
     * credits the remainder, 280.00 - 186.66 = 93.34: the goods card says 3 bags worth 280.00, the returns card 280.00.
     * Then Shazia's ticket of three goods at 100.00 each less 100.00 (200.00, each paid 66.6667) comes back whole in one return of 200.00: each line alone
     * rounds to 66.67 (200.01 for the three); the last line takes 200.00 - 133.34 = 66.66, so the goods add to 200.00 as the return does.
     */
    @Test
    fun theGoodsWorthIsTheWorthOfTheReturnsThatBroughtThemBack() = blocking {
        val dao = book("returns-bc1312")
        val bilal = dao.insertParty(party("Bilal", "0300 0000003"))
        val urea = dao.insertProduct(product("Urea", "bag"))
        val t = ticket(dao, bilal, "Bilal", now - 5 * hour, listOf(soldLine(urea, "Urea", 3.0, "bag", 100.0)), paid = 280.0, discount = 20.0)
        val bag = dao.saleItems(t).single().id
        back(dao, bilal, "Bilal", t, listOf(retLine(bag, "Urea", 1.0, "bag", 0.0)), SaleReturn.ACCOUNT, 0.0, "Damaged", now - 4 * hour)
        back(dao, bilal, "Bilal", t, listOf(retLine(bag, "Urea", 1.0, "bag", 0.0)), SaleReturn.ACCOUNT, 0.0, "Damaged", now - 3 * hour)
        val returns = ask(dao, Hudhud.Ask.Returns())
        val goods = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.RETURN_GOODS))
        assertEquals("two returns of 93.33", 186.66, lineNum(returns, 0), 0.0001)
        assertEquals("by hand", 186.66, dec("93.33", "93.33"), 0.0)
        assertEquals("the goods card says what the returns say", lineNum(returns, 0), num(goods.rows.single().sub), 0.0001)
        assertEquals(2.0, num(goods.rows.single().figure), 0.0)

        back(dao, bilal, "Bilal", t, listOf(retLine(bag, "Urea", 1.0, "bag", 0.0)), SaleReturn.ACCOUNT, 0.0, "Damaged", now - 2 * hour)
        val third = dao.countedReturnsBetween(dayStart, dayEnd).maxByOrNull { it.timestamp }!!
        assertEquals("the last bag credits what is left: 280.00 - 186.66", dec("280.00", "-186.66"), third.total, 0.0)
        assertEquals(93.34, third.total, 0.0)
        val whole = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.RETURN_GOODS))
        assertEquals(280.0, lineNum(ask(dao, Hudhud.Ask.Returns()), 0), 0.0001)
        assertEquals("3 bags worth the ticket", listOf(3.0, 280.0), listOf(num(whole.rows.single().figure), num(whole.rows.single().sub)))

        // One return of three lines that finishes a ticket: the lines add to the return's total.
        val shazia = dao.insertParty(party("Shazia", "0300 0000004"))
        val seed = dao.insertProduct(product("Seed", "bag"))
        val spray = dao.insertProduct(product("Spray", "bottle"))
        val t2 = ticket(dao, shazia, "Shazia", now - 90 * 60_000L, listOf(soldLine(urea, "Urea", 1.0, "bag", 100.0), soldLine(seed, "Seed", 1.0, "bag", 100.0),
            soldLine(spray, "Spray", 1.0, "bottle", 100.0)), paid = 200.0, discount = 100.0)
        assertEquals(200.0, dao.getSale(t2)!!.grandTotal, 0.0)
        val sold = dao.saleItems(t2).sortedBy { it.id }
        back(dao, shazia, "Shazia", t2, sold.map { retLine(it.id, it.itemName, 1.0, it.unit, 0.0) }, SaleReturn.ACCOUNT, 0.0, "Wrong order", now - hour)
        val all = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.RETURN_GOODS))
        val worth = all.rows.associate { it.name to num(it.sub) }
        assertEquals("Urea: 280.00 from Bilal and one line of Shazia's", 3, all.rows.size)
        assertEquals("the three lines of Shazia's return: 66.67, 66.67 and the remainder 66.66", dec("200.00"),
            dec(dec(worth.getValue("Urea").toString(), "-280.00").toString(), worth.getValue("Seed").toString(), worth.getValue("Spray").toString()), 0.0)
        assertEquals("the goods card adds to the returns card: 280.00 + 200.00", dec("280.00", "200.00"),
            dec(*all.rows.map { num(it.sub).toString() }.toTypedArray()), 0.0)
        assertEquals(480.0, lineNum(ask(dao, Hudhud.Ask.Returns()), 0), 0.0001)
        assertEquals(listOf(66.66, 66.67, 66.67), listOf(dec(worth.getValue("Urea").toString(), "-280.00"), worth.getValue("Seed"), worth.getValue("Spray")).sorted())
    }

    /**
     * BC-1313 (fixed 15 Dec 2026, batch F2). The reasons and the ways cards read the newest 500 returns of the span and the voided card 200 of each kind, and
     * said nothing of it. 702 walk-in returns of 1.00 today, 201 of them voided: 501 finished returns and 201 voided ones. Before: the ways card said 500
     * returns and 500.00 handed back, the voided card 200. Now every count and sum is the SQL's over the whole span; the rows are the newest five.
     */
    @Test
    fun aSpanOfMoreThanFiveHundredReturnsIsCountedWhole() = blocking {
        val dao = book("returns-bc1313")
        val ids = (0 until 702).map { i ->
            back(dao, null, null, null, listOf(retLine(null, "Pin", 1.0, null, 1.0)), PaymentMethod.CASH, 1.0, if (i % 2 == 0) "Small" else " small", now - 2 * hour + i * 1_000L)
        }
        for (id in ids.take(201)) assertTrue(dao.voidReturn(id, "Entered twice"))
        pastTheClock()
        assertEquals(501.0, num(ask(dao, Hudhud.Ask.Returns()).figure), 0.0)
        val ways = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.RETURN_WAYS))
        assertEquals("501.00 handed back", 501.0, num(ways.figure), 0.0001)
        assertEquals("501 returns worth 501.00", listOf(501.0, 501.0), lineNums(ways, 0))
        assertEquals("all in cash", listOf(501.0, 501.0), lineNums(ways, 1))
        assertEquals(2, ways.lines.size)
        val why = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.RETURN_REASONS))
        assertEquals(501.0, num(why.figure), 0.0)
        assertEquals("one reason however it was spaced", 1, why.lines.size)
        assertEquals(listOf(501.0, 501.0), lineNums(why, 0))
        assertEquals("the newest spelling is shown: the last of 702 is i = 701, odd", "small", why.lines[0].substringBefore(":"))
        assertEquals("the rows are the newest five", 5, why.rows.size)
        val voided = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.VOIDED))
        assertEquals(201.0, num(voided.figure), 0.0)
        assertEquals("no bill voided", listOf(0.0, 0.0), lineNums(voided, 0))
        assertEquals("201 returns voided, 201.00", listOf(201.0, 201.0), lineNums(voided, 1))
        assertEquals(5, voided.rows.size)
    }
}
