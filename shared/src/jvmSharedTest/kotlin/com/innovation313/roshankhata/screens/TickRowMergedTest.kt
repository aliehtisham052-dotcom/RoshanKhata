package com.innovation313.roshankhata.screens

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-287: a switch or tick box is one control with its words: the row is what is pressed. */
class TickRowMergedTest {
    @Test
    fun theInnerControlHasNoPressOfItsOwn() {
        var seen = 0
        SharedScreenSource.all.forEach { (name, code) ->
            for (call in listOf("Switch", "Checkbox", "RadioButton").flatMap { SharedScreenSource.calls(code.replace("androidx.compose.material3.", ""), it) }) {
                seen++
                assertTrue("$name: $call", call.contains("onCheckedChange = null") || call.contains("onClick = null"))
                assertTrue(name, code.contains(".toggleable(") || code.contains(".selectable("))
            }
        }
        assertTrue(seen > 0)
    }
}
