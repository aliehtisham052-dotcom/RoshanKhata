package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.EntryWithParty
import com.innovation313.roshankhata.data.ReportWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Paper and Excel carry only rows read for the window they name (22 Dec 2026, the audit): Today clicked over a month's
 * rows, and Preview at once, printed "Today" over the month.
 */
class ReportWindowRowsTest {

    private val month = ReportAsk(1_000L, null, ReportWindow.MONTH)
    private val today = ReportAsk(9_000L, null, ReportWindow.TODAY)

    @Test
    fun `another window's rows are never handed out for the one asked`() {
        val load: LoadState<Windowed<ReportAsk, String>> = LoadState.Ready(Windowed(month, "the month's rows"))
        assertEquals("the month's rows", load.answers(month)?.rows)
        assertNull(load.answers(today))
    }

    @Test
    fun `nothing is handed out while reading or after a failed read`() {
        val reading: LoadState<Windowed<ReportAsk, String>> = LoadState.Reading
        val failed: LoadState<Windowed<ReportAsk, String>> = LoadState.Failed
        assertNull(reading.answers(month))
        assertNull(failed.answers(month))
    }

    @Test
    fun `the sums and the days come with the rows`() {
        fun e(id: Long, amount: Double, gave: Boolean, at: Long) =
            EntryWithParty(id = id, partyId = id % 2, partyName = "Kamran", amount = amount, isGiven = gave, note = null, entryNumber = "RK-00000$id", timestamp = at)
        val noon = 1_760_000_000_000L
        val r = ReportRead(listOf(e(1, 500.0, true, noon), e(2, 200.0, false, noon + 86_400_000L), e(3, 100.0, true, noon + 60_000L)))
        assertEquals(600.0, r.gave, 0.0)
        assertEquals(200.0, r.got, 0.0)
        assertEquals(2, r.byDay.size)
        assertEquals("the newest day first", listOf(2L), r.byDay.first().second.map { it.id })
        assertEquals("the newest first in a day", listOf(3L, 1L), r.byDay.last().second.map { it.id })
    }

    @Test
    fun `each report page prints from the window its rows came with`() {
        for (page in listOf("ReportPane.kt", "RegisterPane.kt", "SalesReportPane.kt")) {
            val src = source(page)
            assertTrue("$page asks whose rows these are", src.contains("load.answers(asked)"))
            assertTrue("$page: its buttons wait for them", Regex("""enabled = current( != null)?\)""").containsMatchIn(src))
        }
    }

    private fun source(name: String): String {
        val rel = "src/main/kotlin/com/innovation313/roshankhata/desktop/$name"
        return listOf(File(rel), File("desktop/$rel")).first { it.isFile }.readText().replace("\r\n", "\n")
    }
}
