package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.DuplicateDetector
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.file.Files

/** A customer and a supplier of one name are two accounts, on every way that could join them (H7-03; the owner, 22 Dec 2026). */
class TwoKindsStayTwoTest {

    private fun two(block: suspend (KhataDao, KhataDao) -> Unit) = runBlocking {
        val dir = Files.createTempDirectory("rk-kinds").toFile()
        val a = DesktopDatabase.open(dir.resolve("a.db")); val b = DesktopDatabase.open(dir.resolve("b.db"))
        try { block(a.khataDao(), b.khataDao()) } finally { a.close(); b.close(); dir.deleteRecursively() }
    }

    private suspend fun copyOf(dao: KhataDao): BackupCodec.ParsedBackup {
        val out = java.io.StringWriter()
        BackupCodec.exportTo(dao, "Al-Noor", org.json.JSONObject(), out)
        return BackupCodec.parseText(out.toString()).second!!
    }

    private suspend fun gave(dao: KhataDao, party: Long, amount: Double) =
        dao.insertEntryNumbered(LedgerEntry(partyId = party, amount = amount, isGiven = true, entryNumber = "", timestamp = 1_000L))

    private suspend fun start(pc: KhataDao, phone: KhataDao) {
        gave(pc, pc.insertParty(Party(name = "Hina")), 1.0)
        BackupCodec.restoreLedger(phone, copyOf(pc))
    }

    @Test fun `a customer and a supplier of one name stay two after a merge`() = two { pc, phone ->
        start(pc, phone)
        gave(pc, pc.insertParty(Party(name = "Nayab", isCustomer = true)), 2_000.0)
        gave(phone, phone.insertParty(Party(name = "Nayab", isCustomer = false)), 5_000.0)
        pc.mergeBook(copyOf(phone), "Al-Noor")
        assertEquals(listOf(false to 5_000.0, true to 2_000.0), pc.partiesWithBalanceOnce().filter { it.name == "Nayab" }.map { it.isCustomer to it.balance }.sortedBy { it.first })
    }

    @Test fun `two new customers of one name and one row number stay two`() = two { pc, phone ->
        start(pc, phone)
        gave(pc, pc.insertParty(Party(name = "Aslam", phone = "0300 1234567")), 2_000.0)
        gave(phone, phone.insertParty(Party(name = "Aslam", phone = "0300 1234568")), 5_000.0)
        pc.mergeBook(copyOf(phone), "Al-Noor")
        assertEquals(listOf(2_000.0, 5_000.0), pc.partiesWithBalanceOnce().filter { it.name == "Aslam" }.map { it.balance }.sorted())
    }

    @Test fun `a customer made a supplier on one device is still himself`() = two { pc, phone ->
        start(pc, phone)
        val there = phone.partiesWithBalanceOnce().single().id
        phone.changePartyType(there, toCustomer = false)
        gave(phone, there, 10.0)
        pc.mergeBook(copyOf(phone), "Al-Noor")
        assertEquals(11.0, pc.partiesWithBalanceOnce().single().balance, 0.0)
    }

    @Test fun `no screen offers the two kinds as one, and the book refuses it`() = two { pc, _ ->
        val c = pc.insertParty(Party(name = "Nayab", phone = "0300 1234567"))
        val s = pc.insertParty(Party(name = "Nayab", phone = "0300 1234567", isCustomer = false))
        val c2 = pc.insertParty(Party(name = "Nayab"))
        fun cand(id: Long, phone: String?, customer: Boolean) = DuplicateDetector.Candidate(id, "Nayab", phone, customer, 0.0)
        val groups = DuplicateDetector.find(listOf(cand(c, "0300 1234567", true), cand(s, "0300 1234567", false), cand(c2, null, true)))
        assertEquals(listOf(setOf(c, c2)), groups.map { g -> g.members.map { it.partyId }.toSet() })
        for ((lose, keep) in listOf(c to s, s to c)) assertEquals(0, pc.mergeParties(listOf(lose), keep))
        assertEquals("an account that is not there", 0, pc.mergeParties(listOf(c), 999L) + pc.mergeParties(listOf(999L), c))
        assertEquals("nothing moved", 3, pc.partiesWithBalanceOnce().size)
        assertEquals(s, pc.findSupplierByName(" nayab ")!!.id)
        assertNull(pc.findSupplierByName("Hina"))
    }
}
