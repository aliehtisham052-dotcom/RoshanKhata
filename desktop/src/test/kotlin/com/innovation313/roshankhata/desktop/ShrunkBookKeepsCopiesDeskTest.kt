package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.DesktopDatabase
import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.Party
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.text.SimpleDateFormat
import java.util.Locale

/** R3a-38 and R3a-19 on the computer. */
class ShrunkBookKeepsCopiesDeskTest {
    private fun at(text: String) = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ENGLISH).parse(text)!!.time

    @Test fun `a book lost and begun again does not push its good copies out in a week`() {
        val home = Files.createTempDirectory("rk-shrunk").toFile()
        val dir = home.resolve("daily"); val settings = FileShopSettings(home.resolve("shop.properties"))
        fun days(book: String, entries: Int, from: Int, to: Int) = DesktopDatabase.open(home.resolve(book)).let { db ->
            try { runBlocking {
                val p = db.khataDao().insertParty(Party(name = "Demo"))
                repeat(entries) { db.khataDao().insertEntry(LedgerEntry(partyId = p, amount = 100.0, isGiven = true, entryNumber = "RK-$it", timestamp = at("2026-01-01 10:00"))) }
                for (d in from..to) assertTrue("day $d", DailyCopies.makeToday(db.khataDao(), settings, dir, now = at("2026-01-%02d 12:00".format(Locale.ROOT, d))) != null)
            } } finally { db.close() }
        }
        try {
            days("good.db", 24, 1, 9)
            assertEquals("seven as ever", (3..9).map { "2026-01-%02d.txt".format(Locale.ROOT, it) }, DailyCopies.list(dir).map { it.name }.sorted())
            days("empty.db", 1, 10, 20)
            assertTrue("the last good copy is still there", DailyCopies.list(dir).any { it.name == "2026-01-09.txt" })
        } finally { home.deleteRecursively() }
    }

    @Test fun `the day's later copy comes before the one kept before that day's restore`() {
        val dir = Files.createTempDirectory("rk-order").toFile()
        try {
            val kept = at("2026-12-22 14:32")
            dir.resolve("2026-12-22-before-restore-$kept.txt").apply { writeText("x"); setLastModified(kept) }
            dir.resolve("2026-12-22.txt").apply { writeText("x"); setLastModified(at("2026-12-22 18:00")) }
            fun first() = DailyCopies.rebuildOrder(listOf(dir), at("2026-12-22 19:00")) { 0L }.first().name
            assertEquals("2026-12-22.txt", first())
            // The kept one synced again by a cloud folder: its name says when it was made.
            dir.listFiles()!!.first { "before" in it.name }.setLastModified(at("2026-12-22 18:50"))
            assertEquals("2026-12-22.txt", first())
        } finally { dir.deleteRecursively() }
    }

    @Test fun `a replaced or joined book gets today's copy at once`() {
        val main = listOf("src/main", "desktop/src/main").map { java.io.File(it, "kotlin/com/innovation313/roshankhata/desktop/Main.kt") }.first { it.isFile }.readText()
        assertTrue(Regex("fun bookIsNew\\(\\).*bookCopyTick\\+\\+").containsMatchIn(main))
        assertTrue(main.contains("reload++; bookCopyTick++ }"))
        assertTrue(main.substringAfter("LaunchedEffect(bookCopyTick) {").substringBefore("var printer by").contains("DailyCopies.makeToday(dao, settings, dailyDir, refresh = true)"))
    }
}
