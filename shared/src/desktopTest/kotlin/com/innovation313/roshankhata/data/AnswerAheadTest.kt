package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Forecast and recommendation answers (master plan v2 track E, 19 Dec 2026) against a real book: every figure on the card is the
 * engine's own, read through the very function its screen uses (Automations.collect for Follow-up, Automations.reorder and firstOrder
 * for Orders, PaymentRadar.read for the Radar); a forecast says "Estimate" in its own line, and with no window the card says no date
 * can be estimated and shows none; a cashier learns none of it; the draft opens only by its button. Invented names and amounts only.
 */
class AnswerAheadTest : AnswerFigureBase() {

    private fun plain(s: String?) = s.orEmpty().filter { Character.getType(it) != Character.FORMAT.toInt() }

    private fun cashier() {
        Access.switchCounterMode(true)
        Access.signIn(Staff(id = 1, name = "Hamid Khan", monthlySalary = 1.0, role = Role.CASHIER))
    }

    private class Book(val dao: KhataDao, val supplier: Long, val due: Long, val quiet: Long, val spray: Long)

    /** 25 bottles from a supplier 40 days ago (low level 10); 18 sold on credit to a customer whose promised day was yesterday. */
    private suspend fun seed(name: String): Book {
        val dao = book(name)
        val supplier = dao.insertParty(party("Zubair Traders", customer = false))
        val due = dao.insertParty(party("Adnan Aslam", "0300 0000001").copy(harvestPromise = now - day))
        val quiet = dao.insertParty(party("Bilal Ahmad", "0300 0000002"))
        val spray = dao.insertProduct(product("Test Spray", "bottle", level = 10.0))
        dao.insertSupplierBill(
            null, SupplierBill(partyId = supplier, billDate = now - 40 * day, totalAmount = 0.0),
            listOf(BillItem(billId = 0, productName = "Test Spray", quantity = 25.0, unit = "bottle", rate = 700.0, productId = spray))
        )
        entry(dao, due, 18_000.0, given = true, at = now - hour, items = listOf(line(spray, "Test Spray", 18.0, "bottle", 1_000.0)))
        entry(dao, quiet, 2_500.0, given = true, at = now - 3 * day)
        return Book(dao, supplier, due, quiet, spray)
    }

    // RV1 4.4 (19 Dec 2026, the lead's choice): "kis se paise maangun?" and "pehle kis se paise maangun?" get ONE list — the chase
    // list of Advise(CHASE), dues by age — so the two near-identical questions never show two different lists. Follow-up's own day list
    // stays on its screen (the card's Open).
    @Test fun `whom to remind - the very card of whom to chase first`() = blocking {
        val b = seed("remind")
        val card = ask(b.dao, Ask.Remind)
        val chase = ask(b.dao, Ask.Advise(Hudhud.AdviseOf.CHASE))
        assertEquals(chase.label, card.label)
        assertEquals(chase.lines, card.lines)
        assertEquals(chase.rows.map { it.partyId to it.figure }, card.rows.map { it.partyId to it.figure })
        assertEquals(chase.open, card.open)
        assertNull("nothing opened by itself", card.openParty)
    }

    @Test fun `nobody to chase is the chase card's own state`() = blocking {
        val dao = book("remind-none")
        val card = ask(dao, Ask.Remind)
        val chase = ask(dao, Ask.Advise(Hudhud.AdviseOf.CHASE))
        assertEquals(chase.lines, card.lines)
        assertTrue(card.rows.isEmpty())
    }

    @Test fun `what to order - the Orders button's own lines, quantities byte-identical, an estimate said so`() = blocking {
        val b = seed("reorder")
        val e = env()
        val card = ask(b.dao, Ask.Reorder())
        val engine = Automations.reorder(b.dao, now)
        assertEquals(1, engine.size)
        assertEquals(engine.map { it.name }, card.rows.map { it.name })
        assertEquals(engine.map { Format.qty(it.qty, it.unit) }, card.rows.map { it.figure })
        assertEquals(listOf("Zubair Traders"), card.rows.map { it.sub })
        assertTrue(plain(card.label).contains("estimate"))
        assertTrue(plain(card.lines.single()).startsWith("Estimate for the next 30 days"))
        // The one offer is the draft, and its words ask.
        assertEquals(Ask.Reorder(draft = true), AnswerBook.offerFor(e, Ask.Reorder(), card.options))
        assertEquals("Shall I show the order draft?", AnswerBook.offerText(e, Ask.Reorder(), Ask.Reorder(draft = true)))
        // The low shelf offers the order list.
        val low = Ask.Status(Hudhud.StatusOf.LOW_STOCK)
        assertEquals(Ask.Reorder(), AnswerBook.offerFor(e, low, ask(b.dao, low).options))
    }

