package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * From the sentence to the figure (23 Dec 2026, BC-2683 to BC-2690): one everyday question of each topic is said to the engine over a small
 * invented book with crowded names ("Sale Point", "Kharcha", "Urea Wala"), its reading is answered by [AnswerBook], and the figure on the
 * card is the figure the topic's own screen works out (the same function or the screen's list), never one this test copies from the card.
 */
class BusinessAnswersBookTest : AnswerFigureBase() {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private class Shop(val dao: KhataDao, val kamran: Long, val bilal: Long, val nadeem: Long, val urea: Long, val rashid: Long)

    private suspend fun shop(): Shop {
        val dao = book("business")
        val kamran = dao.insertParty(party("Kamran Ali", "0300 0000001"))
        val bilal = dao.insertParty(party("Bilal Ahmad", "0300 0000002"))
        val nadeem = dao.insertParty(party("Nadeem Traders", "0300 0000003", customer = false))
        for (n in listOf("Sale Point", "Kharcha", "Urea Wala", "Cash Customer", "Kal Wala", "Paisa Bhai", "Haan Ji", "Total", "Munafa")) dao.insertParty(party(n))
        val urea = dao.insertProduct(product("Urea", "bag", level = 50.0, cost = 4000.0).copy(salePrice = 4600.0))
        dao.insertProduct(product("DAP", "bag", cost = 9000.0).copy(salePrice = 9800.0))
        val b = dao.insertBill(SupplierBill(partyId = nadeem, billNumber = "B-1", totalAmount = 80_000.0, billDate = now - 5 * day, createdAt = now - 5 * day))
        dao.insertBillItem(BillItem(billId = b, productName = "Urea", quantity = 20.0, unit = "bag", rate = 4000.0, productId = urea))
        entry(dao, kamran, 9200.0, true, now - 2 * hour, items = listOf(line(urea, "Urea", 2.0, "bag", 4600.0)))
        entry(dao, kamran, 1500.0, false, now - hour)
        entry(dao, bilal, 4600.0, true, dayStart - 3 * hour, items = listOf(line(urea, "Urea", 1.0, "bag", 4600.0)))
        entry(dao, bilal, 700.0, false, dayStart - 2 * hour)
        entry(dao, nadeem, 80_000.0, false, now - 5 * day)
        dao.insertCashEntry(CashEntry(amount = 350.0, isIncome = false, category = "Chai", timestamp = now - hour))
        dao.insertCashEntry(CashEntry(amount = 900.0, isIncome = false, category = "Bijli", timestamp = dayStart - hour))
        dao.insertCheque(Cheque(partyId = kamran, amount = 2500.0, isReceived = true, chequeNumber = "100001", bankName = "Test Bank", dueDate = now + 3 * day, createdAt = now))
        dao.insertPlan(PaymentPlan(partyId = bilal, totalAmount = 6000.0, installmentAmount = 2000.0, nextDueDate = now + 5 * day, createdAt = now - day))
        val rashid = dao.insertStaff(Staff(name = "Rashid Mehmood", monthlySalary = 30_000.0))
        return Shop(dao, kamran, bilal, nadeem, urea, rashid)
    }

    private suspend fun said(s: Shop, heard: String, talk: HudhudDialogue.State = HudhudDialogue.State()): Pair<Hudhud.Ask, AnswerCard> {
        val names = s.dao.partiesWithBalanceOnce().map { Hudhud.Name(it.id, it.name) }
        val goods = s.dao.productsOnce().map { Hudhud.Name(it.id, it.name) }
        val staff = s.dao.observeStaff().first().map { Hudhud.Name(it.id, it.name) }
        val a = HudhudDialogue.read(heard, names, HudhudRealPages.forApp("ur-Latn"), "ur-Latn", goods, staff, talk)
        return a to ask(s.dao, a)
    }

    @Test
    fun `each topic's sentence shows its own screen's figure`() = blocking {
        val s = shop()
        val d = s.dao
        suspend fun figure(heard: String, screen: Double?) {
            val (a, card) = said(s, heard)
            assertEquals("$heard -> $a", screen!!, num(card.figure), 0.0001)
        }
        suspend fun balance(id: Long) = kotlin.math.abs(d.partiesWithBalanceOnce().first { it.id == id }.balance)
        figure("aaj kitni sale hui", d.salesTotalBetween(dayStart, now + 1))
        figure("haan ji aaj ki sale batao", d.salesTotalBetween(dayStart, now + 1))
        figure("kal kitni sale hui thi", d.salesTotalBetween(dayStart - day, dayStart))
        figure("Kamran Ali ka hisab", balance(s.kamran))
        figure("Nadeem Traders ko kitna dena hai", balance(s.nadeem))
        figure("logon se total kitna lena hai", d.partiesWithBalanceOnce().filter { it.balance > 0 }.sumOf { it.balance })
        figure("mujhe total kitna dena hai", -d.partiesWithBalanceOnce().filter { it.balance < 0 }.sumOf { it.balance })
        figure("urea kitne ki hai", d.productsOnce().first { it.id == s.urea }.salePrice!!)
        figure("urea kitni bachi hai", Stock.of(d).first { it.productId == s.urea }.onHand)
        figure("urea ka purchase rate", d.productsOnce().first { it.id == s.urea }.costPrice!!)
        figure("aaj kitni wasooli hui", 1500.0)
        figure("kitne cheque pare hain", d.pendingChequesOnce().size.toDouble())
        figure("kitne mulazim hain", d.observeStaff().first().size.toDouble())
        figure("kitne gahak hain mere", d.partiesWithBalanceOnce().count { it.isCustomer }.toDouble())
        val (a, spent) = said(s, "aaj kitna kharcha hua")
        assertEquals("$a", 350.0, lineNum(spent, 2), 0.0001)
        val (y, yesterday) = said(s, "kal kitna kharch hua tha")
        assertEquals("$y", 900.0, lineNum(yesterday, 2), 0.0001)
    }

    /** The answer after "aur": the measure said, over the days of the answer before; the product just told. */
    @Test
    fun `a follow-up keeps the days and the product of the answer before`() = blocking {
        val s = shop()
        val sale = HudhudDialogue.after(HudhudDialogue.State(), Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), false, 1L)
        val (a, profit) = said(s, "aur munafa?", sale)
        assertEquals(Hudhud.Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.TODAY), a)
        assertEquals(num(ask(s.dao, Hudhud.Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.TODAY)).figure), num(profit.figure), 0.0001)
        val rate = HudhudDialogue.after(HudhudDialogue.State(), Hudhud.Ask.Goods(listOf(s.urea), Hudhud.GoodsFacet.PRICE), false, 1L)
        val (g, left) = said(s, "kitni pari hai", rate)
        assertEquals("$g", Stock.of(s.dao).first { it.productId == s.urea }.onHand!!, num(left.figure), 0.0001)
    }

    /** An entry said opens a draft alone: the man, the side and the amount said, and the book holds what it held. */
    @Test
    fun `an entry said writes nothing`() = blocking {
        val s = shop()
        val before = s.dao.partiesWithBalanceOnce().map { it.id to it.balance }
        val (gave, card) = said(s, "Kamran Ali ko 500 diye")
        assertEquals(Hudhud.Ask.Entry(500.0, true, listOf(s.kamran), listOf("kamran", "ali")), gave)
        assertTrue("the draft carries the amount", card.openWith != null)
        assertEquals(before, s.dao.partiesWithBalanceOnce().map { it.id to it.balance })
    }
}
