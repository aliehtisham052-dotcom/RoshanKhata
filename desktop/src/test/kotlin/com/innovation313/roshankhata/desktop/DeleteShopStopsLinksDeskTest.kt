package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.CustomerLink
import com.innovation313.roshankhata.data.DesktopDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** A shop deleted on the computer takes its customers' pages down with it (22 Dec 2026, the audit, H4-10). */
class DeleteShopStopsLinksDeskTest {

    private class Notes : CustomerLink.Place {
        val kept = HashMap<String, String>()
        override fun get(key: String) = kept[key]
        override fun put(key: String, value: String?) { if (value == null) kept.remove(key) else kept[key] = value }
    }

    @Test
    fun `the server is told and this computer's notes of the pages go`() {
        val home = Files.createTempDirectory("rk-links").toFile()
        val db = DesktopDatabase.open(home.resolve("khata_b2.db"))
        try {
            val notes = Notes()
            val gone = "a".repeat(32)
            runBlocking { db.khataDao().setSetting(CustomerLink.GONE + gone, "1") }
            notes.put("clinksent|$gone", "x"); notes.put("clinkq|$gone", "4"); notes.put("clinkother|khata_b2", "1"); notes.put("clinksent|other", "x")
            var asked = 0
            Businesses(home).stopLinks(db, notes, "khata_b2", CustomerLink.Look("Noor Seeds", "Rs", "en"),
                http = { _, _ -> asked++; throw java.io.IOException("no internet") }, root = "https://example.invalid/khata")
            assertTrue("a page's removal is asked for", asked > 0)
            assertEquals("another shop's notes stay", setOf("clinksent|other"), notes.kept.keys.filter { it.startsWith("clinksent") || it.startsWith("clinkq") || it.startsWith("clinkother") }.toSet())
        } finally {
            db.close()
            home.deleteRecursively()
        }
    }
}
