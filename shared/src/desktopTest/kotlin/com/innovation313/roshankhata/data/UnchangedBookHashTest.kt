package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** BC-3017: two backups of one unchanged book say the same, written on whatever day; a changed one never does. */
class UnchangedBookHashTest {
    private fun hash(text: String, piece: Int = 65_536): String {
        val c = BackupSum.Content(); val b = text.toByteArray(Charsets.UTF_8)
        var i = 0
        while (i < b.size) { val n = minOf(piece, b.size - i); c.write(b, i, n); i += n }
        return c.done()
    }

    @Test fun `the day it was written changes nothing, the book does`() = runBlocking {
        val dir = Files.createTempDirectory("rk-hash").toFile()
        val db = DesktopDatabase.open(dir.resolve("a.db"))
        suspend fun written(): String = java.io.StringWriter().also { BackupCodec.exportTo(db.khataDao(), "نور", org.json.JSONObject(), it) }.toString()
        try {
            val dao = db.khataDao()
            repeat(120) { dao.insertParty(Party(name = "Person $it", phone = "0300 12345$it")) }
            val one = written(); Thread.sleep(5); val two = written()
            assertNotEquals("written at two times", one, two)
            assertTrue("long enough for the head and the tail to be apart", one.length > 20_000)
            assertEquals(hash(one), hash(two))
            for (piece in listOf(1, 7, 100, 8_191, 8_192, 8_193)) assertEquals("in pieces of $piece", hash(one), hash(two, piece))
            dao.updateParty(dao.allPartiesForBackup().first().copy(note = "one word"))
            assertNotEquals(hash(one), hash(written()))
        } finally { db.close(); dir.deleteRecursively() }
    }

    @Test fun `a short one, an old one with no sum, and an empty one`() {
        assertEquals(hash("{\"exportedAt\": 5, \"a\": 1}"), hash("{\"exportedAt\": 77, \"a\": 1}"))
        assertNotEquals(hash("{\"exportedAt\": 5, \"a\": 1}"), hash("{\"exportedAt\": 5, \"a\": 2}"))
        assertEquals(hash(""), hash(""))
    }
}
