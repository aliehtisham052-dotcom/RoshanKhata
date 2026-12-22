package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.LedgerAlerts
import org.junit.Assert.assertEquals
import org.junit.Test

/** H4-13: the cash-flow row, which carries the shop's figure, is only for those who may open the reports. */
class BellRoleTest {

    private val rows = listOf(
        LedgerAlerts.Alert(LedgerAlerts.Kind.CHEQUE, "Cheque", "Hina"),
        LedgerAlerts.Alert(LedgerAlerts.Kind.CASHFLOW, "Short week", "")
    )

    @Test
    fun `a cashier does not see the cash-flow row`() {
        assertEquals(listOf(LedgerAlerts.Kind.CHEQUE), alertsFor(rows, reports = false).map { it.kind })
        assertEquals(2, alertsFor(rows, reports = true).size)
    }
}
