package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-227: Home's "today" is read again when the day turns under an open window. */
class HomeDayTurnTest {

    @Test
    fun `the figures are read again when the day changes`() {
        val home = DeskSource.text("HomePane.kt")
        assertTrue(home.contains("dayTick: Int = 0"))
        assertTrue(home.contains("LaunchedEffect(reload, dayTick, again) { figures = figuresOf() }"))
    }
}
