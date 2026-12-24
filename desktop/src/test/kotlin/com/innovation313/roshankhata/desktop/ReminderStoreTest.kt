package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.ReminderLadder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.file.Files

/**
 * The computer's reminder ladder (Marhala 4, 25 Oct 2026): what it counts is kept per business beside the
 * books, read back by the next opening, and the next reminder climbs a step until the customer pays.
 */
class ReminderStoreTest {

    @Test
    fun `reminders opened are counted per business and kept across openings`() {
        val home = Files.createTempDirectory("rk-reminders").toFile()
        try {
            val day = 24L * 60 * 60 * 1000
            val store = ReminderStore.forBusiness(home, 1L)
            assertNull(store.state(7L))
            store.record(7L, 5_000.0, now = 100 * day)
            store.record(7L, 5_000.0, now = 101 * day)
            // Opened again (the app restarted): two reminders, so the next is the serious one.
            val again = ReminderStore.forBusiness(home, 1L)
            assertEquals(2, again.state(7L)!!.count)
            assertEquals(ReminderLadder.SERIOUS, ReminderLadder.step(again.state(7L), 5_000.0, 102 * day))
            // A payment since starts the chase again — at the step he paid after (the plain one, 2 Nov 2026).
            assertEquals(ReminderLadder.PLAIN, ReminderLadder.step(again.state(7L), 3_000.0, 102 * day))
            // Another business keeps its own.
            assertNull(ReminderStore.forBusiness(home, 2L).state(7L))
        } finally {
            home.deleteRecursively()
        }
    }

    @Test
    fun `reminders a restore put beside the book are seen by the open window`() {
        // 22 Dec 2026, RK-030: the owner's backup carries them, written by FileShopSettings under a window already open.
        val home = Files.createTempDirectory("rk-reminders-restored").toFile()
        try {
            val store = ReminderStore.forBusiness(home, 1L)
            store.record(7L, 5_000.0, now = 1_795_000_000_000L)
            val settings = com.innovation313.roshankhata.data.FileShopSettings(java.io.File(home, "shop.properties"))
            assertEquals(setOf("7"), settings.habits().files.getValue("reminder_ladder").keys)
            val later = "s:" + ReminderLadder.encode(ReminderLadder.State(4, 1L, 1_796_000_000_000L, 900.0))
            settings.setHabits(com.innovation313.roshankhata.data.ShopHabits(mapOf("reminder_ladder" to mapOf("7" to later, "9" to later))))
            java.io.File(home, "reminders_b1.properties").setLastModified(1_790_000_000_000L)
            assertEquals(4, store.state(7L)!!.count)
            store.record(9L, 900.0, now = 1_796_000_100_000L)
            assertEquals("and the next one is written over them, not over the old", 4, ReminderStore.forBusiness(home, 1L).state(7L)!!.count)
        } finally {
            home.deleteRecursively()
        }
    }

    @Test
    fun `a customer reminded today on this computer is known to be reminded today`() {
        // Follow-up's "to remind today" never went down on Windows (25 Oct 2026, the audit).
        val home = Files.createTempDirectory("rk-reminded").toFile()
        try {
            val utc = java.util.TimeZone.getTimeZone("UTC")
            val day = 24L * 60 * 60 * 1000
            val store = ReminderStore.forBusiness(home, 1L)
            store.record(7L, 5_000.0, now = 100 * day + 9 * 3_600_000L)
            store.record(8L, 2_000.0, now = 99 * day + 20 * 3_600_000L)
            assertEquals(setOf(7L), store.openedToday(now = 100 * day + 18 * 3_600_000L, tz = utc))
            assertEquals(emptySet<Long>(), store.openedToday(now = 101 * day, tz = utc))
            // Kept across openings, as the ladder is.
            assertEquals(setOf(7L), ReminderStore.forBusiness(home, 1L).openedToday(now = 100 * day + 23 * 3_600_000L, tz = utc))
        } finally {
            home.deleteRecursively()
        }
    }

    /** BC-3215: a file that will not open (a folder in its place here) is not an empty one, and nothing is written over it. */
    @Test
    fun aFileThatCannotBeReadIsNotWrittenOver() {
        val at = java.nio.file.Files.createTempDirectory("rk-reminders").toFile().resolve("reminders.properties")
        at.mkdirs()
        ReminderStore(at).record(7L, 500.0)
        org.junit.Assert.assertTrue("still what it was", at.isDirectory && at.list()!!.isEmpty())
        org.junit.Assert.assertFalse("no half-made file beside it", java.io.File(at.path + ".tmp").exists())
    }

    /** BC-3214: a notice nobody could see is not marked as said. */
    @Test
    fun aNoticeNobodySawIsStillToBeSaid() {
        val s = DeskSource.kotlin("Reminders.kt")
        org.junit.Assert.assertTrue(s.contains("val t = icon(appName) ?: return false"))
        org.junit.Assert.assertTrue(s.contains("if (show(appName, title, text, open)) prefs.setRemindedDay(day, businessId)"))
    }
}
