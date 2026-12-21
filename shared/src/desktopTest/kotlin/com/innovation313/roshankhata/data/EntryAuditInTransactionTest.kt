package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/**
 * 21 Dec 2026 review, L3 (BC-1576): a khata entry's row in Who did what was written by the screen as a second call after
 * the entry's own transaction; a process killed between the two left the entry with no row. The audited DAO writes put
 * both in one transaction. The "kill between" is played by an audit insert that fails (a trigger, RestoreFailsSafeTest's
 * way): the entry must not stay without its row. Invented names and figures.
 */
class EntryAuditInTransactionTest {

    private fun withBook(block: suspend (KhataDatabase, KhataDao) -> Unit) = runBlocking {
        val dir = Files.createTempDirectory("rk-entry-audit").toFile()
        val db = DesktopDatabase.open(dir.resolve("khata.db"))
        try { block(db, db.khataDao()) } finally { db.close(); dir.deleteRecursively() }
    }

    private suspend fun KhataDao.rows(action: String) = auditInOrder().filter { it.action == action }

    @Test
    fun `add, edit, undo of cash and advice each write their row`() = withBook { _, dao ->
        val party = dao.insertParty(Party(name = "Test Customer Bilal", phone = null, isCustomer = true))
        val sale = LedgerEntry(partyId = party, amount = 1_200.0, isGiven = true, entryNumber = "", rateType = RateType.CASH)
        val (id, gotId) = dao.insertEntryWithItemsAudited(sale, listOf(EntryItem(entryId = 0, itemName = "Urea", quantity = 2.0, rate = 600.0)), paidNow = true)
        assertTrue("the cash I got is paired", gotId != null)
        assertEquals(listOf(id), dao.rows(AuditAction.ENTRY_ADDED).map { it.refId })
        assertEquals("1,200.00", dao.rows(AuditAction.ENTRY_ADDED).single().detail)

        val stored = dao.getEntry(id)!!
        assertTrue(dao.updateEntryWithItemsAudited(stored.copy(note = "two bags"), dao.itemsOfEntry(id)))
        assertEquals(listOf(id), dao.rows(AuditAction.ENTRY_EDITED).map { it.refId })

        val line = dao.itemsOfEntry(id).single()
        dao.setLineAdviceAudited(line.id, id, "wheat", "aphid", "1 bag/acre")
        assertEquals(2, dao.rows(AuditAction.ENTRY_EDITED).size)

        dao.undoCashForSaleAudited(id, gotId!!, 1_200.0)
        assertNull("the I got is gone for good", dao.getEntry(gotId))
        assertEquals(listOf(gotId), dao.rows(AuditAction.ENTRY_DELETED).map { it.refId })
    }

    @Test
    fun `an edit of a binned entry brings nothing back and writes no row`() = withBook { _, dao ->
        val party = dao.insertParty(Party(name = "Test Customer Nadia", phone = null, isCustomer = true))
        val (id, _) = dao.insertEntryWithItemsAudited(LedgerEntry(partyId = party, amount = 300.0, isGiven = true, entryNumber = ""), emptyList(), paidNow = false)
        val stale = dao.getEntry(id)!!
        dao.softDeleteEntry(id)
        assertEquals(false, dao.updateEntryWithItemsAudited(stale.copy(amount = 350.0), emptyList()))
        assertTrue(dao.getEntry(id)!!.isDeleted)
        assertTrue(dao.rows(AuditAction.ENTRY_EDITED).isEmpty())
    }

    @Test
    fun `when the row cannot be written the entry is not written either`() = withBook { db, dao ->
        val party = dao.insertParty(Party(name = "Test Customer Farooq", phone = null, isCustomer = true))
        db.syncSql().write {
            exec("CREATE TRIGGER rk_test_no_added BEFORE INSERT ON audit_log WHEN NEW.action = '${AuditAction.ENTRY_ADDED}' BEGIN SELECT RAISE(ABORT, 'disk full'); END")
        }
        val failed = runCatching {
            dao.insertEntryWithItemsAudited(LedgerEntry(partyId = party, amount = 900.0, isGiven = true, entryNumber = ""), emptyList(), paidNow = false)
        }
        assertTrue(failed.isFailure)
        assertEquals("no entry without its row", 0, dao.totalEntryCount())
    }
}
