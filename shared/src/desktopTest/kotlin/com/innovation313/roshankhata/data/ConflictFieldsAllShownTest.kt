package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** P5-27 (22 Dec 2026): a conflict shows every field that differs, the money first, and whose row it is. */
class ConflictFieldsAllShownTest {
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

    @Test fun `all that differs is shown and the amount comes first`() = runBlocking {
        val kamran = phone.khataDao().insertParty(Party(name = "Kamran"))
        phone.khataDao().insertEntryNumbered(LedgerEntry(partyId = kamran, amount = 700.0, isGiven = true, entryNumber = ""))
        rounds()
        val a = phone.khataDao().allEntriesForBackup().single()
        phone.khataDao().updateEntry(a.copy(amount = 800.0, note = "eight bags", isGiven = false))
        val b = pc.khataDao().allEntriesForBackup().single()
        pc.khataDao().updateEntry(b.copy(amount = 900.0, note = "nine bags"))
        rounds()
        val views = LiveSync.conflictViews(phone.syncSql()) + LiveSync.conflictViews(pc.syncSql())
        assertTrue("a clash is told", views.isNotEmpty())
        for (v in views) {
            assertEquals("amount", v.fields.first().first)
            assertTrue("$v", v.fields.map { it.first }.containsAll(listOf("amount", "note", "isGiven")))
        }
        same()
    }
}
