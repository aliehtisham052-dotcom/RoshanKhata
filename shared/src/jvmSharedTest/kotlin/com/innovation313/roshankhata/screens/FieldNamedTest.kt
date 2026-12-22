package com.innovation313.roshankhata.screens

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-284: a text box has a label that stays; a placeholder is gone at the first letter and names nothing. */
class FieldNamedTest {
    @Test
    fun everyBoxHasALabel() {
        var seen = 0
        SharedScreenSource.all.forEach { (name, code) ->
            for (call in SharedScreenSource.calls(code, "OutlinedTextField") + SharedScreenSource.calls(code, "CalcField").filterNot { it.contains("value: String") }) {
                seen++
                assertTrue("$name: ${call.take(90)}", call.contains("label = "))
            }
        }
        assertTrue("the check found the boxes", seen > 20)
    }
}
