package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** R6a-55: a plan whose day is today counts its instalment, a promise by date all that is owed. Invented names and sums. */
class PromisedTodayTest {
    private val day = 24L * 60 * 60 * 1000

    private fun book(work: suspend (KhataDao) -> Unit) {
        val dir = Files.createTempDirectory("rk-promised").toFile()
        val db = DesktopDatabase.open(dir.resolve("khata.db"))
        try { runBlocking { work(db.khataDao()) } } finally { db.close(); dir.deleteRecursively() }
    }

    private suspend fun KhataDao.owes(name: String, amount: Double, n: Int): Long {
        val id = insertParty(Party(name = name))
        insertEntry(LedgerEntry(partyId = id, amount = amount, isGiven = true, entryNumber = "RK-$n"))
        return id
    }

    private suspend fun KhataDao.today(now: Long) = PromisedToday.of(this, partiesWithBalanceOnce(), now).associate { it.partyId to (it.amount to it.byDate) }

    @Test
    fun `an instalment counts as itself and a named day as the whole balance`() = book { dao ->
        val noon = DayMath.startOfDay(System.currentTimeMillis()) + day / 2
        val plan = dao.owes("Adil Demo", 50_000.0, 1)
        dao.insertPlan(PaymentPlan(partyId = plan, totalAmount = 50_000.0, installmentAmount = 1_000.0, nextDueDate = noon))
        val named = dao.owes("Bina Demo", 7_000.0, 2)
        dao.setHarvestPromise(named, noon)
        val both = dao.owes("Chand Demo", 9_000.0, 3)
        dao.insertPlan(PaymentPlan(partyId = both, totalAmount = 9_000.0, installmentAmount = 500.0, nextDueDate = noon))
        dao.setHarvestPromise(both, noon)
        val got = dao.today(noon)
        assertEquals(mapOf(plan to (1_000.0 to false), named to (7_000.0 to true), both to (9_000.0 to true)), got)
        assertEquals(17_000.0, got.values.sumOf { it.first }, 0.001)
    }

    @Test
    fun `never more than is owed or left, and only today's`() = book { dao ->
        val noon = DayMath.startOfDay(System.currentTimeMillis()) + day / 2
        val small = dao.owes("Dina Demo", 300.0, 1)
        dao.insertPlan(PaymentPlan(partyId = small, totalAmount = 5_000.0, installmentAmount = 1_000.0, nextDueDate = noon))
        val last = dao.owes("Ehsan Demo", 4_000.0, 2)
        dao.insertPlan(PaymentPlan(partyId = last, totalAmount = 600.0, installmentAmount = 1_000.0, nextDueDate = noon))
        val open = dao.owes("Farid Demo", 4_000.0, 3)
        dao.insertPlan(PaymentPlan(partyId = open, totalAmount = 900.0, nextDueDate = noon))
        val late = dao.owes("Gul Demo", 4_000.0, 4)
        dao.insertPlan(PaymentPlan(partyId = late, totalAmount = 900.0, nextDueDate = noon - day))
        dao.setHarvestPromise(late, noon + day)
        val clear = dao.insertParty(Party(name = "Hadi Demo"))
        dao.setHarvestPromise(clear, noon)
        val got = dao.today(noon)
        assertEquals(mapOf(small to (300.0 to false), last to (600.0 to false), open to (900.0 to false)), got)
        assertTrue(late !in got && clear !in got)
    }
}
