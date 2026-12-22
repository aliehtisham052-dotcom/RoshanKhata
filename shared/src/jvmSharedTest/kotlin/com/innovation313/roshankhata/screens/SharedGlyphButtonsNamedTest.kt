package com.innovation313.roshankhata.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-137: a button that shows only a sign has a spoken name. */
class SharedGlyphButtonsNamedTest {
    @Test
    fun oneRemoveButtonIsUsedEverywhere() {
        assertEquals("the ✕ is drawn in one place", 1, SharedScreenSource.all.values.sumOf { it.split("Text(\"✕\"").size - 1 })
        assertTrue(SharedScreenSource.all.getValue("OrdersScreen.kt").contains("word(W.cd_remove_item, what)"))
    }

    @Test
    fun thePadsSignsHaveWords() {
        val code = SharedScreenSource.all.getValue("CalcBox.kt")
        for (k in listOf("÷", "×", "−", "+", "=", "⌫", "C")) assertTrue(k, code.contains("\"$k\" -> W."))
        assertTrue(code.contains("semantics { contentDescription = calculator }"))
    }

    @Test
    fun theDayStepsHaveWords() {
        val code = SharedScreenSource.all.getValue("DayBookScreen.kt")
        assertTrue(code.contains("contentDescription = previous") && code.contains("contentDescription = next"))
    }
}
