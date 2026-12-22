package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.BackupCodec
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.text.SimpleDateFormat
import java.util.Locale

/** What the Daily copies page says of a copy: why it was not taken, and the day it is of (22 Dec 2026, the audit). */
class DailyCopyWordsTest {

    private val words = desktopWords(Locale.ENGLISH)
    private fun failed(why: BackupCodec.ImportResult.Why) = refusedCopy(words, BackupCodec.ImportResult.Failed(why))
    private fun at(s: String) = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ENGLISH).parse(s)!!.time

    @Test
    fun `only a file that cannot be read or whose check sum fails is called damaged`() {
        val damaged = words.text(W.snapshot_unhealthy_title)
        assertEquals(damaged, failed(BackupCodec.ImportResult.Why.UNREADABLE).first)
        // 23 Dec 2026 (BC-2307): a file whose check sum no longer fits was changed or damaged after it was made; its own words say so
        assertEquals(damaged, failed(BackupCodec.ImportResult.Why.CHANGED).first)
        assertEquals(words.text(W.backup_err_changed), failed(BackupCodec.ImportResult.Why.CHANGED).second)
        for (why in BackupCodec.ImportResult.Why.values().toList() - BackupCodec.ImportResult.Why.UNREADABLE - BackupCodec.ImportResult.Why.CHANGED) {
            assertFalse("$why is called damage", failed(why).first == damaged)
            assertTrue("$why has its reason", failed(why).second.isNotBlank())
        }
        assertEquals(words.text(W.backup_pw_give_up), failed(BackupCodec.ImportResult.Why.WRONG_PASSWORD).second)
    }

    @Test
    fun `a copy is of the day in its name, whatever a cloud folder did to its time`() {
        val dir = Files.createTempDirectory("rk-words").toFile()
        try {
            val f = dir.resolve("2026-12-10.txt").apply { writeText("x"); setLastModified(at("2026-12-21 09:30")) }
            assertEquals(at("2026-12-10 00:00"), DailyCopies.dayStart(f))
            assertNull("the file's time is another day's: not shown", DailyCopies.madeAt(f))
            f.setLastModified(at("2026-12-10 18:05"))
            assertEquals(at("2026-12-10 18:05"), DailyCopies.madeAt(f))
            val kept = at("2026-12-10 11:20")
            val safety = dir.resolve("2026-12-10-before-restore-$kept.txt").apply { writeText("x"); setLastModified(at("2026-12-21 09:30")) }
            assertEquals("a safety copy's moment is in its name", kept, DailyCopies.madeAt(safety))
        } finally { dir.deleteRecursively() }
    }
}
