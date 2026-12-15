// Plan item 5B, batch B7, domain J (loyalty and company schemes): F47 the points a ticket earns and spends (the rule is the book's, loyalty is off
// without it), F101 a customer's points (what he has left, what he earned and spent over a span), F102 who earned most over a span, F103 the
// company schemes (how many run, what was bought towards each, the slab reached, the claim). The points and the schemes' targets and rewards
// are REPORTS (the owner and a manager): a cashier is refused the points and is told no amount of a scheme. NOT RUN where it was written
// (Room needs Gradle): CI's :shared:desktopTest is its first run; a failure names the card, so read AnswerCounterFacts.loyalty,
// AnswerFacts.schemeAnswer and KhataDao.schemePurchased first.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test

/**
 * The book's rule is 2 points for every 100 spent and a point is worth 0.50. Tariq Store buys 1,500.50 (earns 30.01), then 800.00 less a
 * discount of 5.00 that he pays with 10 points (earns 15.90 on the 795.00), then 1,000.00 that is voided (its points go with it); Zubair Mart
 * buys 2,000.00 (earns 40.00). Tariq also has 12.5 points from 40 days ago. Expected figures are worked out in the test, never read from the code.
 */
class AnswerFiguresLoyaltyTest : AnswerFigureBase() {

    private class Points(val dao: KhataDao, val tariq: Long, val zubair: Long, val t1: Long, val t2: Long, val t4: Long)

    private suspend fun ticket(dao: KhataDao, who: Long, at: Long, rate: Double, discount: Double = 0.0, points: Double = 0.0): Long = dao.postSale(
        Sale(partyId = who, timestamp = at, subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, discountAmount = discount),
        listOf(SaleItem(saleId = 0, itemName = "Soap", quantity = 1.0, rate = rate)), emptyList(), pointsUsed = points
    )

    private suspend fun points(name: String, ruleOn: Boolean = true): Points {
        val dao = book(name)
        if (ruleOn) {
            dao.setSetting(BookSettings.LOYALTY_POINTS_PER_100, "2")
            dao.setSetting(BookSettings.LOYALTY_POINT_VALUE, "0.5")
        }
        val tariq = dao.insertParty(party("Tariq Store", "0300 0000001"))
        val zubair = dao.insertParty(party("Zubair Mart", "0300 0000002"))
        val t1 = ticket(dao, tariq, dayStart + hour, 1_500.50)
        val t2 = ticket(dao, tariq, dayStart + 2 * hour, 800.0, discount = 5.0, points = if (ruleOn) 10.0 else 0.0)
        ticket(dao, zubair, dayStart + 3 * hour, 2_000.0)
        val t4 = ticket(dao, tariq, dayStart + 4 * hour, 1_000.0)
        assertTrue(dao.voidSale(t4, "Wrong bill"))
        dao.insertLoyalty(LoyaltyEntry(partyId = tariq, points = 12.5, timestamp = now - 40 * day, note = "Old ticket"))
        return Points(dao, tariq, zubair, t1, t2, t4)
    }

    private fun text(card: AnswerCard): String = buildList {
        card.label?.let { add(it) }
        card.figure?.let { add(it) }
        addAll(card.lines)
        card.rows.forEach { r -> add(r.name); add(r.figure); r.sub?.let { add(it) } }
    }.joinToString("\n")

    // ------------------------------------------------------------------------------------------------ F47 what a ticket earns

