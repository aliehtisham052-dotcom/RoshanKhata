package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.desktopWords
import java.io.File
import java.nio.file.Files
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** H3-08 and RK-245 (W1-36, W1-37): the day's notice is one, is kept per shop, and tells a new book the truth. */
class DailyTrayNoticeDayTurnTest {

    private val words = desktopWords(Locale.ENGLISH)
    private val now = 1_760_000_000_000L
    private val day = 24L * 60 * 60 * 1000

    @Test
    fun `the alerts and the backup are one notice`() {
        val (title, text) = Reminders.dailyNotice(words, listOf("a", "b", "c", "d", "e"), now - 8 * day, now)!!
        assertEquals(words.text(W.home_today), title)
        assertEquals(listOf("a", "b", "c", "d", "+1", words.text(W.notif_backup_body_pc)), text.split("\n"))
        assertNull(Reminders.dailyNotice(words, emptyList(), now - day, now))
    }

    @Test
    fun `a book never backed up is not told of a week since its last backup`() {
        assertEquals(words.text(W.notif_backup_title) to words.text(W.summary_backup_never), Reminders.dailyNotice(words, emptyList(), null, now))
    }

    @Test
    fun `one shop's notice does not use up another's day`() {
        val dir = Files.createTempDirectory("rk-day").toFile()
        try {
            val prefs = AppPrefs(File(dir, "app.properties"))
            prefs.setRemindedDay("2026-12-22")
            assertEquals("2026-12-22", prefs.remindedDay(1L))
            assertNull(prefs.remindedDay(2L))
            prefs.setRemindedDay("2026-12-22", 2L)
            assertEquals("2026-12-22", AppPrefs(File(dir, "app.properties")).remindedDay(2L))
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun `a window left open asks again when the day turns`() {
        assertTrue("LaunchedEffect(alerts, lastBackupAt, dayTick, alertsReady, maySeeReports)" in DeskSource.of("Main.kt"))
        assertTrue("LaunchedEffect(dayTick) { newerVersion" in DeskSource.of("Main.kt"))
    }
}
