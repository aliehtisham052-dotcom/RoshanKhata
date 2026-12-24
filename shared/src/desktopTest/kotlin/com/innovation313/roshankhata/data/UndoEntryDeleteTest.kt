package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-3112 (R2a-17): a delete's Undo brings back what that delete took, and says so in Who did what. Invented. */
class UndoEntryDeleteTest {
    @Test fun `each row it took comes back with its line, and no other`() = moneyBook { dao, _ ->
        val hina = dao.party("Hina Test")
        val sale = dao.gave(hina, 600.0); val got = dao.recordCashForSale(sale)!!
        // The payment was deleted on its own a while ago; now the sale is, and that is taken back.
        dao.deleteEntryAudited(got, 600.0); dao.deleteEntryAudited(sale, 600.0)
        assertEquals(1, dao.undoEntryDelete(listOf(sale), user = "Hamid"))
        assertFalse(dao.getEntry(sale)!!.isDeleted)
        assertTrue("binned earlier, it stays", dao.getEntry(got)!!.isDeleted)
        assertEquals(listOf(listOf("Hamid", BinTable.ENTRIES, sale)),
            dao.auditInOrder().filter { it.action == AuditAction.BIN_RESTORED }.map { listOf(it.user, it.refTable, it.refId) })
        assertEquals("a second tap finds nothing", 0, dao.undoEntryDelete(listOf(sale)))
        // Both halves in one delete, both back.
        dao.undoEntryDelete(listOf(got)); dao.deleteEntryAudited(sale, 600.0, got)
        assertEquals(2, dao.undoEntryDelete(listOf(sale, got))); assertEquals(0.0, dao.liveBalance(hina), 0.0)
    }
}