    /** F47: a ticket earns points on its grand total by the book's rule, spends what the customer pays with, and a void takes both back. */
    @Test
    fun aTicketEarnsByTheRuleAndSpendsWhatIsPaidInPoints() = blocking {
        val p = points("loyalty-ticket")
        assertEquals("by hand: 1,500.50 x 2 / 100", listOf(30.01), p.dao.loyaltyOfSale(p.t1).map { it.points })
        val second = p.dao.loyaltyOfSale(p.t2)
        assertEquals("ten points spent, then 795.00 x 2 / 100 earned", listOf(-10.0, 15.9), second.map { it.points })
        val receipt = Loyalty.onReceipt(p.dao, p.dao.getSale(p.t2)!!)!!
        assertEquals(10.0, receipt.used, 0.0)
        assertEquals("a point is worth 0.50", 5.0, receipt.usedValue, 0.0)
        assertEquals(15.9, receipt.earned, 0.0)
        assertTrue("a voided ticket's points are binned with it", p.dao.loyaltyOfSale(p.t4).isEmpty())
        assertEquals("Tariq: 30.01 - 10 + 15.90 + 12.5, the voided ticket's 20.00 is not in", dec("30.01", "-10", "15.90", "12.5"), p.dao.loyaltyBalance(p.tariq), 0.0001)
        assertEquals(40.0, p.dao.loyaltyBalance(p.zubair), 0.0001)

        // Loyalty is off without its rule: the same ticket earns nothing.
        val off = points("loyalty-off", ruleOn = false)
        assertTrue(off.dao.loyaltyOfSale(off.t1).isEmpty())
        assertEquals("only the owner-written old row is left", 12.5, off.dao.loyaltyBalance(off.tariq), 0.0)
    }

    // ------------------------------------------------------------------------------------------------ F101 one customer's points

    /** F101: the big figure is what he has left whatever the span; what he earned and spent is over the span asked. */
    @Test
    fun aCustomersPointsLeftAreTheSumOfHisLiveRowsAndTheSpanShowsEarnedAndSpent() = blocking {
        val p = points("loyalty-one")
        val left = dec("30.01", "-10", "15.90", "12.5")
        val all = ask(p.dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.LOYALTY, null, listOf(p.tariq)))
        assertEquals("Tariq Store", all.label)
        assertEquals("the whole book: points left", left, num(all.figure), 0.0001)
        assertEquals("earned over all time: 30.01 + 15.90 + 12.5", dec("30.01", "15.90", "12.5"), lineNum(all, 1), 0.0001)
        assertEquals("spent", 10.0, lineNum(all, 2), 0.0)
        assertEquals("the figure is the balance the counter screen reads", p.dao.loyaltyBalance(p.tariq), num(all.figure), 0.0001)

