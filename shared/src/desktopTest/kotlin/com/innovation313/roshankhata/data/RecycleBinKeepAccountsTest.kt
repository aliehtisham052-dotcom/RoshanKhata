package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/**
 * D54 (the owner, 3 Dec 2026) on a real book: the bin's own sweep ([binSweep], both platforms) never takes a deleted
 * account or any entry under it, however old; a single entry still goes after its 30 days; restore and Delete forever
 * work as before. [RecycleBinRule] is the oracle: every binned entry is kept exactly when the rule says the sweep may
 * not take it. Made-up names and figures. Needs Room: runs on CI (desktopTest), not in the shared harness.
 */
class RecycleBinKeepAccountsTest {
    private val day = RecycleBinRule.DAY_MS
    private val now = 1_800_000_000_000L

    private fun <T> withBook(block: suspend (KhataDao) -> T): T {
        val dir = Files.createTempDirectory("rk-bin-keep").toFile()
        val db = DesktopDatabase.open(dir.resolve("khata.db"))
        return try {
            runBlocking { block(db.khataDao()) }
        } finally {
            db.close()
            dir.deleteRecursively()
        }
    }

    private suspend fun KhataDao.entry(party: Long, amount: Double, given: Boolean = true): Long =
        insertEntryWithItems(LedgerEntry(partyId = party, amount = amount, isGiven = given, entryNumber = "", timestamp = now - 500 * day), emptyList())

    /** What the rule says of each binned entry, read before the sweep. */
    private suspend fun KhataDao.expectations(ids: List<Long>, cutoff: Long): Map<Long, Boolean> = ids.associateWith { id ->
        val e = getEntry(id)!!
        val p = getParty(e.partyId)!!
        val held = RecycleBinRule.entryHeld(e.deletedAt, p.isDeleted, p.deletedAt)
        !(e.isDeleted && RecycleBinRule.sweepMay(held, e.deletedAt, cutoff))
    }

    @Test
    fun `a deleted account and its entries outlive the sweep, a single old entry does not`() = withBook { dao ->
        val gone = dao.insertParty(Party(name = "Test Customer Nadeem", phone = null, isCustomer = true))
        val a1 = dao.entry(gone, 5_000.0)
        val a2 = dao.entry(gone, 1_500.0, given = false)
        val earlier = dao.entry(gone, 700.0)
        // Deleted on its own 410 days ago, then the whole account 400 days ago.
        dao.softDeleteEntry(earlier, now = now - 410 * day)
        assertTrue(dao.softDeleteParties(listOf(gone), now = now - 400 * day).isEmpty())

        val live = dao.insertParty(Party(name = "Test Customer Waseem", phone = null, isCustomer = true))
        val old = dao.entry(live, 300.0)
        val young = dao.entry(live, 200.0)
        val kept = dao.entry(live, 100.0)
        dao.softDeleteEntry(old, now = now - 40 * day)
        dao.softDeleteEntry(young, now = now - 5 * day)

        val cutoff = RecycleBinRule.cutoff(now)
        val all = listOf(a1, a2, earlier, old, young, kept)
        val expected = dao.expectations(all, cutoff)
        assertEquals(RecycleBinRule.Held.WITH_ACCOUNT, RecycleBinRule.entryHeld(dao.getEntry(a1)!!.deletedAt, true, dao.getParty(gone)!!.deletedAt))
        assertEquals(RecycleBinRule.Held.EARLIER_UNDER_ACCOUNT, RecycleBinRule.entryHeld(dao.getEntry(earlier)!!.deletedAt, true, dao.getParty(gone)!!.deletedAt))

        dao.binSweep(cutoff, kindsDue = true)

        for (id in all) assertEquals("entry $id kept as the rule says", expected.getValue(id), dao.getEntry(id) != null)
        assertNotNull("the account stays in the bin", dao.getParty(gone))
        assertTrue(dao.getParty(gone)!!.isDeleted)
        // The sweep keeps all three of his entries, the one deleted on its own 410 days ago included (D54).
        for (id in listOf(a1, a2, earlier)) assertNotNull("entry $id of the binned account outlives the sweep", dao.getEntry(id))
        // What the bin SHOWS for him is what a restore gives (BC-1273, 15 Dec 2026, batch F1): the two entries binned with him. The 700.00
        // deleted on its own earlier stays in the bin when he is restored (restoreEntriesOfParty matches his deletedAt), so it is kept, not
        // counted. Before BC-1273 this test read 3 and 4,200.00 (the old rule that summed every entry).
        assertEquals(2, dao.binnedPartyEntryCount(gone))
        assertEquals(5_000.0 - 1_500.0, dao.binnedPartyBalance(gone), 0.001)
        assertNull("a single entry past its 30 days goes", dao.getEntry(old))
        assertNotNull("a single entry inside its 30 days stays", dao.getEntry(young))
        assertEquals(listOf(gone), dao.observeDeletedParties().first().map { it.id })

        // A sweep years later, many times over, still takes nothing of the account.
        repeat(3) { dao.binSweep(RecycleBinRule.cutoff(now + 3_650 * day), kindsDue = true) }
        for (id in listOf(a1, a2, earlier)) assertNotNull("entry $id still kept ten years on", dao.getEntry(id))
        assertEquals(2, dao.binnedPartyEntryCount(gone))
        assertEquals(5_000.0 - 1_500.0, dao.binnedPartyBalance(gone), 0.001)
    }

