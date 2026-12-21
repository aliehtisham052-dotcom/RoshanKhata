package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/**
 * 21 Dec 2026 review, L1 (BC-1577): before 8 Nov a supplier's "I got" was stored as Cash by the form's old default (the
 * C2 cause). The drawer counts an "I got" as cash for a customer, or for a supplier only when it is MONEY, so turning
 * such a supplier into a customer pulled every old goods "I got" into the cash-in of days already closed.
 * [KhataDao.changePartyType] clears that stale method, in the type change's own transaction, with its rows in Who did
 * what. Money test, written before the fix: the drawer's October cash-in is shown before and after. Invented figures.
 */
class PartyTypeDrawerTest {

    private fun withBook(block: suspend (KhataDao) -> Unit) = runBlocking {
        val dir = Files.createTempDirectory("rk-party-type").toFile()
        val db = DesktopDatabase.open(dir.resolve("khata.db"))
        try { block(db.khataDao()) } finally { db.close(); dir.deleteRecursively() }
    }

    @Test
    fun `turning supplier Rafiq Seeds into a customer leaves October's drawer as it was`() = withBook { dao ->
        val day = 24L * 60 * 60 * 1000
        val october = System.currentTimeMillis() - 60 * day
        val from = october - day
        val to = october + 10 * day
        val rafiq = dao.insertParty(Party(name = "Rafiq Seeds", phone = null, isCustomer = false))
        // Three goods "I got" rows from before 8 Nov, stored as Cash by the old default: Rs 45,000 in all.
        for ((i, amount) in listOf(20_000.0, 15_000.0, 10_000.0).withIndex()) {
            dao.insertEntryNumbered(LedgerEntry(partyId = rafiq, amount = amount, isGiven = false, entryNumber = "",
                timestamp = october + i * day, paymentMethod = PaymentMethod.CASH))
        }
        // Real cash he handed back (MONEY): in the drawer before and after.
        val back = dao.insertEntryNumbered(LedgerEntry(partyId = rafiq, amount = 2_500.0, isGiven = false, entryNumber = "",
            timestamp = october + 4 * day, paymentMethod = PaymentMethod.CASH, entryKind = EntryKind.MONEY))
        // Cash taken with a cash sale to him (the paired "I got"): genuine cash, kept as it is.
        val (sale, got) = dao.insertEntryWithItemsPaidNow(LedgerEntry(partyId = rafiq, amount = 1_000.0, isGiven = true,
            entryNumber = "", timestamp = october + 5 * day, rateType = RateType.CASH), emptyList())

        val before = dao.khataCashBetween(false, from, to)
        assertEquals("as a supplier: the money handed back only", 2_500.0, before, 0.001)

        val cleared = dao.changePartyType(rafiq, toCustomer = true, user = "Owner")
        assertEquals("the three stale goods rows", 3, cleared)
        assertTrue(dao.getParty(rafiq)!!.isCustomer)

        val after = dao.khataCashBetween(false, from, to)
        // Without the fix this was 2,500 + 45,000 + 1,000 = 48,500: October's cash-in rose by Rs 45,000.
        assertEquals("as a customer: the same 2,500 plus the sale's own cash", 3_500.0, after, 0.001)
        assertEquals(PaymentMethod.CASH, dao.getEntry(back)!!.paymentMethod)
        assertEquals(PaymentMethod.CASH, dao.getEntry(got!!)!!.paymentMethod)
        assertTrue(sale > 0)

        val audit = dao.auditInOrder()
        assertEquals(1, audit.count { it.action == AuditAction.PARTY_TYPE_CHANGED && it.refId == rafiq && it.detail == "customer" })
        assertEquals(3, audit.count { it.action == AuditAction.ENTRY_EDITED && it.user == "Owner" })

        // Asked again with the type he already has: nothing changes, nothing written.
        assertNull(dao.changePartyType(rafiq, toCustomer = true, user = "Owner"))
    }

    @Test
    fun `a customer turned supplier keeps his rows as they are`() = withBook { dao ->
        val c = dao.insertParty(Party(name = "Test Customer Zahid", phone = null, isCustomer = true))
        val paid = dao.insertEntryNumbered(LedgerEntry(partyId = c, amount = 700.0, isGiven = false, entryNumber = "",
            paymentMethod = PaymentMethod.CASH))
        assertEquals(0, dao.changePartyType(c, toCustomer = false, user = null))
        assertEquals(PaymentMethod.CASH, dao.getEntry(paid)!!.paymentMethod)
    }
}
