package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * G-12, H7-04 (22 Dec 2026): one cheque cleared on two devices before they met made two payments. One is kept, the other
 * goes to the Recycle Bin, the same one on every device, and each device says so once.
 */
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

    /** The payment's own card; the cheque's row, changed on both, has the one it always had. */
    private suspend fun told(db: KhataDatabase) = LiveSync.conflicts(db.syncSql()).filter { it.table == "transactions" }

    private suspend fun onePayment(vararg dbs: KhataDatabase) {
        val kept = dbs.map { db ->
            val all = db.khataDao().allEntriesForBackup()
            assertEquals("the other one is in the bin, not gone", listOf(false, true), all.map { it.isDeleted }.sorted())
            val live = all.single { !it.isDeleted }
            assertEquals(all.minOf { it.uid!! }, live.uid)
            assertEquals("the cheque points at the payment kept", live.id, db.khataDao().allChequesForBackup().single().ledgerEntryId)
            assertEquals(-9_000.0, db.khataDao().liveBalance(live.partyId), 0.0)
            assertTrue(LiveSync.conflicts(db.syncSql()).any { it.table == "transactions" && it.lost!!.contains(LiveSync.PROBLEM_ONE_KEPT) })
            live.uid
        }
        assertEquals(1, kept.toSet().size)
    }

    @Test fun `one payment is kept, the other goes to the bin, on both`() = runBlocking {
        val hina = phone.khataDao().insertParty(Party(name = "Hina"))
        phone.khataDao().insertCheque(Cheque(partyId = hina, amount = 9_000.0, isReceived = true, chequeNumber = "000001", dueDate = 1_700_000_000_000L))
        rounds()
        for (db in listOf(phone, pc)) db.khataDao().clearCheque(db.khataDao().allChequesForBackup().single().id, "Cheque")
        same()
        onePayment(phone, pc)
        assertEquals("said once", 1, told(phone).size)
        assertEquals(1, told(pc).size)
        // Nothing more moves: the rounds after it are quiet.
        val before = listOf(phone, pc).map { LiveSync.fingerprint(it.syncSql()) }
        same()
        assertEquals(before, listOf(phone, pc).map { LiveSync.fingerprint(it.syncSql()) })
    }

    @Test fun `parcels that crossed on the way settle it alike and never bin both`() = runBlocking {
        val hina = phone.khataDao().insertParty(Party(name = "Hina"))
        phone.khataDao().insertCheque(Cheque(partyId = hina, amount = 9_000.0, isReceived = true, chequeNumber = "000001", dueDate = 1_700_000_000_000L))
        rounds()
        for (db in listOf(phone, pc)) db.khataDao().clearCheque(db.khataDao().allChequesForBackup().single().id, "Cheque")
        repeat(2) {
            // Each made before the other's arrived.
            val a = LiveSync.export(phone.syncSql(), peer(phone.syncSql(), pcId.device).sent) to peer(phone.syncSql(), pcId.device).recv
            val b = LiveSync.export(pc.syncSql(), peer(pc.syncSql(), phoneId.device).sent) to peer(pc.syncSql(), phoneId.device).recv
            LiveSync.applyFrom(pc.syncSql(), a.first, theirAck = a.second)
            LiveSync.applyFrom(phone.syncSql(), b.first, theirAck = b.second)
        }
        same()
        onePayment(phone, pc)
        for (db in listOf(phone, pc)) assertEquals("the cheque's own clash and the payment, each once", listOf("cheques", "transactions"),
            LiveSync.conflicts(db.syncSql()).map { it.table }.sorted())
    }

    @Test fun `two payments that do not say the same are the owner's to settle`() = runBlocking {
        val hina = phone.khataDao().insertParty(Party(name = "Hina"))
        phone.khataDao().insertCheque(Cheque(partyId = hina, amount = 9_000.0, isReceived = true, chequeNumber = "000001", dueDate = 1_700_000_000_000L))
        rounds()
        for (db in listOf(phone, pc)) db.khataDao().clearCheque(db.khataDao().allChequesForBackup().single().id, "Cheque")
        phone.khataDao().allEntriesForBackup().single().let { phone.khataDao().updateEntry(it.copy(amount = 8_900.0)) }
        same()
        for (db in listOf(phone, pc)) {
            assertEquals(2, db.khataDao().allEntriesForBackup().count { !it.isDeleted })
            assertTrue(told(db).any { it.lost!!.contains(LiveSync.PROBLEM_TWICE) })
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
