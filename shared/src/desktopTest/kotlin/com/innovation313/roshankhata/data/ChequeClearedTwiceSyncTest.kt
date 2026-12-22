package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** G-12 (22 Dec 2026): one cheque cleared on two devices before they met keeps one payment, the other goes to the bin, and both devices say so. */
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

    @Test fun `one payment stays, the other is in the bin on both, told once`() = runBlocking {
        val hina = phone.khataDao().insertParty(Party(name = "Hina"))
        phone.khataDao().insertCheque(Cheque(partyId = hina, amount = 9_000.0, isReceived = true, chequeNumber = "000001", dueDate = 1_700_000_000_000L))
        rounds()
        for (db in listOf(phone, pc)) db.khataDao().clearCheque(db.khataDao().allChequesForBackup().single().id, "Cheque")
        same()
        stands()
    }

    /** Both devices send before either has read the other: each finds the pair, and both bin the same one. */
    @Test fun `parcels that cross end alike, with nothing more to tell`() = runBlocking {
        val hina = phone.khataDao().insertParty(Party(name = "Hina"))
        phone.khataDao().insertCheque(Cheque(partyId = hina, amount = 9_000.0, isReceived = true, chequeNumber = "000001", dueDate = 1_700_000_000_000L))
        rounds()
        for (db in listOf(phone, pc)) db.khataDao().clearCheque(db.khataDao().allChequesForBackup().single().id, "Cheque")
        val p = peer(phone.syncSql(), pcId.device); val c = peer(pc.syncSql(), phoneId.device)
        val fromPhone = LiveSync.export(phone.syncSql(), p.sent); val fromPc = LiveSync.export(pc.syncSql(), c.sent)
        LiveSync.applyFrom(pc.syncSql(), fromPhone, theirAck = p.recv); LiveSync.applyFrom(phone.syncSql(), fromPc, theirAck = c.recv)
        same()
        stands()
        for (db in listOf(phone, pc)) assertEquals("the cheque's own clash and the payment, no more", setOf("cheques", "transactions"),
            LiveSync.conflicts(db.syncSql()).also { assertEquals(it.toString(), it.size, it.map { x -> x.table }.toSet().size) }.map { it.table }.toSet())
    }

    private suspend fun stands() {
        val kept = HashSet<String?>()
        for (db in listOf(phone, pc)) {
            val all = db.khataDao().allEntriesForBackup()
            assertEquals("one payment stays", 1, all.count { !it.isDeleted })
            assertEquals("the other is in the bin", 1, all.count { it.isDeleted && it.deletedAt != null })
            assertEquals("the cheque points at the one that stays", all.single { !it.isDeleted }.id, db.khataDao().allChequesForBackup().single().ledgerEntryId)
            kept += all.single { !it.isDeleted }.uid
            val told = LiveSync.conflictViews(db.syncSql()).filter { v -> v.fields.any { it.first == "problem" && it.second == LiveSync.PROBLEM_BINNED || it.third == LiveSync.PROBLEM_BINNED } }
            assertEquals(1, told.size)
            assertEquals("transactions", told.single().table)
        }
        assertEquals("the same one on both", 1, kept.size)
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
