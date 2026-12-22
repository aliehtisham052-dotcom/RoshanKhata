package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** A cheque cleared on both copies is one payment after a merge, the other in the Recycle Bin (H7-04; the owner, 22 Dec 2026). */
class ChequeTwiceMergeTest {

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

    @Test fun `a cheque cleared on both copies is paid once, the other payment in the bin`() = two { pc, phone ->
        val hina = pc.insertParty(Party(name = "Hina"))
        gave(pc, hina, 30_000.0)
        pc.insertCheque(Cheque(partyId = hina, amount = 20_000.0, isReceived = true, chequeNumber = "000001", dueDate = 1_700_000_000_000L))
        BackupCodec.restoreLedger(phone, copyOf(pc))
        for (d in listOf(pc, phone)) d.clearCheque(d.allChequesForBackup().single().id, "Cheque")
        pc.mergeBook(copyOf(phone), "Al-Noor")
        assertEquals(10_000.0, pc.partiesWithBalanceOnce().single().balance, 0.0)
        val binned = pc.allEntriesForBackup().single { it.isDeleted }
        assertEquals(20_000.0, binned.amount, 0.0)
        assertTrue(binned.deletedAt != null && binned.id != pc.allChequesForBackup().single().ledgerEntryId)
        assertTrue("a second merge adds nothing", pc.mergeBook(copyOf(phone), "Al-Noor").none)
    }
}
