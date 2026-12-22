package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** G-12 (22 Dec 2026): one cheque cleared on two devices before they met leaves two payments, and both devices say so. */
class ChequeClearedTwiceSyncTest {
    private lateinit var dir: File
    private lateinit var phone: KhataDatabase
    private lateinit var pc: KhataDatabase
    private lateinit var phoneId: LiveSync.Identity
    private lateinit var pcId: LiveSync.Identity

    @Before fun open() {
        dir = Files.createTempDirectory("rk-two").toFile()
        phone = DesktopDatabase.open(dir.resolve("phone.db"))
        pc = DesktopDatabase.open(dir.resolve("pc.db"))
        runBlocking {
            phoneId = LiveSync.enable(phone.syncSql(), install = "install-phone", name = "Phone")
            pcId = LiveSync.enable(pc.syncSql(), install = "install-pc", name = "PC", adopt = phoneId.book to phoneId.key)
            LiveSync.putPeer(pc.syncSql(), phoneId.device, name = "Phone", sent = 0, recv = 0)
            LiveSync.putPeer(phone.syncSql(), pcId.device, name = "PC", sent = 0, recv = 0)
        }
    }

    @After fun close() {
        runCatching { phone.close() }
        runCatching { pc.close() }
        dir.deleteRecursively()
    }

    private suspend fun peer(sql: SyncSql, device: String) = LiveSync.state(sql).peers.first { it.device == device }

    private suspend fun send(from: SyncSql, me: LiveSync.Identity, to: SyncSql, you: LiveSync.Identity) {
        val r = LiveSync.applyFrom(to, LiveSync.export(from, peer(from, you.device).sent), theirAck = peer(from, you.device).recv)
        assertTrue("$r from ${me.name}", r is LiveSync.Applied.Done)
    }

    private suspend fun rounds(n: Int = 2) = repeat(n) {
        send(phone.syncSql(), phoneId, pc.syncSql(), pcId)
        send(pc.syncSql(), pcId, phone.syncSql(), phoneId)
    }

    private suspend fun same() {
        rounds(3)
        assertEquals(LiveSync.fingerprint(phone.syncSql()), LiveSync.fingerprint(pc.syncSql()))
    }

    @Test fun `the second payment is told once on both, and neither is taken away`() = runBlocking {
        val hina = phone.khataDao().insertParty(Party(name = "Hina"))
        phone.khataDao().insertCheque(Cheque(partyId = hina, amount = 9_000.0, isReceived = true, chequeNumber = "000001", dueDate = 1_700_000_000_000L))
        rounds()
        for (db in listOf(phone, pc)) db.khataDao().clearCheque(db.khataDao().allChequesForBackup().single().id, "Cheque")
        same()
        for (db in listOf(phone, pc)) {
            assertEquals("both payments stay in the book", 2, db.khataDao().allEntriesForBackup().count { !it.isDeleted })
            val told = LiveSync.conflictViews(db.syncSql()).filter { v -> v.fields.any { it.first == "problem" && it.second == LiveSync.PROBLEM_TWICE || it.third == LiveSync.PROBLEM_TWICE } }
            assertEquals(1, told.size)
            assertEquals("transactions", told.single().table)
        }
    }

    @Test fun `a cheque cleared on one device is nobody's problem`() = runBlocking {
        val hina = phone.khataDao().insertParty(Party(name = "Hina"))
        val id = phone.khataDao().insertCheque(Cheque(partyId = hina, amount = 9_000.0, isReceived = true, chequeNumber = "000001", dueDate = 1_700_000_000_000L))
        rounds()
        phone.khataDao().clearCheque(id, "Cheque")
        same()
        for (db in listOf(phone, pc)) assertTrue(LiveSync.conflicts(db.syncSql()).isEmpty())
    }
}
