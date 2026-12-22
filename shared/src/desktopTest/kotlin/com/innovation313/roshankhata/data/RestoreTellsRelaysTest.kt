package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** D-13 (22 Dec 2026): a restore ends live sync in the book, and the relays still hear that this device left. */
class RestoreTellsRelaysTest {
    private lateinit var dir: File
    private lateinit var db: KhataDatabase
    private val roads = listOf(LiveCloud.Road("https://relay.test", ""))

    private class Calls(private val fails: Boolean = false, private val waitMs: Long = 0) : LiveCloud.Http {
        val seen = ArrayList<Pair<String, String>>()
        override fun call(method: String, url: String, headers: Map<String, String>, body: ByteArray?): Pair<Int, ByteArray> {
            synchronized(seen) { seen.add("$method $url" to headers["x-device"].orEmpty()) }
            if (waitMs > 0) Thread.sleep(waitMs)
            if (fails) throw java.io.IOException("no internet")
            return 200 to "{\"ok\":true}".toByteArray()
        }
    }

    @Before fun open() {
        dir = Files.createTempDirectory("rk-leave").toFile()
        db = DesktopDatabase.open(dir.resolve("book.db"))
    }

    @After fun close() { db.close(); dir.deleteRecursively() }

    /** A book that has said hello to the relay, with its identity as it was before the restore paused live sync. */
    private suspend fun left(): LiveSync.Identity {
        val id = LiveSync.enable(db.syncSql(), install = "install-one", name = "Phone")
        db.syncSql().write { exec("INSERT OR REPLACE INTO sync_meta(k, v) VALUES (?, ?)", listOf("cloud_hello:${id.book}", id.device)) }
        // As a restore does it: paused, not ended ([LiveSync.disable] forgets which relays were greeted, and comes after).
        LiveSync.pause(db.syncSql())
        assertNull(LiveSync.identity(db.syncSql()))
        return id
    }

    @Test fun `the relay is told by the identity kept from before`() = runBlocking {
        val id = left()
        val http = Calls()
        LiveCloud.leaveWithin(db.syncSql(), id, http = http, roads = roads)
        assertEquals(listOf("POST https://relay.test/v1/b/${id.book}/leave"), http.seen.map { it.first })
        assertEquals(id.device.take(16), http.seen.single().second.take(id.device.length))
    }

    @Test fun `no internet, or a relay that never answers, does not hold the restore`() = runBlocking {
        val id = left()
        LiveCloud.leaveWithin(db.syncSql(), id, http = Calls(fails = true), roads = roads)
        val started = System.nanoTime()
        LiveCloud.leaveWithin(db.syncSql(), id, limitMs = 200, http = Calls(waitMs = 3_000), roads = roads)
        assertTrue("it went on without the answer", (System.nanoTime() - started) / 1_000_000 < 2_500)
    }
}
