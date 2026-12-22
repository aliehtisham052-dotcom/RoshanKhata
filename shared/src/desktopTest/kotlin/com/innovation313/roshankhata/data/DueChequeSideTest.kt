package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Test

/** The shop's own cheques are not ready to bank (P2-22), and suppliers are not customers (P2-23, 22 Dec 2026). */
class DueChequeSideTest {

    @Test
    fun `received and issued apart`() = moneyBook { dao, _ ->
        val c = dao.party("Kamran Test"); val s = dao.party("Nayab Seeds", customer = false)
        suspend fun cheque(p: Long, received: Boolean, due: Long) = dao.insertChequeAudited(Cheque(partyId = p, amount = 100.0, isReceived = received, dueDate = due))
        assertEquals(DueCheques(0, 0), dao.observeDueCheques(MONEY_DAY).first())
        cheque(c, true, MONEY_DAY); cheque(c, true, MONEY_DAY - 5); cheque(s, false, MONEY_DAY); cheque(s, false, MONEY_DAY + 1)
        assertEquals(DueCheques(received = 2, issued = 1), dao.observeDueCheques(MONEY_DAY).first())
        assertEquals("the old count is their sum", 3, dao.observeDueChequeCount(MONEY_DAY).first())
    }

    @Test
    fun `three customers and two suppliers`() = moneyBook { dao, _ ->
        assertEquals(PeopleCount(0, 0), dao.peopleInReport(0, MONEY_DAY))
        for (i in 1..3) dao.party("Customer $i").let { dao.gave(it, 10.0); dao.got(it, 5.0) }
        for (i in 1..2) dao.got(dao.party("Supplier $i", customer = false), 10.0)
        dao.gave(dao.party("Later"), 10.0, MONEY_DAY + 1)
        assertEquals(PeopleCount(customers = 3, suppliers = 2), dao.peopleInReport(0, MONEY_DAY))
    }
}