    @Test fun `the draft - the first order as the button makes it, opened only by its button`() = blocking {
        val b = seed("draft")
        val card = ask(b.dao, Ask.Reorder(draft = true))
        val (supplier, picked) = Automations.firstOrder(Automations.reorder(b.dao, now))
        assertEquals(b.supplier, supplier)
        assertEquals(picked.map { Format.qty(it.qty, it.unit) }, card.rows.map { it.figure })
        assertTrue(plain(card.label).endsWith("Zubair Traders"))
        assertEquals(ScreenId.ORDERS, card.open)
        assertEquals(OpenWith.LowOrder, card.openWith)
        assertEquals(W.hudhud_draft_open, card.openLabel)
        assertNull(card.openParty)
        assertTrue(card.options.isEmpty())
    }

    @Test fun `nothing to order once an open order carries it`() = blocking {
        val b = seed("ordered")
        val lines = Automations.reorder(b.dao, now)
        b.dao.saveOrder(PurchaseOrder(partyId = b.supplier), lines.map {
            PurchaseOrderItem(orderId = 0, productId = it.productId, itemName = it.name, quantity = it.qty, unit = it.unit ?: "")
        })
        val card = ask(b.dao, Ask.Reorder())
        assertEquals(env().getString(W.hudhud_reorder_none), card.lines.single())
        assertTrue(card.rows.isEmpty())
    }

    @Test fun `when he pays - the Radar's window as an estimate, or no date at all`() = blocking {
        val dao = book("radar")
        // Pays on the 5th of three months running, and owes now: the Radar has a window.
        val steady = dao.insertParty(party("Kamran Ali", "0300 0000003"))
        for (m in -4..-1) entry(dao, steady, 3_000.0, given = true, at = monthEdge(m) + 2 * hour)
        for (m in -3..-1) entry(dao, steady, 3_000.0, given = false, at = monthEdge(m) + 4 * day + 2 * hour)
        // One credit and nothing paid back: no history to estimate from.
        val fresh = dao.insertParty(party("Naveed Iqbal", "0300 0000004"))
        entry(dao, fresh, 1_500.0, given = true, at = now - 2 * day)
        val e = env()
        for (id in listOf(steady, fresh)) {
            val card = ask(dao, Ask.WhenPays(listOf(id)))
            val r = PaymentRadar.read(LedgerLines.of(dao, listOf(id)), now, e.radarShopDays(dao), dao.getParty(id)?.harvestPromise,
                PromiseLog.of(dao.promiseLog(id)))
            val first = plain(card.lines.first())
            if (r.nextFrom != null && r.nextTo != null) {
                assertEquals(plain(e.getString(W.hudhud_andaza_pay, DateWords.format("d MMM", r.nextFrom!!), DateWords.format("d MMM", r.nextTo!!))), first)
                assertTrue(first.startsWith("Estimate:"))
                assertTrue(plain(card.spoken!!(e)).contains("Estimate:"))
            } else {
                assertEquals(plain(e.getString(W.hudhud_andaza_none)), first)
                assertFalse("no date is made up", Regex("\\d").containsMatchIn(first))
                assertFalse(plain(card.spoken!!(e)).contains("Estimate:"))
            }
        }
        assertNotNull("the steady payer has a window", PaymentRadar.read(LedgerLines.of(dao, listOf(steady)), now, null).nextFrom)
        assertNull("one credit is no history", PaymentRadar.read(LedgerLines.of(dao, listOf(fresh)), now, null).nextFrom)
    }

    @Test fun `a cashier learns none of it`() = blocking {
        val b = seed("roles")
        cashier()
        for (a in listOf(Ask.Remind, Ask.Reorder(), Ask.Reorder(draft = true), Ask.WhenPays(listOf(b.due)))) {
            val card = ask(b.dao, a)
            assertEquals("$a", env().getString(W.hudhud_owner_only), card.lines.single())
            assertTrue("$a", card.rows.isEmpty())
            assertNull("$a", card.openWith)
        }
        // Nor is any of it offered to him.
        assertNull(AnswerBook.offerFor(env(), Ask.Status(Hudhud.StatusOf.LOW_STOCK), emptyList()))
        assertFalse(AnswerBook.next(env(), Ask.Status(Hudhud.StatusOf.LOW_STOCK)).any { it is Ask.Reorder })
    }

    @Test fun `the promises read is the book's own`() = blocking {
        val b = seed("promises")
        assertTrue(b.dao.observePromises().first().any { it.partyId == b.due })
    }
}
