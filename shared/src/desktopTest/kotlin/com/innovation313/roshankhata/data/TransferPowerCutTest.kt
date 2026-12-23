package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** The power goes in the middle of a transfer between two shops (RK-031, 23 Dec 2026): at the next start the goods are in one shop again. */
class TransferPowerCutTest {

    private class PowerCut : Error("the power went")

    private val dir = Files.createTempDirectory("rk-transfer").toFile()
    private val here = DesktopDatabase.open(dir.resolve("khata.db"))
    private val there = DesktopDatabase.open(dir.resolve("khata_b2.db"))
    private val main = here.khataDao()
    private val branch = there.khataDao()
    private val marks = TransferMarks(dir)
    private val at = 1_795_000_000_000L
    private val number = StockTransfer.number(at)

    @After fun close() { here.close(); there.close(); dir.deleteRecursively() }

    private fun open() = dir.listFiles().orEmpty().filter { it.name.startsWith("transfer_") }.map { it.name }
    private suspend fun moved(dao: KhataDao) = dao.allAdjustmentsForBackup().map { it.quantity }
    private suspend fun start(m: TransferMarks = marks) = m.settleAll { from, to, block -> assertEquals(1L to 2L, from to to); block(main, branch); true }

    /** The other shop took 20 in; the power goes before this one sent them. */
    private suspend fun cutAfterTheFirst() {
        val dap = branch.product("DAP")
        try {
            marks.during(number, 1L, 2L, at) {
                branch.transferStock(number, listOf(dap to 20.0), "Main", out = false, user = "Kamran", now = at)
                throw PowerCut()
            }
        } catch (_: PowerCut) {}
    }

    @Test fun `the half that was written is taken back, once`() = runBlocking {
        cutAfterTheFirst()
        assertEquals(listOf("transfer_$number.open"), open())
        assertEquals(1, start())
        assertEquals("in and out again, nothing erased", listOf(20.0, -20.0), moved(branch))
        assertTrue(moved(main).isEmpty())
        assertEquals(AuditAction.TRANSFER_OUT, branch.auditInOrder().last().action)
        assertTrue(open().isEmpty())
        assertEquals("nothing left to do", 0, start())
        assertEquals(2, moved(branch).size)
        assertEquals("taken back already", false, branch.takeBackTransfer(number))
    }

    @Test fun `a transfer whole in both books, or in neither, is left as it is`() = runBlocking {
        val dap = main.product("DAP")
        val sent = marks.during(number, 1L, 2L, at) {
            StockTransfer.send(main, branch, listOf(StockTransfer.Line(main.productById(dap)!!, 20.0)), "Main", "Branch", user = "Kamran", now = at)
        }
        assertEquals("the mark and the books say one number", number, sent)
        assertEquals("kept until the next start has seen it in both", 1, open().size)
        assertEquals(0, start())
        assertEquals(listOf(-20.0) to listOf(20.0), moved(main) to moved(branch))
        assertTrue(open().isEmpty())
        // Failed before anything was written.
        runCatching { marks.during("TR-000101-000000", 1L, 2L, at) { error("units differ") } }
        assertEquals(0, start())
        assertTrue(open().isEmpty())
    }

    @Test fun `said done, and one book lost it to the power - taken back, but not after an older copy was restored over it`() = runBlocking {
        val dap = branch.product("DAP")
        suspend fun sentButLostHere(n: String) = marks.during(n, 1L, 2L, at) { branch.transferStock(n, listOf(dap to 5.0), "Main", out = false, now = at) }
        sentButLostHere(number)
        assertEquals(1, start())
        assertEquals(listOf(5.0, -5.0), moved(branch))
        // This shop's book was put back to an older copy later: the branch really has the goods.
        sentButLostHere("TR-000102-000000")
        main.insertAudit(AuditLog(user = "Kamran", action = AuditAction.RESTORE, timestamp = at + 60_000L))
        assertEquals(0, start())
        assertEquals(listOf(5.0, -5.0, 5.0), moved(branch))
    }

    @Test fun `a transfer being written now is not touched, a book that does not open keeps its mark, a deleted shop's goes`() = runBlocking {
        val dap = branch.product("DAP")
        marks.during(number, 1L, 2L, at) {
            branch.transferStock(number, listOf(dap to 7.0), "Main", out = false, now = at)
            assertEquals(0, start(TransferMarks(dir)))
            assertEquals(listOf(7.0), moved(branch))
        }
        assertEquals(0, marks.settleAll { _, _, _ -> error("the file is locked") })
        assertEquals(1, open().size)
        assertEquals(0, marks.settleAll { _, _, _ -> false })
        assertTrue(open().isEmpty())
    }
}
