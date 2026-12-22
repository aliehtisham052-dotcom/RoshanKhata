package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.DuplicateDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A customer and a supplier of one name stay two accounts (the owner, 22 Dec 2026, H7-03), and closed days' cash with them (H4-07). */
class MergeMixedTypeDrawerTest {

    @Test
    fun `they are not made one, and the drawer stays`() = moneyBook { dao, _ ->
        val s = dao.party("Nayab Seeds", customer = false)
        val c = dao.party("Nayab Seeds")
        for (a in listOf(20_000.0, 10_000.0)) dao.insertEntryNumbered(LedgerEntry(partyId = s, amount = a, isGiven = false, entryNumber = "", timestamp = MONEY_DAY, paymentMethod = PaymentMethod.CASH))
        dao.got(c, 4_000.0, method = PaymentMethod.CASH)
        suspend fun cashIn() = dao.khataCashBetween(false, MONEY_DAY - 1, MONEY_DAY + 1)
        assertEquals(4_000.0, cashIn(), 0.0)
        assertEquals(0, dao.mergeParties(listOf(s), c))
        assertEquals(0, dao.mergeParties(listOf(c), s))
        assertFalse(dao.mergeParty(s, c))
        assertEquals(4_000.0, cashIn(), 0.0)
        assertEquals(listOf(-30_000.0, -4_000.0), listOf(dao.liveBalance(s), dao.liveBalance(c)))
        assertTrue(dao.auditInOrder().none { it.action == AuditAction.PARTY_MERGED || it.action == AuditAction.PARTY_TYPE_CHANGED })
    }

    @Test
    fun `of a mixed list only his own kind is folded in`() = moneyBook { dao, _ ->
        val kept = dao.party("Kamran"); val twin = dao.party("Kamran"); val supplier = dao.party("Kamran", customer = false)
        dao.gave(twin, 700.0); dao.got(supplier, 900.0)
        assertEquals(1, dao.mergeParties(listOf(twin, supplier), kept))
        assertEquals(700.0, dao.liveBalance(kept), 0.0)
        assertFalse(dao.getParty(supplier)!!.isDeleted)
        assertEquals(-900.0, dao.liveBalance(supplier), 0.0)
    }

    @Test
    fun `the duplicates page never puts the two in one group`() {
        fun one(id: Long, customer: Boolean, phone: String? = "0300 1234567") = DuplicateDetector.Candidate(id, "Kamran", phone, customer, 0.0)
        assertEquals(emptyList<DuplicateDetector.Group>(), DuplicateDetector.find(listOf(one(1, true), one(2, false))))
        assertEquals(listOf(listOf(1L, 3L)), DuplicateDetector.find(listOf(one(1, true), one(2, false), one(3, true))).map { g -> g.members.map { it.partyId } })
    }
}
