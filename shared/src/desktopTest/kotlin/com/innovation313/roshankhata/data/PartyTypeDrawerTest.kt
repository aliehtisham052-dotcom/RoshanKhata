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
 * And the other way (BC-1578, the owner, 22 Dec 2026): what a customer paid stays in the drawer once he is a supplier.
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
    fun `a customer turned supplier leaves the drawer of days already closed as it was`() = withBook { dao ->
        val day = 24L * 60 * 60 * 1000
        val at = System.currentTimeMillis() - 10 * day
        val zahid = dao.insertParty(Party(name = "Test Customer Zahid", phone = null, isCustomer = true))
        val cash = dao.insertEntryNumbered(LedgerEntry(partyId = zahid, amount = 700.0, isGiven = false, entryNumber = "", timestamp = at, paymentMethod = PaymentMethod.CASH))
        val bank = dao.insertEntryNumbered(LedgerEntry(partyId = zahid, amount = 1_200.0, isGiven = false, entryNumber = "", timestamp = at, paymentMethod = PaymentMethod.BANK))
        // The cash of a cash sale to him, goods he brought back, and a payment with no way of paying written.
        val (_, sale) = dao.insertEntryWithItemsPaidNow(LedgerEntry(partyId = zahid, amount = 300.0, isGiven = true, entryNumber = "", timestamp = at, rateType = RateType.CASH), emptyList())
        val back = dao.insertEntryWithItems(LedgerEntry(partyId = zahid, amount = 150.0, isGiven = false, entryNumber = "", timestamp = at),
            listOf(EntryItem(entryId = 0, itemName = "Demo Bag", quantity = 1.0, rate = 150.0)))
        val unsaid = dao.insertEntryNumbered(LedgerEntry(partyId = zahid, amount = 90.0, isGiven = false, entryNumber = "", timestamp = at))
        // In the bin when his type changes; put back later it must read right too.
        val binned = dao.insertEntryNumbered(LedgerEntry(partyId = zahid, amount = 60.0, isGiven = false, entryNumber = "", timestamp = at, paymentMethod = PaymentMethod.CASH))
        dao.softDeleteEntry(binned)
        val closed = DayClose(day = DayCloseMath.dayOf(at), opening = 0.0, cashIn = 1_000.0, cashOut = 0.0, counted = 1_000.0, closedAt = at + 1)
        dao.saveDayCloseRow(closed)

        suspend fun drawer() = dao.khataCashBetween(false, at - day, at + day)
        val balance = dao.liveBalance(zahid)
        assertEquals("before: 700 + 300", 1_000.0, drawer(), 0.0)
        assertEquals("money received: 700 + 1,200 + 300 + 90", 2_290.0, dao.customerReceivedBetween(at - day, at + day), 0.0)

        assertEquals("the four payments and the one in the bin", 5, dao.changePartyType(zahid, toCustomer = false, user = "Owner"))
        // Before the fix this was 0: Rs 1,000 gone from a day already counted.
        assertEquals("after: the same", 1_000.0, drawer(), 0.0)
        assertEquals("the day report's cash in is the closed count's", closed.cashIn, ZReport.compute(dao, at - day, at + day).khataCashIn, 0.0)
        assertEquals("his balance does not move", balance, dao.liveBalance(zahid), 0.0)
        assertEquals(PaymentMethod.CASH, dao.getEntry(cash)!!.paymentMethod)
        for (id in listOf(cash, bank, sale!!, unsaid)) assertEquals(EntryKind.PAID, dao.getEntry(id)!!.entryKind)
        // Before 23 Dec 2026 (BC-2900) this was 0: his 2,290 left "received" of its day.
        assertEquals("money received stays received", 2_290.0, dao.customerReceivedBetween(at - day, at + day), 0.0)
        assertEquals("goods of his that came back stay a sale taken back (BC-2624)", EntryKind.SOLD, dao.getEntry(back)!!.entryKind)
        dao.restoreEntry(binned)
        assertEquals("put back from the bin it is in the drawer", 1_060.0, drawer(), 0.0)
        val kinds = dao.auditInOrder().filter { it.action == AuditAction.ENTRY_KIND_CHANGED }
        assertEquals(5, kinds.size)
        assertTrue(kinds.all { it.user == "Owner" && it.detail == "NORMAL>PAID" })

        // And a customer again: the same drawer, and what he paid is money received from a customer as before.
        assertEquals(0, dao.changePartyType(zahid, toCustomer = true, user = "Owner"))
        assertEquals(1_060.0, drawer(), 0.0)
        assertEquals(2_350.0, dao.customerReceivedBetween(at - day, at + day), 0.0)
        assertEquals(2_350.0, dao.customerReceivedByPartyBetween(at - day, at + day).sumOf { it.total }, 0.0)
    }

    @Test
    fun `the shift's own cash and a restored backup say the same`() = withBook { dao ->
        val at = System.currentTimeMillis() - 5_000
        val zahid = dao.insertParty(Party(name = "Test Customer Zahid", isCustomer = true))
        dao.insertEntryNumbered(LedgerEntry(partyId = zahid, amount = 700.0, isGiven = false, entryNumber = "", timestamp = at, paymentMethod = PaymentMethod.CASH, createdBy = "Cashier"))
        assertEquals(700.0, dao.khataCashBy("Cashier", false, at - 1, at + 1), 0.0)
        dao.changePartyType(zahid, toCustomer = false, user = null)
        assertEquals(700.0, dao.khataCashBy("Cashier", false, at - 1, at + 1), 0.0)
        val out = java.io.StringWriter()
        BackupCodec.exportTo(dao, "Shop", org.json.JSONObject(), out)
        val copy = BackupCodec.parseText(out.toString()).second!!
        withBook { there ->
            BackupCodec.restoreLedger(there, copy)
            assertEquals(false, there.getParty(zahid)!!.isCustomer)
            assertEquals(700.0, there.khataCashBetween(false, at - 1, at + 1), 0.0)
        }
    }

    private suspend fun copyOf(dao: KhataDao): BackupCodec.ParsedBackup {
        val out = java.io.StringWriter()
        BackupCodec.exportTo(dao, "Shop", org.json.JSONObject(), out)
        return BackupCodec.parseText(out.toString()).second!!
    }

    @Test
    fun `a merge brings his later cash in as money, whichever book changed him`() = withBook { pc ->
        val at = System.currentTimeMillis() - 5_000
        val zahid = pc.insertParty(Party(name = "Test Customer Zahid", isCustomer = true))
        pc.insertEntryNumbered(LedgerEntry(partyId = zahid, amount = 700.0, isGiven = false, entryNumber = "", timestamp = at, paymentMethod = PaymentMethod.CASH))
        val morning = copyOf(pc)
        withBook { phone ->
            BackupCodec.restoreLedger(phone, morning)
            pc.changePartyType(zahid, toCustomer = false, user = null)
            // The phone still has him as a customer and takes 250 more in cash.
            phone.insertEntryNumbered(LedgerEntry(partyId = zahid, amount = 250.0, isGiven = false, entryNumber = "", timestamp = at + 10, paymentMethod = PaymentMethod.CASH))
            pc.mergeBook(copyOf(phone), "Shop")
            assertEquals("700 + 250", 950.0, pc.khataCashBetween(false, at - 1, at + 100), 0.0)
            assertEquals(false, pc.partiesWithBalanceOnce().single().isCustomer)
        }
        withBook { phone ->
            // The other way: a supplier there took goods on credit (a stale Cash on it), a customer here.
            BackupCodec.restoreLedger(phone, copyOf(pc))
            pc.changePartyType(zahid, toCustomer = true, user = null)
            phone.insertEntryNumbered(LedgerEntry(partyId = zahid, amount = 5_000.0, isGiven = false, entryNumber = "", timestamp = at + 20, paymentMethod = PaymentMethod.CASH))
            pc.mergeBook(copyOf(phone), "Shop")
            assertEquals("goods on credit are not cash", 950.0, pc.khataCashBetween(false, at - 1, at + 100), 0.0)
        }
    }

    @Test
    fun `live sync - cash taken on the other device before it heard stays in the drawer on both`() = runBlocking {
        for (phoneFirst in listOf(true, false)) {
            val dir = Files.createTempDirectory("rk-type-sync").toFile()
            val a = DesktopDatabase.open(dir.resolve("a.db")); val b = DesktopDatabase.open(dir.resolve("b.db"))
            try {
                val ia = LiveSync.enable(a.syncSql(), install = "install-a", name = "A")
                val ib = LiveSync.enable(b.syncSql(), install = "install-b", name = "B", adopt = ia.book to ia.key)
                LiveSync.putPeer(b.syncSql(), ia.device, name = "A", sent = 0, recv = 0)
                LiveSync.putPeer(a.syncSql(), ib.device, name = "B", sent = 0, recv = 0)
                suspend fun send(from: KhataDatabase, to: KhataDatabase, you: String) {
                    val p = LiveSync.state(from.syncSql()).peers.first { it.device == you }
                    assertTrue(LiveSync.applyFrom(to.syncSql(), LiveSync.export(from.syncSql(), p.sent), theirAck = p.recv) is LiveSync.Applied.Done)
                }
                suspend fun rounds() = repeat(3) { if (phoneFirst) { send(a, b, ib.device); send(b, a, ia.device) } else { send(b, a, ia.device); send(a, b, ib.device) } }
                val at = System.currentTimeMillis() - 5_000
                val zahid = a.khataDao().insertParty(Party(name = "Test Customer Zahid", isCustomer = true))
                a.khataDao().insertEntryNumbered(LedgerEntry(partyId = zahid, amount = 700.0, isGiven = false, entryNumber = "", timestamp = at, paymentMethod = PaymentMethod.CASH))
                rounds()
                a.khataDao().changePartyType(zahid, toCustomer = false, user = null)
                b.khataDao().insertEntryNumbered(LedgerEntry(partyId = b.khataDao().allPartiesForBackup().single().id, amount = 250.0, isGiven = false, entryNumber = "", timestamp = at + 10, paymentMethod = PaymentMethod.CASH))
                rounds()
                for (db in listOf(a, b)) {
                    assertEquals(false, db.khataDao().allPartiesForBackup().single().isCustomer)
                    assertEquals("A first $phoneFirst: 700 + 250", 950.0, db.khataDao().khataCashBetween(false, at - 1, at + 100), 0.0)
                    assertTrue("nothing to ask the owner", LiveSync.conflicts(db.syncSql()).isEmpty())
                }
                assertEquals(LiveSync.fingerprint(a.syncSql()), LiveSync.fingerprint(b.syncSql()))
            } finally { a.close(); b.close(); dir.deleteRecursively() }
        }
    }
}
