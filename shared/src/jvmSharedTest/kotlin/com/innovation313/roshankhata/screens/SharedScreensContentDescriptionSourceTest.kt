package com.innovation313.roshankhata.screens

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-123, RK-137: a drawing says its top figure, and what changes by itself is read out. */
class SharedScreensContentDescriptionSourceTest {
    @Test
    fun everyDrawingHasWords() = SharedScreenSource.all.forEach { (name, code) ->
        if (Regex("""\bCanvas\(""").containsMatchIn(code)) assertTrue(name, code.contains("clearAndSetSemantics { contentDescription = spoken }"))
    }

    @Test
    fun theChangeAndTheShiftsAnswerAreReadOut() {
        for (name in listOf("CounterSaleScreen.kt", "ShiftScreen.kt", "OrdersScreen.kt"))
            assertTrue(name, SharedScreenSource.all.getValue(name).contains("liveRegion = LiveRegionMode.Polite"))
    }
}
