package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.text.SimpleDateFormat
import java.util.Locale

/** One day with the clock a year ahead left a copy "newer" than every later one, and a damaged book was rebuilt from it (H3-01). */
class FutureDatedCopyIsNotNewestDeskTest {

    private val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ENGLISH).parse("2026-12-22 12:00")!!.time

    @Test
    fun `the days up to today come first, then the future ones by what they hold`() {
        val dir = Files.createTempDirectory("rk-future").toFile()
        try {
            for (d in listOf("2026-12-20", "2026-12-21", "2027-12-01", "2028-01-01")) dir.resolve("$d.txt").writeText("x")
            val asked = ArrayList<String>()
            val order = DailyCopies.rebuildOrder(listOf(dir), now) { f -> asked += f.name; if (f.name.startsWith("2027")) 900L else 100L }
            assertEquals(listOf("2026-12-21.txt", "2026-12-20.txt", "2027-12-01.txt", "2028-01-01.txt"), order.map { it.name })
            assertEquals("only the future ones are opened to be judged", setOf("2027-12-01.txt", "2028-01-01.txt"), asked.toSet())
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun `the clock is judged by the book's newest entry, not by one stray copy`() {
        val dir = Files.createTempDirectory("rk-future").toFile()
        try {
            dir.resolve("2027-12-01.txt").writeText("x")
            assertTrue("with nothing else known, the copy speaks", DailyCopies.clockBehind(dir, now))
            assertFalse("yesterday's entry says the clock is right", DailyCopies.clockBehind(dir, now, newestEntry = now - 86_400_000L))
            assertTrue("an entry a month ahead says it went back", DailyCopies.clockBehind(dir, now, newestEntry = now + 30 * 86_400_000L))
        } finally { dir.deleteRecursively() }
    }
}
