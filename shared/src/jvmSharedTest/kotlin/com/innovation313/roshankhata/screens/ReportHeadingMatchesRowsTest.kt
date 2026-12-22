package com.innovation313.roshankhata.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-211, RK-270: the report's heading comes from the reading its rows come from, and its Excel gets plain figures. */
class ReportHeadingMatchesRowsTest {
    private val code = SharedScreenSource.all.getValue("SalesReportScreen.kt")

    @Test
    fun theHeadingIsTheReadings() {
        assertTrue(code.contains("periodLabel(loaded.period, loaded.custom)"))
        assertTrue(code.contains("shown.period != period || shown.custom != custom"))
        val effect = SharedScreenSource.between(code, "LaunchedEffect(period", "Column(modifier")
        assertTrue("nothing old is shared while a period is read", effect.indexOf("onReport?.invoke(null)") in 0 until effect.indexOf("readOf"))
    }

    @Test
    fun theFileHoldsFiguresNotWords() {
        assertTrue(code.contains("onRows?.invoke(heading, cellHead, cellRows)"))
        val cells = SharedScreenSource.between(code, "fun reportCells(", "fun periodLabel(")
        assertFalse(cells.contains("signedIfNegative"))
        assertEquals("only inside the cost's own label", 1, Regex("""Format\.money\(""").findAll(cells).count())
        assertFalse("the first column is named", cells.contains("listOf(\"\""))
    }
}