    @Test
    fun `restore after the sweep brings the account back with what was deleted with it`() = withBook { dao ->
        val p = dao.insertParty(Party(name = "Test Supplier Kamran", phone = null, isCustomer = false))
        val with = dao.entry(p, 2_000.0, given = false)
        val earlier = dao.entry(p, 250.0, given = false)
        dao.softDeleteEntry(earlier, now = now - 100 * day)
        dao.softDeleteParties(listOf(p), now = now - 90 * day)
        dao.binSweep(RecycleBinRule.cutoff(now), kindsDue = true)

        assertTrue(dao.restoreFromBin(BinTable.PARTIES, p, dao.getParty(p)!!.deletedAt))
        assertFalse(dao.getParty(p)!!.isDeleted)
        assertFalse("deleted with the account: back with it", dao.getEntry(with)!!.isDeleted)
        // Restore is unchanged: the entry deleted on its own earlier stays in the bin as a single entry.
        assertTrue(dao.getEntry(earlier)!!.isDeleted)
        assertEquals(listOf(earlier), dao.observeDeletedEntries().first().map { it.id })
    }

    @Test
    fun `Delete forever still takes the account and every entry under it`() = withBook { dao ->
        val p = dao.insertParty(Party(name = "Test Customer Saleem", phone = null, isCustomer = true))
        val with = dao.entry(p, 900.0)
        val earlier = dao.entry(p, 100.0)
        dao.softDeleteEntry(earlier, now = now - 50 * day)
        dao.softDeleteParties(listOf(p), now = now - 45 * day)
        assertTrue(dao.purgeFromBin(BinTable.PARTIES, p))
        assertNull(dao.getParty(p))
        assertNull(dao.getEntry(with))
        assertNull(dao.getEntry(earlier))
    }

    @Test
    fun `a binned account's cheque is not swept with the other kinds`() = withBook { dao ->
        val p = dao.insertParty(Party(name = "Test Customer Arif", phone = null, isCustomer = true))
        val cheque = dao.insertCheque(Cheque(partyId = p, amount = 1_000.0, isReceived = true, dueDate = 1L))
        dao.softDeleteCheque(cheque, now = now - 200 * day)
        dao.softDeleteParties(listOf(p), now = now - 100 * day)
        dao.binSweep(RecycleBinRule.cutoff(now), kindsDue = true)
        assertNotNull(dao.getCheque(cheque))
        assertNotNull(dao.getParty(p))
    }
}
