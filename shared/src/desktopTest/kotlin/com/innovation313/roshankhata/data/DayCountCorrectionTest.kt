package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/**
 * 21 Dec 2026 review, L2 (BC-1575): correcting a closed day's count wrote a second DAY_CLOSED row, so the count sheet's
 * "closed by" named whoever corrected the figure; and the phone's correction took a minus figure the close form refuses.
 * [KhataDao.correctDayClose] keeps who closed the day, writes DAY_COUNT_CORRECTED with the old figure, and refuses a
 * count below nought. Invented names and figures.
 */
class DayCountCorrectionTest {

    @Test
    fun `a correction keeps who closed the day and names the corrector only in Who did what`() = runBlocking {
        val dir = Files.createTempDirectory("rk-day-correct").toFile()
        val db = DesktopDatabase.open(dir.resolve("khata.db"))
        try {
            val dao = db.khataDao()
            val now = System.currentTimeMillis()
            dao.saveDayClose(DayClose(day = DayCloseMath.dayOf(now), opening = 1_000.0, cashIn = 4_500.0, cashOut = 500.0,
                counted = 4_900.0, closedAt = now), user = "Imran")
            val closed = dao.lastDayClose(now + 1)!!
            assertEquals("Imran", dao.dayCloseUser(closed.id))

            // The owner corrects the count to 5,000 (null user: the owner).
            assertTrue(dao.correctDayClose(closed.id, 5_000.0, "recounted", user = null))
            val after = dao.lastDayClose(now + 1)!!
            assertEquals(closed.id, after.id)
            assertEquals(closed.uid, after.uid)
            assertEquals(closed.closedAt, after.closedAt)
            assertEquals(5_000.0, after.counted, 0.0)
            assertEquals("recounted", after.note)
            assertEquals("closed by stays the closer", "Imran", dao.dayCloseUser(closed.id))

            val audit = dao.allAuditForBackup().filter { it.refTable == "day_close" && it.refId == closed.id }
            val corrected = audit.single { it.action == AuditAction.DAY_COUNT_CORRECTED }
            assertNull("the corrector (the owner) is on the correction's row", corrected.user)
            assertEquals("5,000.00 (4,900.00 / -100.00)", corrected.detail)
            assertEquals(1, audit.count { it.action == AuditAction.DAY_CLOSED })
        } finally {
            db.close(); dir.deleteRecursively()
        }
    }

    @Test
    fun `a count below nought is refused and nothing is written`() = runBlocking {
        val dir = Files.createTempDirectory("rk-day-correct-minus").toFile()
        val db = DesktopDatabase.open(dir.resolve("khata.db"))
        try {
            val dao = db.khataDao()
            val now = System.currentTimeMillis()
            dao.saveDayClose(DayClose(day = DayCloseMath.dayOf(now), opening = 0.0, cashIn = 800.0, cashOut = 0.0,
                counted = 800.0, closedAt = now), user = null)
            val closed = dao.lastDayClose(now + 1)!!
            val refused = runCatching { dao.correctDayClose(closed.id, -500.0, "typo") }
            assertTrue(refused.exceptionOrNull() is IllegalArgumentException)
            assertEquals(800.0, dao.lastDayClose(now + 1)!!.counted, 0.0)
            assertFalse(dao.allAuditForBackup().any { it.action == AuditAction.DAY_COUNT_CORRECTED })
            assertFalse("no such count: nothing written", dao.correctDayClose(closed.id + 99, 10.0, "x"))
        } finally {
            db.close(); dir.deleteRecursively()
        }
    }
}
