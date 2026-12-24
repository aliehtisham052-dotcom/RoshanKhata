package com.innovation313.roshankhata.data

import androidx.room.RoomDatabase
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The computer's book loses no written sale in a power cut (BC-3420, R6b-14): the connection that WRITES has
 * `synchronous = FULL` (2), also when a reader was opened first, and so has every reader, with the larger page cache.
 * Room's own pool is asked, so this needs real Room (CI).
 */
class EveryConnectionKeepsSalesTest {
    @get:Rule val folder = TemporaryFolder()

    private suspend fun RoomDatabase.writer(pragma: String): Long =
        useWriterConnection { c -> c.usePrepared("PRAGMA $pragma") { it.step(); it.getLong(0) } }

    @Test
    fun `the writer is FULL though the app began by reading`() = runBlocking {
        val db = DesktopDatabase.open(folder.newFolder("a").resolve("book.db"))
        try {
            assertEquals(0, db.khataDao().productsOnce().size) // a reader first, as Home does
            assertEquals("the last sale before a power cut is on the disk", 2L, db.writer("synchronous"))
            assertEquals(-16_000L, db.writer("cache_size"))
            assertEquals("journal kept as Room chose it", "wal",
                db.useWriterConnection { c -> c.usePrepared("PRAGMA journal_mode") { it.step(); it.getText(0) } })
            // Still so once it has written.
            db.khataDao().insertProduct(Product(name = "Urea", nameKey = "urea", normalisedName = "urea"))
            assertEquals(2L, db.writer("synchronous"))
            assertEquals(1, db.khataDao().productsOnce().size)
        } finally { db.close() }
    }

    @Test
    fun `every reader of the pool has the same settings`() = runBlocking {
        val db = DesktopDatabase.open(folder.newFolder("b").resolve("book.db"))
        try {
            val seen = (1..4).map {
                async(Dispatchers.IO) {
                    db.useReaderConnection { c ->
                        val s = c.usePrepared("PRAGMA synchronous") { it.step(); it.getLong(0) }
                        val k = c.usePrepared("PRAGMA cache_size") { it.step(); it.getLong(0) }
                        delay(200) // held, so that the next one takes another connection
                        s to k
                    }
                }
            }.awaitAll()
            assertEquals(setOf(2L to -16_000L), seen.toSet())
        } finally { db.close() }
    }
}
