package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** The last import of people taken back (the owner, 22 Dec 2026, H2-22): to the bin, never erased, and the file can come in again. */
class ImportUndoTest {
    @After fun out() = Access.signOut()

    private val rows = listOf(CsvImport.Row("Ali", null, 1_500.0), CsvImport.Row("Hina", null, -700.0), CsvImport.Row("Bilal", null, 0.0, isCustomer = false))

    @Test
    fun `everyone goes to the bin with his opening balance, but one with newer dealings`() = moneyBook { dao, _ ->
        val old = dao.party("Kamran"); dao.gave(old, 50.0)
        assertEquals(0 to 0, dao.undoImport())
        assertEquals(3, dao.importOpeningBalances(rows, "Opening balance", now = MONEY_DAY))
        assertEquals(3, dao.lastImportCount())
        val hina = dao.partiesWithBalanceOnce().single { it.name == "Hina" }.id
        dao.got(hina, 20.0, MONEY_DAY + 5)
        assertEquals(2 to 1, dao.undoImport())
        assertEquals(listOf("Hina", "Kamran"), dao.partiesWithBalanceOnce().map { it.name }.sorted())
        assertEquals(-720.0, dao.liveBalance(hina), 0.0)
        assertEquals(50.0, dao.liveBalance(old), 0.0)
        assertTrue(dao.auditInOrder().any { it.action == AuditAction.IMPORT_UNDONE && it.detail == "2" })
        assertEquals("once", 0 to 0, dao.undoImport())
        assertEquals(0, dao.lastImportCount())
        // Whole again from the bin, his opening balance with him.
        val ali = dao.binnedParties().single { it.name == "Ali" }
        dao.restorePartyWithEntries(ali.id, ali.deletedAt)
        assertEquals(1_500.0, dao.liveBalance(ali.id), 0.0)
    }

    @Test
    fun `an undone file can be brought in again, but not over someone the owner deleted`() = moneyBook { dao, _ ->
        val gone = dao.party("Bilal", customer = false)
        dao.softDeleteParties(listOf(gone))
        suspend fun incoming() = CsvImport.incoming(rows, dao.partiesWithBalanceOnce(), dao.partiesHoldingImport())
        assertEquals(listOf("Bilal"), incoming().inBin.map { it.name })
        dao.importOpeningBalances(incoming().fresh, "Opening balance", now = MONEY_DAY)
        assertEquals(2 to 0, dao.undoImport())
        assertEquals(listOf("Ali", "Hina"), incoming().fresh.map { it.name })
        assertEquals(listOf("Bilal"), incoming().inBin.map { it.name })
        assertEquals(3, dao.observeDeletedParties().first().size)
    }

    @Test
    fun `a cashier's undo needs a PIN and names who gave it`() = moneyBook { dao, _ ->
        dao.importOpeningBalances(rows, "Opening balance", now = MONEY_DAY)
        Access.signIn(Staff(id = 7, name = "Test Cashier", role = Role.CASHIER, monthlySalary = 0.0))
        try { dao.undoImport(); fail("undone with no PIN") } catch (e: CounterRefused) { assertEquals(CounterRefused.Why.NOT_ALLOWED, e.why) }
        assertEquals("nothing moved, and it can still be undone", 3, dao.lastImportCount())
        assertEquals(3 to 0, dao.undoImport(allowedBy = "Test Manager"))
        val row = dao.auditInOrder().single { it.action == AuditAction.IMPORT_UNDONE }
        assertEquals("Test Cashier", row.user)
        assertEquals("3 \u00b7 Test Manager", row.detail)
    }
}
