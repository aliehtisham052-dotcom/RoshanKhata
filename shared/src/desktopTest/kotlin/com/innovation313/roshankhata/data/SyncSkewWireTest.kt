package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

/**
 * The WiFi road between two versions (24 Nov 2026, stage 5 / B10): an offer says its schema, a pairing across schemas is
 * refused at the door before any book is replaced, and a computer that answers a round with its one-byte "no" (a wire it
 * does not speak) is told to the owner as another version, not as "not keeping this book".
 */
class SyncSkewWireTest {

    private fun offer(schema: Int?) = LiveWire.Offer(
        book = "a".repeat(32), key = "b".repeat(64), device = "c".repeat(16), name = "Phone", seq = 3,
        backup = ByteArray(0), schema = schema
    )

    @Test
    fun `an offer's head carries this build's schema and an older head says none`() {
        val head = LiveWire.decodeHead(LiveWire.offerHead(offer(null)))!!
        assertEquals(KHATA_DB_VERSION, head.schema)
        assertTrue(head.sameSchema)
        // A head from a build that did not say (before 24 Nov 2026) is taken as it was: no refusal on a guess.
        val bare = org.json.JSONObject(String(LiveWire.offerHead(offer(null))).trim()).apply { remove("schema") }
        val old = LiveWire.decodeHead(bare.toString().toByteArray())!!
        assertNull(old.schema)
        assertTrue(old.sameSchema)
        assertFalse(offer(KHATA_DB_VERSION - 1).sameSchema)
        assertTrue(offer(KHATA_DB_VERSION).sameSchema)
    }

    @Test
    fun `a round answered with the one-byte no is another version, not a computer that does not keep the book`() {
        val server = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
        val t = thread {
            server.accept().use { s ->
                val i = s.getInputStream()
                // The whole frame is read first (the wire's: "RKL1", a length, the sealed bytes), so the answer is not lost to a reset.
                val d = java.io.DataInputStream(i)
                d.readFully(ByteArray(4))
                d.readFully(ByteArray(d.readInt()))
                s.getOutputStream().write(LiveWire.BAD); s.getOutputStream().flush()
            }
        }
        try {
            val key = LiveSync.newHex(32)
            val a = LiveWire.round(listOf("127.0.0.1"), server.localPort, key, org.json.JSONObject().put("dev", "x"))
            assertTrue("$a", a is LiveWire.Answer.Got)
            assertEquals(LiveWire.WIRE_OTHER, (a as LiveWire.Answer.Got).reply.getString("refused"))
        } finally {
            server.close(); t.join(3000)
        }
    }

    /** A computer that says [word] as soon as the first bytes come and closes, as one that will not take this book does. */
    private fun refusing(word: ByteArray): LiveWire.Sent {
        val server = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
        val book = java.io.File.createTempFile("rk-big-", ".txt").apply { writeBytes(ByteArray(24 * 1024 * 1024) { (it % 90 + 33).toByte() }) }
        val t = thread {
            server.accept().use { s ->
                s.getInputStream().read(ByteArray(4))
                s.getOutputStream().write(word); s.getOutputStream().flush()
                val until = System.currentTimeMillis() + 1000
                val buf = ByteArray(4096); var left = 4 * 1024 * 1024
                s.soTimeout = 300
                runCatching { while (left > 0 && System.currentTimeMillis() < until) { val n = s.getInputStream().read(buf); if (n < 0) break; left -= n } }
            }
        }
        return try {
            LiveWire.sendOfferFile(LiveWire.Invite(listOf("127.0.0.1"), server.localPort, WifiSync.newSecret(), "PC"), offer(null), book)
        } finally { server.close(); t.join(3000); book.delete() }
    }

    @Test
    fun `a big book refused is told as refused, and for another version with its number`() {
        assertEquals(LiveWire.Sent.Refused, refusing(byteArrayOf(LiveWire.BAD.toByte())))
        val other = refusing(java.nio.ByteBuffer.allocate(5).put(LiveWire.OTHER_VERSION.toByte()).putInt(KHATA_DB_VERSION + 3).array())
        assertEquals(LiveWire.Sent.OtherVersion("schema ${KHATA_DB_VERSION + 3}"), other)
        assertEquals(LiveWhy.Update.THIS, LiveWhy.skew((other as LiveWire.Sent.OtherVersion).why)!!.update)
        // An app from before knows one yes and reads every other byte as a no.
        assertTrue(LiveWire.OTHER_VERSION != LiveWire.OK)
    }

    @Test
    fun `a book read a page at a time is not refused for the memory left`() {
        val was = BackupCodec.pagedFromBytes
        try {
            BackupCodec.pagedFromBytes = 1024
            assertTrue(WifiSync.roomOnDisk(WifiSync.MAX_BYTES.toLong(), null))
            assertFalse(WifiSync.roomOnDisk(WifiSync.MAX_BYTES + 1L, null))
            BackupCodec.pagedFromBytes = Long.MAX_VALUE
            val free = Runtime.getRuntime().maxMemory()
            if (free < WifiSync.MAX_BYTES * 2L) assertFalse(WifiSync.roomOnDisk(WifiSync.MAX_BYTES.toLong(), null))
        } finally { BackupCodec.pagedFromBytes = was }
    }
}
