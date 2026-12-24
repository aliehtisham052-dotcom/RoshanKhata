package com.innovation313.roshankhata.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** C-08 (22 Dec 2026): statements, invoices and receipts do not stay in the app's cache. */
class SharedFilesSweepTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L
    private val cache: File = Files.createTempDirectory("rk-cache").toFile()

    @After fun clear() { cache.deleteRecursively() }

    private fun put(path: String, at: Long) = File(cache, path).apply { parentFile!!.mkdirs(); writeText("x"); setLastModified(at) }

    @Test fun `every folder the app shares from is swept`() {
        val shared = Regex("path=\"(\\w+)/\"").findAll(AppSource.res("xml/file_paths.xml")).map { it.groupValues[1] }.toSet()
        assertEquals(shared, CacheSweep.FOLDERS.toSet())
    }

    @Test fun `at the start only what is older than a day goes`() {
        val old = put("statements/Kamran.pdf", now - 2 * day)
        val fresh = put("invoices/INV-0007.pdf", now - 1_000)
        val other = put("restore/drive-1.txt", now - 9 * day)
        CacheSweep.sweep(cache, now - day, now)
        assertFalse(old.exists())
        assertTrue(fresh.exists())
        assertTrue("another folder is not its business", other.exists())
    }

    @Test fun `with a shop deleted all go, but a backup being sent this minute stays`() {
        val fresh = put("receipts/Hina.png", now - 1_000)
        val sending = put("backups/RoshanKhata_Backup.txt", now - 60_000)
        val sent = put("backups/RoshanKhata_Backup_old.txt", now - 3_600_000)
        CacheSweep.sweep(cache, Long.MAX_VALUE, now)
        assertFalse(fresh.exists())
        assertTrue(sending.exists())
        assertFalse(sent.exists())
    }

    @Test fun `deleting a shop asks for it`() {
        assertTrue(AppSource.body(AppSource.text("data/Businesses.kt"), "fun delete(context: Context, id: Long, sharingAsked: Boolean = false)").contains("CacheSweep.all(context)"))
    }
}
