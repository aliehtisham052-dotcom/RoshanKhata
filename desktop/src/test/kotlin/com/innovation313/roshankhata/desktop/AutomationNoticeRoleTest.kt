package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.Automations
import com.innovation313.roshankhata.data.LedgerAlerts
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.desktopWords
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** H4-13: the tray and the bell show the shop's totals only to who may open the reports. */
class AutomationNoticeRoleTest {

    private val words = desktopWords(Locale.ENGLISH)

    @Test
    fun `the day's and the month's figures wait for the owner`() {
        for (kind in listOf(Automations.Kind.DAY_END, Automations.Kind.MONTH)) {
            val n = Automations.Notice(kind, "title", "Sales Rs 184,500")
            assertEquals(words.text(W.notif_open_to_see), noticeBody(n, maySeeReports = false, words = words))
            assertEquals("Sales Rs 184,500", noticeBody(n, maySeeReports = true, words = words))
        }
        val cheque = Automations.Notice(Automations.Kind.CHEQUES, "title", "1 cheque")
        assertEquals("1 cheque", noticeBody(cheque, maySeeReports = false, words = words))
    }

    @Test
    fun `the bell drops only the cash-flow row`() {
        val all = LedgerAlerts.Kind.entries.map { LedgerAlerts.Alert(it, it.name, "") }
        assertEquals(all, bellFor(all, maySeeReports = true))
        val seen = bellFor(all, maySeeReports = false).map { it.kind }
        assertFalse(LedgerAlerts.Kind.CASHFLOW in seen)
        assertEquals(all.size - 1, seen.size)
    }
}
