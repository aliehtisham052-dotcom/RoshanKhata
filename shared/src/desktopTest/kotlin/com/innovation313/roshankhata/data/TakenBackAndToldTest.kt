package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Writes that left no row in Who did what (BC-2503), the bin's figures in one read (BC-2504), and a goods bill that was a payment day (BC-2505). */
class TakenBackAndToldTest {

    private suspend fun bill(dao: KhataDao, party: Long, amount: Double, at: Long): Long {
        dao.insertSupplierBill(
            LedgerEntry(partyId = party, amount = amount, isGiven = false, entryNumber = "", timestamp = at),
            SupplierBill(partyId = party, totalAmount = amount, billDate = at, dueDate = null, isPaidInFull = false, createdAt = at),
            listOf(BillItem(billId = 0, productName = "Demo Seed", quantity = 1.0, unit = "bag", rate = amount))
        )
        return dao.latestBillId()
    }

    @Test
    fun `a bill's line taken off and a season changed are written down`() = moneyBook { dao, _ ->
        val supplier = dao.party("Test Supplier Co.", customer = false)
        val id = bill(dao, supplier, 500.0, MONEY_DAY)
        val line = dao.billItems(id).single().id
        assertTrue(dao.removeBillItemAudited(line))
        assertTrue(dao.billItems(id).none { !it.isDeleted })
        assertFalse("a second click writes nothing", dao.removeBillItemAudited(line))
        val rows = dao.auditInOrder().filter { it.action == AuditAction.BILL_LINE_REMOVED }
        assertEquals(listOf(Triple("supplier_bills", id as Long?, "Demo Seed" as String?)), rows.map { Triple(it.refTable, it.refId, it.detail) })

        val entry = dao.gave(dao.party("Kamran Test"), 100.0)
        dao.setEntrySeasonAudited(entry, "RABI-2026")
        assertEquals("RABI-2026", dao.getEntry(entry)!!.season)
        assertEquals("season", dao.auditInOrder().last { it.action == AuditAction.ENTRY_EDITED && it.refId == entry }.detail)
    }

    @Test
    fun `the bin's one read gives every account what the two reads gave it`() = moneyBook { dao, _ ->
        val a = dao.party("Kamran Test"); val b = dao.party("Hina Test"); val c = dao.party("Empty Test"); val live = dao.party("Live Test")
        dao.gave(a, 5_000.0); dao.got(a, 1_000.0)
        val gone = dao.gave(a, 250.0); dao.softDeleteEntry(gone, MONEY_DAY + 5)
        dao.got(b, 70.0); dao.gave(live, 9.0)
        for (p in listOf(a, b, c)) dao.softDeleteParties(listOf(p), MONEY_DAY + 1_000 + p)
        val all = dao.binnedPartyFigures().associateBy { it.partyId }
        for (p in listOf(a, b, c)) {
            assertEquals(dao.binnedPartyBalance(p), all[p]?.balance ?: 0.0, 0.0)
            assertEquals(dao.binnedPartyEntryCount(p), all[p]?.entryCount ?: 0)
        }
        assertEquals("4,000 in two entries: the one deleted before stays out", BinnedPartyFigures(a, 4_000.0, 2), all[a])
        assertNull("a live account is not the bin's", all[live])
    }

    @Test
    fun `goods bought from him on a bill are no payment day`() = moneyBook { dao, _ ->
        val day = 24L * 60 * 60 * 1000
        val him = dao.party("Kamran Test")
        dao.gave(him, 10_000.0, at = MONEY_DAY)
        // Money every 30 days; a goods bill ten days after the first.
        for (n in 1..3) dao.got(him, 1_000.0, at = MONEY_DAY + n * 30 * day)
        bill(dao, him, 500.0, MONEY_DAY + 40 * day)
        val points = LedgerLines.of(dao, listOf(him))
        assertEquals("the bill's row is marked, his money is not", listOf(500.0), points.filter { it.isBill }.map { it.amount })
        assertEquals(dao.billEntryIdsOf(him), points.filter { it.isBill }.map { it.id })
        val now = MONEY_DAY + 100 * day
        assertEquals(30, PaymentHabit.forAll(points, now).getValue(him).typicalDays)
        assertEquals("with the bill counted the gaps were 10, 20 and 30", 20, PaymentHabit.forAll(points.map { it.copy(isBill = false) }, now).getValue(him).typicalDays)
        assertEquals("the days he paid", 3, PaymentRadar.book(points).payments.size)
        assertEquals("what he owes still counts it", 6_500.0, PaymentRadar.book(points).balance, 0.0)
        // All of it repaid by a bill: no measure of his pace.
        val her = dao.party("Hina Test")
        dao.gave(her, 800.0, at = MONEY_DAY)
        bill(dao, her, 800.0, MONEY_DAY + 9 * day)
        assertEquals(emptyList<Int>(), PaymentRadar.book(LedgerLines.of(dao, listOf(her))).repaidDays)
        assertTrue("and a reminder still waits for her money", PaymentRequest.lastGotAt(LedgerLines.of(dao, listOf(her))).isEmpty())
    }
}
