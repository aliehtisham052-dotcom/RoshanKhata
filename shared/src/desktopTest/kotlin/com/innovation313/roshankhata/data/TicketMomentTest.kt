package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the computer's kept ticket stands on (BC-2202, CounterJournal): a ticket written to the book carries the moment the
 * counter took it, so one found on the disk after a power cut is known to be a sale, or a held bill, already.
 */
class TicketMomentTest {
    private fun draft() = CounterDraft().apply { addFree("Test Item").rate = "120"; addPayment(PaymentMethod.CASH, 120.0) }

    @Test
    fun `a sale is found by its ticket's moment, and by no other`() = moneyBook { dao, _ ->
        val ticket = draft().snapshot(createdBy = null, now = MONEY_DAY)
        assertTrue(dao.salesBetween(ticket.now, ticket.now + 1).isEmpty())
        val id = Counter.post(dao, ticket)
        assertEquals(id, dao.salesBetween(ticket.now, ticket.now + 1).single().id)
        assertTrue(dao.salesBetween(ticket.now + 1, ticket.now + 2).isEmpty())
    }

    @Test
    fun `a held bill keeps it too`() = moneyBook { dao, _ ->
        val ticket = Counter.holdTicket(draft())
        val id = Counter.hold(dao, ticket)
        assertEquals(id, dao.heldSalesOnce().single { it.timestamp == ticket.now }.id)
    }
}
