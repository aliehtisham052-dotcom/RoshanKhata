package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.BackupCodec
import com.innovation313.roshankhata.data.LiveWire
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** A phone's book kept for a new business never lands in another one (22 Dec 2026, the audit, H4-03). */
class PendingBookBoundToShopTest {

    private val book = BackupCodec.ParsedBackup(parties = emptyList(), entries = emptyList(), cheques = emptyList(), cash = emptyList())
    private fun offer() = LiveWire.Offer(book = "b", key = "k", device = "d", name = "Phone", seq = 1L, backup = ByteArray(0))

    @Test
    fun `the business it was kept for takes it, once`() {
        LiveDesk.keepPending(offer(), book, forBusiness = 3L)
        assertSame(book, LiveDesk.takePending(3L)?.second)
        assertNull("only once", LiveDesk.takePending(3L))
        assertFalse(LiveDesk.droppedPending)
    }

    @Test
    fun `another business gets nothing and the book is let go`() {
        LiveDesk.keepPending(offer(), book, forBusiness = 3L)
        assertNull(LiveDesk.takePending(1L))
        assertTrue(LiveDesk.droppedPending)
        assertNull("not for its own either, any more", LiveDesk.takePending(3L))
    }

    @Test
    fun `a book kept for no named business goes as before`() {
        LiveDesk.keepPending(offer(), book)
        assertSame(book, LiveDesk.takePending()?.second)
    }
}
