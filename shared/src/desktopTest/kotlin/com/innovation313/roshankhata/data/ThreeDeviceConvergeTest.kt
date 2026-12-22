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
 * H7-01 (22 Dec 2026): three devices, one entry changed on two of them; whatever order the third hears them in, all three
 * end with the same figure, and one that answers another's change is not written over by it.
 */
class ThreeDeviceConvergeTest {
    private class Device(val db: KhataDatabase, val id: LiveSync.Identity) { val sql get() = db.syncSql() }
    private class Said(val parcel: LiveSync.Parcel, val read: Map<String, Long>)

    private lateinit var dir: File
    private var round = 0
    private val open = ArrayList<KhataDatabase>()

    @Before fun make() { dir = Files.createTempDirectory("rk-three").toFile() }
    @After fun close() { open.forEach { runCatching { it.close() } }; dir.deleteRecursively() }

    private suspend fun three(): List<Device> {
        round++
        val dbs = List(3) { DesktopDatabase.open(dir.resolve("r$round-$it.db")).also(open::add) }
        val first = LiveSync.enable(dbs[0].syncSql(), "install-0", "Device 0")
        val ids = listOf(first) + (1..2).map { LiveSync.enable(dbs[it].syncSql(), "install-$it", "Device $it", adopt = first.book to first.key) }
        for (i in 0..2) for (j in 0..2) if (i != j) LiveSync.putPeer(dbs[i].syncSql(), ids[j].device, name = "Device $j", sent = 0, recv = 0)
        return dbs.indices.map { Device(dbs[it], ids[it]) }
    }

    private suspend fun Device.says(to: Device): Said {
        val peers = LiveSync.state(sql).peers
        return Said(LiveSync.export(sql, peers.first { it.device == to.id.device }.sent), peers.associate { it.device to it.recv })
    }

    private suspend fun Device.hears(s: Said) {
        val r = LiveSync.applyFrom(sql, s.parcel, theirAck = s.read[id.device], theirRead = s.read[id.device], readOf = s.read)
        assertTrue("$r", r is LiveSync.Applied.Done || r is LiveSync.Applied.Gap)
    }

    private suspend fun settle(all: List<Device>) = repeat(4) { for (x in all) for (y in all) if (x !== y) y.hears(x.says(y)) }

    private suspend fun Device.set(amount: Double) {
        val e = db.khataDao().allEntriesForBackup().single()
        db.khataDao().updateEntry(e.copy(amount = amount))
    }

    private suspend fun amounts(all: List<Device>) = all.map { d -> d.db.khataDao().allEntriesForBackup().map { it.amount } }

    private suspend fun start(roles: List<Int>): Triple<Device, Device, Device> {
        val all = three()
        val kamran = all[0].db.khataDao().insertParty(Party(name = "Kamran"))
        all[0].db.khataDao().insertEntryNumbered(LedgerEntry(partyId = kamran, amount = 5_000.0, isGiven = true, entryNumber = ""))
        settle(all)
        return Triple(all[roles[0]], all[roles[1]], all[roles[2]])
    }

    private val roles = listOf(listOf(0, 1, 2), listOf(0, 2, 1), listOf(1, 0, 2))

    @Test fun `two changes at once end the same on all three, and it is told`() = runBlocking {
        // The device whose version lost keeps it for the owner; the one whose version won has nothing to tell.
        for (r in roles) for (secondFirst in listOf(true, false)) {
            val (a, b, c) = start(r)
            b.set(4_000.0); c.set(4_500.0)
            val said = listOf(b.says(a), c.says(a))
            for (s in if (secondFirst) said.reversed() else said) a.hears(s)
            settle(listOf(a, b, c))
            assertEquals("$r $secondFirst", 1, amounts(listOf(a, b, c)).toSet().size)
            assertTrue("the owner can see it", listOf(a, b, c).any { LiveSync.conflicts(it.sql).isNotEmpty() })
        }
    }

    @Test fun `a correction made after reading the change stands, though the third hears it first`() = runBlocking {
        for (r in roles) for (secondFirst in listOf(true, false)) {
            val (a, b, c) = start(r)
            b.set(50_000.0)
            val wrong = b.says(a)
            c.hears(b.says(c))
            c.set(500.0)
            val said = listOf(wrong, c.says(a))
            for (s in if (secondFirst) said.reversed() else said) a.hears(s)
            settle(listOf(a, b, c))
            assertEquals("$r $secondFirst", List(3) { listOf(500.0) }, amounts(listOf(a, b, c)))
        }
    }
}
