package com.innovation313.roshankhata.screens

import com.innovation313.roshankhata.data.CounterDraft
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.data.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-087: a half-rung ticket kept as text comes back whole, with its products' own prices. */
class TicketSurvivesKillTest {
    private val urea = Product(id = 1, name = "Urea", nameKey = "urea", normalisedName = "urea", defaultUnit = "bag", salePrice = 1000.0, creditPrice = 1100.0)

    private fun ticket() = CounterDraft().apply {
        setParty(7L, "Kamran")
        add(urea, onHand = 12.0, qty = 2.0)
        addFree("Rope"); lines[1].rate = "50"
        discount = "10%"; note = "Friday"; roundToWhole = true; heldId = 4L; due = 1_800_000_000_000L
        addPayment(PaymentMethod.BANK, 500.0).reference = "991"
    }

    @Test
    fun theTicketComesBackAsTyped() {
        val a = ticket()
        val b = CounterDraft()
        assertTrue(b.restore(a.snapshot()))
        assertEquals(a.snapshot(), b.snapshot())
        assertEquals(a.totals.grandTotal, b.totals.grandTotal, 0.001)
        assertEquals("Kamran", b.partyName)
        assertEquals("991", b.payments[0].reference)
    }

    @Test
    fun aLineIsAtItsOwnPriceOnceTheProductsAreRead() {
        val b = CounterDraft()
        b.restore(ticket().snapshot())
        b.relink(listOf(urea), mapOf(1L to 12.0))
        assertEquals("only the typed item asks for the price permission", listOf("Rope"), b.repriced.map { it.name })
        assertEquals(12.0, b.lines[0].onHand!!, 0.001)
    }

    @Test
    fun whatIsNotAKeptTicketLeavesTheTillAlone() {
        val b = ticket()
        val before = b.snapshot()
        for (bad in listOf(emptyList(), listOf("x"), before.dropLast(1), before.take(5), CounterDraft().snapshot())) assertFalse(b.restore(bad))
        assertEquals(before, b.snapshot())
    }

    @Test
    fun everyLineHasItsOwnKeyAndOnePriceRule() {
        val d = ticket()
        assertNotEquals(d.lines[0].key, d.lines[1].key)
        val creditOnly = urea.copy(salePrice = null)
        assertEquals(1100.0, CounterDraft.priceOf(creditOnly, onAccount = false)!!, 0.001)
        assertEquals(CounterDraft().unitRate(creditOnly), CounterDraft.priceOf(creditOnly, onAccount = false)!!, 0.001)
    }
}
