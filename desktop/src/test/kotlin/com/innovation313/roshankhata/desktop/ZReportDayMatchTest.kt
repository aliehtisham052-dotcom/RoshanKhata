package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.DesktopDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** RK-211: one step back and Preview at once printed the old day's sales under the new date. */
class ZReportDayMatchTest {

    @Test
    fun `only the day asked for is shown or printed`() {
        val dir = Files.createTempDirectory("rk-zday").toFile()
        val db = DesktopDatabase.open(dir.resolve("khata.db"))
        try {
            val figures = runBlocking { DayFigures.of(db.khataDao(), 20_000L) }
            assertEquals(20_000L, shownDay(LoadState.Ready(figures), 20_000L)?.day)
            assertNull("the arrows moved on", shownDay(LoadState.Ready(figures), 19_999L))
            assertNull(shownDay(LoadState.Reading, 20_000L))
            assertNull(shownDay(LoadState.Failed, 20_000L))
        } finally {
            db.close(); dir.deleteRecursively()
        }
    }

    @Test
    fun `the page prints from the loaded day alone`() {
        val s = paneSource("CashbookPane.kt").between("fun ZReportDialog(", "internal class DayFigures(")
        assertTrue(s.contains("val loaded = shownDay(state, day)") && s.contains("val report = loaded?.report") && s.contains("val rows = loaded?.rows"))
        assertTrue(s.contains("enabled = report != null"))
    }
}
