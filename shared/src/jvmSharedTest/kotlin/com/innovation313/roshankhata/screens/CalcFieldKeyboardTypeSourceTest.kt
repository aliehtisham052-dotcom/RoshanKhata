package com.innovation313.roshankhata.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** RK-215: every number box asks for a keypad with a point; 2.5 kg could not be typed. */
class CalcFieldKeyboardTypeSourceTest {
    @Test
    fun everyKindHasAPoint() {
        val code = SharedScreenSource.all.getValue("CalcBox.kt")
        assertEquals(1, Regex("""keyboardType = KeyboardType\.Decimal""").findAll(code).count())
        assertFalse(code.contains("KeyboardType.Number"))
    }
}
