package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/**
 * A cheque cleared on one device stays cleared when the other only edited or cancelled it before it heard (H8-01, 22 Dec
 * 2026). A bounce is the one word that wins over it: [ChequeBouncedWinsTest].
 */
class ChequeStaleEditSyncTest {

    private fun two(block: suspend (KhataDatabase, KhataDatabase, suspend () -> Unit) -> Unit) = runBlocking {
        val dir = Files.createTempDirectory("rk-stale").toFile()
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
            block(a, b) { repeat(3) { send(a, b, ib.device); send(b, a, ia.device) } }
            assertEquals(LiveSync.fingerprint(a.syncSql()), LiveSync.fingerprint(b.syncSql()))
        } finally { a.close(); b.close(); dir.deleteRecursively() }
    }

    /** Both ways round, and more than once: the ids are drawn anew each time, and the higher one used to win. */
    private fun both(other: suspend (KhataDao, Long) -> Unit) {
        for (aClears in listOf(true, false, true, false, true, false)) two { a, b, rounds ->
            val hina = a.khataDao().insertParty(Party(name = "Hina"))
            a.khataDao().insertCheque(Cheque(partyId = hina, amount = 9_000.0, isReceived = true, chequeNumber = "000001", dueDate = 1_700_000_000_000L))
            rounds()
            val (clears, writes) = if (aClears) a to b else b to a
            clears.khataDao().clearCheque(clears.khataDao().allChequesForBackup().single().id, "Cheque")
            other(writes.khataDao(), writes.khataDao().allChequesForBackup().single().id)
            rounds()
            for (db in listOf(a, b)) {
                val dao = db.khataDao()
                val c = dao.allChequesForBackup().single()
                assertEquals("cleared by ${if (aClears) "A" else "B"}", ChequeStatus.CLEARED, c.status)
                assertNotNull(c.ledgerEntryId)
                dao.clearCheque(c.id, "Again")
                assertEquals("one payment, not two", -9_000.0, dao.partiesWithBalanceOnce().single().balance, 0.0)
            }
        }
    }

    @Test fun `a note written on the other device does not make it pending again`() = both { dao, id ->
        val c = dao.getCheque(id)!!
        assertTrue(dao.editPendingCheque(c.copy(note = "ask on Monday")))
    }

    @Test fun `a cancel on the other device does not take the payment's cheque away`() = both { dao, id ->
        assertTrue(dao.settleCheque(id, ChequeStatus.CANCELLED))
    }
}
