package com.innovation313.roshankhata.desktop

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** R6a-20 (BC-3312): after a damaged book was rebuilt from an older copy, the outside folder's own copy of today is not written over. */
class OutsideAfterRebuildTest {
    @Test fun `today's copy on the stick is set aside once, also when the stick comes days of work later`() = runBlocking {
        val home = Files.createTempDirectory("rk-rebuilt").toFile()
        try {
            val own = home.resolve("daily/b1"); val stick = home.resolve("stick/Business-1 (PC)")
            val now = System.currentTimeMillis()
            assertTrue("an ordinary day touches nothing", DailyCopies.setAsideNewer(stick, own, now))
            DailyCopies.bookRebuilt(own)
            assertTrue("no stick yet: nothing to keep", DailyCopies.setAsideNewer(stick, own, now))
            assertTrue("and it is still remembered", own.resolve("rebuilt.mark").isFile)
            stick.mkdirs()
            val day = java.time.LocalDate.now().toString()
            stick.resolve("$day.txt").writeText("the newer book")
            assertTrue(DailyCopies.setAsideNewer(stick, own, now))
            assertFalse(stick.resolve("$day.txt").exists())
            val kept = DailyCopies.list(stick).single()
            assertEquals("the newer book", kept.readText())
            assertEquals(DailyCopies.Kind.BEFORE_RESTORE, DailyCopies.kindOf(kept))
        } finally { home.deleteRecursively() }
    }

    @Test fun `every outside copy goes through it`() {
        val s = DeskSource.of("Main.kt")
        assertEquals(Regex("DailyCopies\\.makeOutside\\(").findAll(s).count(), Regex("DailyCopies\\.makeOutside\\(.*, dailyDir\\)").findAll(s).count())
        assertTrue("if (book.corruptKept != null) withContext(Dispatchers.IO) { DailyCopies.bookRebuilt(dailyDir) }" in s)
    }
}