        val today = ask(p.dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.LOYALTY, VoiceQuestion.Window.TODAY, listOf(p.tariq)))
        assertEquals("points left do not depend on the span", left, num(today.figure), 0.0001)
        assertEquals("earned today: the old row is 40 days back", dec("30.01", "15.90"), lineNum(today, 1), 0.0001)
        assertEquals(10.0, lineNum(today, 2), 0.0)
        assertFalse("a ticket's number written beside its points is never on the card",
            text(all).contains(p.dao.loyaltyOfSale(p.t1).first().note!!))
    }

    // ------------------------------------------------------------------------------------------------ F102 who earned most

    /** F102: over today, most earned first; the voided ticket's points and the old row are out; the figure is the earned and the line the spent. */
    @Test
    fun whoEarnedMostIsTheLiveRowsOfTheSpanMostFirst() = blocking {
        val p = points("loyalty-rank")
        val card = ask(p.dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.LOYALTY, VoiceQuestion.Window.TODAY))
        assertEquals("earned in all: Tariq 45.91 and Zubair 40.00", dec("30.01", "15.90", "40"), num(card.figure), 0.0001)
        assertEquals("spent in all", 10.0, lineNum(card, 0), 0.0)
        assertEquals(listOf("Tariq Store", "Zubair Mart"), card.rows.map { it.name })
        assertEquals(listOf(dec("30.01", "15.90"), 40.0), card.rows.map { num(it.figure) })
        assertEquals(10.0, num(card.rows[0].sub!!.substringAfterLast(": ")), 0.0)

        val empty = ask(book("loyalty-none"), Hudhud.Ask.Counter(Hudhud.CounterFacet.LOYALTY, VoiceQuestion.Window.TODAY))
        assertNull("nothing earned is no figure, never a nought", empty.figure)
    }

    private suspend fun returnWhole(dao: KhataDao, who: Long, sale: Long, at: Long, rate: Double) {
        val line = dao.saleItems(sale).first()
        dao.postReturn(
            SaleReturn(saleId = sale, partyId = who, total = 0.0, reason = "Torn", timestamp = at),
            listOf(SaleReturnItem(returnId = 0, saleItemId = line.id, itemName = "Soap", quantity = 1.0, rate = rate))
        )
    }

    /**
     * BC-1271 (fixed 15 Dec 2026, batch F1): a return takes back the points its ticket earned as a NEGATIVE row, and the card's "Spent" added every
     * negative row. Hamid Bakers earns 20.00 on 1,000.00 and the whole ticket comes back: before the fix the card said earned 20.00, spent 20.00,
     * though he never spent a point. Now: earned 20.00, spent nought, taken back by the return 20.00; the balance (nought) was always right.
     */
    @Test
    fun aReturnsClawBackIsNotPointsTheCustomerSpent() = blocking {
        val dao = book("loyalty-return")
        dao.setSetting(BookSettings.LOYALTY_POINTS_PER_100, "2")
        dao.setSetting(BookSettings.LOYALTY_POINT_VALUE, "0.5")
        val hamid = dao.insertParty(party("Hamid Bakers", "0300 0000003"))
        val sale = ticket(dao, hamid, dayStart + hour, 1_000.0)
        returnWhole(dao, hamid, sale, dayStart + 2 * hour, 1_000.0)
        assertEquals(0.0, dao.loyaltyBalance(hamid), 0.0001)
        val card = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.LOYALTY, VoiceQuestion.Window.TODAY, listOf(hamid)))
        val e = env()
        assertEquals("points left", 0.0, num(card.figure), 0.0)
        assertEquals("earned: 1,000.00 x 2 / 100", 20.0, lineNum(card, 1), 0.0)
        assertEquals("he never spent a point", 0.0, lineNum(card, 2), 0.0)
        assertTrue("the claw-back has its own words: ${card.lines}", card.lines[3].startsWith(e.getString(W.hudhud_l_points_taken_back) + ":"))
        assertEquals("taken back by the return", 20.0, lineNum(card, 3), 0.0)
        assertEquals("nothing given back: no line for it", 4, card.lines.size)
    }

    /**
     * BC-1271, the other half of a return: points SPENT on a ticket come back to the customer when it is returned, as a POSITIVE row that the card
     * read as points earned. Ali Store has 12.5 old points, buys 1,000.00 less 5.00 paid with 10 points (earns 995.00 x 2 / 100 = 19.90) and returns
     * the whole ticket: 19.90 is taken back, 10.00 given back. By hand: earned 12.5 + 19.90 = 32.40 (before the fix 42.40), spent 10.00 (before:
     * 29.90), taken back 19.90, given back 10.00; left 32.40 - 10.00 - 19.90 + 10.00 = 12.50. Who earned most shows the same split.
     */
    @Test
    fun pointsGivenBackByAReturnAreNotPointsEarned() = blocking {
        val dao = book("loyalty-return-spent")
        dao.setSetting(BookSettings.LOYALTY_POINTS_PER_100, "2")
        dao.setSetting(BookSettings.LOYALTY_POINT_VALUE, "0.5")
        val ali = dao.insertParty(party("Ali Store", "0300 0000006"))
        dao.insertLoyalty(LoyaltyEntry(partyId = ali, points = 12.5, timestamp = dayStart + 10, note = "Old ticket"))
        val sale = ticket(dao, ali, dayStart + hour, 1_000.0, discount = 5.0, points = 10.0)
        returnWhole(dao, ali, sale, dayStart + 2 * hour, 1_000.0)
        val left = dec("12.5", "-10", "19.90", "-19.90", "10")
        assertEquals("by hand: 12.50", 12.5, left, 0.0001)
        assertEquals(left, dao.loyaltyBalance(ali), 0.0001)
        val e = env()
        val card = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.LOYALTY, VoiceQuestion.Window.TODAY, listOf(ali)))
        assertEquals(left, num(card.figure), 0.0001)
        assertEquals("earned: the old 12.5 and the ticket's 19.90", dec("12.5", "19.90"), lineNum(card, 1), 0.0001)
        assertEquals("spent on the ticket", 10.0, lineNum(card, 2), 0.0)
        assertTrue(card.lines[3].startsWith(e.getString(W.hudhud_l_points_taken_back) + ":"))
        assertEquals("taken back by the return", 19.9, lineNum(card, 3), 0.0001)
        assertTrue(card.lines[4].startsWith(e.getString(W.hudhud_l_points_given_back) + ":"))
        assertEquals("given back by the return", 10.0, lineNum(card, 4), 0.0)
        assertEquals("the four parts add to what is left", left,
            dec(lineNum(card, 1).toString(), (-lineNum(card, 2)).toString(), (-lineNum(card, 3)).toString(), lineNum(card, 4).toString()), 0.0001)

        // The reprinted receipt of the ticket (both counters print through Loyalty.onReceipt): its own points, not its return's.
        val receipt = Loyalty.onReceipt(dao, dao.getSale(sale)!!)!!
        assertEquals("points used on the ticket (before the fix: 29.90, the claw-back added)", 10.0, receipt.used, 0.0)
        assertEquals("worth 10 x 0.50 (before: 14.95, a wrong discount split)", 5.0, receipt.usedValue, 0.0)
        assertEquals("earned on it (before: 29.90, the given-back added)", 19.9, receipt.earned, 0.0001)
        assertEquals("his points now", left, receipt.balance, 0.0001)

        val rank = ask(dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.LOYALTY, VoiceQuestion.Window.TODAY))
        assertEquals("earned in all", dec("12.5", "19.90"), num(rank.figure), 0.0001)
        assertEquals("spent in all", 10.0, lineNum(rank, 0), 0.0)
        assertEquals("taken back in all", 19.9, lineNum(rank, 1), 0.0001)
        assertEquals("given back in all", 10.0, lineNum(rank, 2), 0.0)
        assertEquals(listOf("Ali Store"), rank.rows.map { it.name })
        assertEquals(dec("12.5", "19.90"), num(rank.rows[0].figure), 0.0001)
        assertTrue("his row says what a return took back: ${rank.rows[0].sub}", rank.rows[0].sub!!.contains(e.getString(W.hudhud_l_points_taken_back)))
    }

    /**
     * OPEN FAULT (BC-1270, low, kept as a repro): the points read ([KhataDao.pointMovesBetween], [KhataDao.getPartyName]) does not ask the
     * customer's bin flag, so a customer sent to the recycle bin with live points is still named in "who earned most" and his points are
     * in its figure. The rows exist only by live sync or a merge (a customer with a posted ticket is never binned): invented, Imtiaz Cloth
     * with 40.00 points written by a merge, then binned.
     */
    @Ignore("BC-1270: a binned customer's points are in the ranking")
    @Test
    fun aBinnedCustomerIsNotInTheRankingOfPoints() = blocking {
        val p = points("loyalty-binned")
        val imtiaz = p.dao.insertParty(party("Imtiaz Cloth", "0300 0000004"))
        p.dao.insertLoyalty(LoyaltyEntry(partyId = imtiaz, points = 40.0, timestamp = dayStart + 5 * hour, note = "Merged"))
        p.dao.softDeleteParties(listOf(imtiaz), now)
        val card = ask(p.dao, Hudhud.Ask.Counter(Hudhud.CounterFacet.LOYALTY, VoiceQuestion.Window.TODAY))
        assertEquals(listOf("Tariq Store", "Zubair Mart"), card.rows.map { it.name })
        assertEquals(dec("30.01", "15.90", "40"), num(card.figure), 0.0001)
    }

    // ------------------------------------------------------------------------------------------------ the roles

    /** The points are REPORTS: a manager is told them, a cashier is refused with no figure, no name and no number. */
    @Test
    fun aCashierIsRefusedThePoints() = blocking {
        val p = points("loyalty-roles")
        val asks = listOf(
            Hudhud.Ask.Counter(Hudhud.CounterFacet.LOYALTY, VoiceQuestion.Window.TODAY),
            Hudhud.Ask.Counter(Hudhud.CounterFacet.LOYALTY, null, listOf(p.tariq))
        )
        Access.signIn(Staff(id = 93, name = "Guest manager", monthlySalary = 1.0, role = Role.MANAGER))
        for (a in asks) assertTrue("a manager holds REPORTS: $a", ask(p.dao, a).figure != null)
        Access.signIn(Staff(id = 94, name = "Guest cashier", monthlySalary = 1.0, role = Role.CASHIER))
        for (a in asks) {
            val card = ask(p.dao, a)
            assertNull("no figure: $a", card.figure)
            assertTrue("no rows: $a", card.rows.isEmpty())
            assertEquals(listOf(env().getString(W.hudhud_owner_only)), card.lines)
            assertFalse(text(card).contains("Tariq"))
        }
        Access.signOut()
    }

    // ------------------------------------------------------------------------------------------------ F103 the company schemes

    private class Schemes(val dao: KhataDao, val running: Long, val claimed: Long, val missed: Long, val start: Long, val end: Long)

    /**
     * Greenfield Agro's running scheme (by value, 1% from 100,000.00 and 2% from 200,000.00) from the first moment of last month to the last
     * millisecond of this month: bills of its goods for 50,000.00 on the first moment, 60,000.00 on the last millisecond and 8,000.00 from a
     * supplier who is then binned (the owner's rule keeps a binned supplier's goods in a scheme), and out of it: 25,000.00 a millisecond before,
     * 4,000.00 a millisecond after, 10,000.00 of another company's goods and 5,000.00 on a bill that was deleted. An old scheme the company paid
     * (claim received 1,234.50) and one that ended with the target missed.
     */
    private suspend fun schemes(name: String): Schemes {
        val dao = book(name)
        val start = monthEdge(-1)
        val end = monthEdge(1) - 1
        val nadeem = dao.insertParty(party("Nadeem Seeds", "0300 0000001", customer = false))
        val rashid = dao.insertParty(party("Rashid Traders", "0300 0000002", customer = false))
        val urea = dao.insertProduct(product("Urea 50kg", "bag").copy(company = "Greenfield Agro"))
        val other = dao.insertProduct(product("Seed 5kg", "bag").copy(company = "Other Seeds"))
        suspend fun bill(who: Long, on: Long, productId: Long, name: String, qty: Double, rate: Double): Long {
            dao.insertSupplierBill(null, SupplierBill(partyId = who, totalAmount = qty * rate, billDate = on, isPaidInFull = true, createdAt = on),
                listOf(BillItem(billId = 0, productId = productId, productName = name, quantity = qty, unit = "bag", rate = rate)))
            return dao.latestBillId()
        }
        bill(rashid, start, urea, "Urea 50kg", 100.0, 500.0)
        bill(rashid, end, urea, "Urea 50kg", 60.0, 1_000.0)
        bill(nadeem, start + day, urea, "Urea 50kg", 16.0, 500.0)
        bill(rashid, start - 1, urea, "Urea 50kg", 50.0, 500.0)
        bill(rashid, end + 1, urea, "Urea 50kg", 8.0, 500.0)
        bill(rashid, start + 2 * day, other, "Seed 5kg", 20.0, 500.0)
        dao.deleteSupplierBill(bill(rashid, start + 3 * day, urea, "Urea 50kg", 10.0, 500.0), now)
        dao.softDeleteParties(listOf(nadeem), now)
        val running = dao.saveScheme(Scheme(name = "Rabi booster", company = "Greenfield Agro", startDate = start, endDate = end, measure = SchemeMath.BY_VALUE,
            rewardKind = SchemeMath.PERCENT, target1 = 100_000.0, reward1 = 1.0, target2 = 200_000.0, reward2 = 2.0))
        val claimed = dao.saveScheme(Scheme(name = "Kharif 2025", company = "Greenfield Agro", startDate = now - 400 * day, endDate = now - 370 * day,
            measure = SchemeMath.BY_VALUE, rewardKind = SchemeMath.AMOUNT, target1 = 50_000.0, reward1 = 1_234.5, claimedAmount = 1_234.5, claimedAt = now - 360 * day))
        val missed = dao.saveScheme(Scheme(name = "Winter push", company = "Greenfield Agro", startDate = now - 200 * day, endDate = now - 170 * day,
            measure = SchemeMath.BY_VALUE, rewardKind = SchemeMath.PERCENT, target1 = 1_000_000.0, reward1 = 3.0))
        return Schemes(dao, running, claimed, missed, start, end)
    }

    /** F103: what was bought towards a scheme is its live bills of its company's goods within its days, both ends in; the slab reached follows. */
    @Test
    fun aSchemesPurchasesAreTheLiveBillsOfItsCompanyWithinItsDays() = blocking {
        val s = schemes("schemes-card")
        val bought = dec("50000", "60000", "8000")
        assertEquals("by hand: 50,000.00 + 60,000.00 + 8,000.00", 118_000.0, bought, 0.0)
        // The Schemes screen's own read (SchemesActivity / SchemesPane): the same query, then SchemeMath.
        val scheme = s.dao.observeSchemes().first().first { it.id == s.running }
        val screen = s.dao.schemePurchased(true, scheme.startDate, scheme.endDate, scheme.partyId, scheme.company, scheme.unit)
        assertEquals(bought, screen, 0.0001)
        val progress = SchemeMath.progress(scheme, screen)
        assertEquals("the first slab is reached: 1% of 118,000.00", 1_180.0, progress.earned!!, 0.0001)
        assertEquals("82,000.00 more for the second", 82_000.0, progress.toNext!!, 0.0001)

        val card = ask(s.dao, Hudhud.Ask.Paper(Hudhud.PaperOf.SCHEMES))
        assertEquals("one scheme is running", 1.0, num(card.figure), 0.0)
        val boughtLine = card.lines.first { it.startsWith(env().getString(W.scheme_bought, "").trim().substringBefore(":")) }
        assertEquals("the card's bought so far is the screen's", bought, nums(boughtLine)[0], 0.0001)
        assertEquals(listOf("Rabi booster", "Kharif 2025", "Winter push"), card.rows.map { it.name })
        assertEquals(env().getString(W.scheme_status_running), card.rows[0].figure)
        assertEquals(env().getString(W.scheme_status_claimed, AnswerBook.money(1_234.5)), card.rows[1].figure)
        assertEquals(env().getString(W.scheme_status_missed), card.rows[2].figure)
        assertTrue("the slabs: targets and rewards", card.lines.any { nums(it).containsAll(listOf(100_000.0, 1.0)) })
    }

    /** A manager sees the amounts of a scheme; a cashier is told which run and for how long, and no target, reward, purchase or claim. */
    @Test
    fun aCashierIsToldNoAmountOfAScheme() = blocking {
        val s = schemes("schemes-roles")
        val amounts = listOf("118,000", "100,000", "200,000", "1,234", "1,180", "82,000")
        Access.signIn(Staff(id = 95, name = "Guest manager", monthlySalary = 1.0, role = Role.MANAGER))
        val manager = text(ask(s.dao, Hudhud.Ask.Paper(Hudhud.PaperOf.SCHEMES)))
        assertTrue("the control: a manager is told the purchases and the targets", manager.contains("118,000") && manager.contains("100,000"))
        Access.signIn(Staff(id = 96, name = "Guest cashier", monthlySalary = 1.0, role = Role.CASHIER))
        val card = ask(s.dao, Hudhud.Ask.Paper(Hudhud.PaperOf.SCHEMES))
        assertEquals("how many run is not money", 1.0, num(card.figure), 0.0)
        assertEquals("Rabi booster", card.lines.first { it.contains("Rabi") })
        for (a in amounts) assertFalse("a cashier is not told $a", text(card).contains(a))
        assertEquals("a running scheme says it runs", env().getString(W.scheme_status_running), card.rows[0].figure)
        assertEquals("an ended one says nothing of its claim or its miss", listOf("", ""), card.rows.drop(1).map { it.figure })
        Access.signOut()
        assertEquals(3, s.dao.observeSchemes().first().size)
    }
}
