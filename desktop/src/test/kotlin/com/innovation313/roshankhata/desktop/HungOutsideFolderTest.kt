package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.DesktopDatabase
import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.data.Party
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch

/**
 * A stick or a shared folder that stops answering holds neither this computer's own copies nor the app's exit (22 Dec 2026,
 * the audit). The blocked read is played by a latch.
 */
class HungOutsideFolderTest {

    @Test
    fun `the caller stops waiting at the deadline and is not kept by the next try`() = runBlocking {
        val hold = CountDownLatch(1)
        val outside = File("hung-stick")
        try {
            val began = System.nanoTime()
            assertNull(DailyCopies.onFolder(outside, 200L) { hold.await(); 1 })
            assertNull("nothing more is sent to a folder that has not answered", DailyCopies.onFolder(outside, 60_000L) { 2 })
            assertTrue("it waited past its deadline", (System.nanoTime() - began) / 1_000_000 < 10_000)
        } finally { hold.countDown() }
        // Once it answers it is used again.
        var back: Int? = null
        repeat(100) { if (back == null) { back = DailyCopies.onFolder(outside, 5_000L) { 3 }; if (back == null) Thread.sleep(50) } }
        assertEquals(3, back)
    }

    @Test
    fun `this computer's own copy is made while the outside folder hangs`() {
        val home = Files.createTempDirectory("rk-hung").toFile()
        val db = DesktopDatabase.open(home.resolve("khata.db"))
        val hold = CountDownLatch(1)
        try {
            runBlocking {
                db.khataDao().insertParty(Party(name = "Kamran", phone = null, isCustomer = true))
                assertNull(DailyCopies.onFolder(home.resolve("stick"), 100L) { hold.await(); 1 })
                assertNotNull(DailyCopies.makeToday(db.khataDao(), FileShopSettings(home.resolve("shop.properties")), DailyCopies.dir(home, 1)))
            }
        } finally {
            hold.countDown()
            db.close()
            home.deleteRecursively()
        }
    }

    @Test
    fun `a failure in the folder is the caller's to see`() {
        try {
            runBlocking { DailyCopies.onFolder<Int>(File("bad-stick"), 5_000L) { throw java.io.IOException("unplugged") } }
            org.junit.Assert.fail("the failure was swallowed")
        } catch (e: java.io.IOException) {
            assertEquals("unplugged", e.message)
        }
    }
}
