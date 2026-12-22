package com.innovation313.roshankhata.desktop

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** After "=", a digit starts a new sum and an operator goes on from the answer: 850 x 4 = then 5 read 34005 (22 Dec 2026). */
class CalcAfterEqualsDeskTest {

    @Before @After
    fun empty() { CalcMemory.press("AC"); CalcMemory.history.clear() }

    private fun keys(s: String) = s.split(' ').forEach { CalcMemory.press(it) }

    @Test
    fun `a digit after the answer starts afresh`() {
        keys("8 5 0 × 4 =")
        assertEquals("3400", CalcMemory.text)
        keys("5")
        assertEquals("5", CalcMemory.text)
        keys("0")
        assertEquals("the figure being typed goes on", "50", CalcMemory.text)
    }

    @Test
    fun `an operator, percent and backspace go on from the answer`() {
        keys("8 5 0 × 4 = +")
        assertEquals("3400+", CalcMemory.text)
        keys("AC 8 5 0 × 4 = ⌫")
        assertEquals("340", CalcMemory.text)
        keys("5")
        assertEquals("3405", CalcMemory.text)
    }

    @Test
    fun `the keyboard follows the same rule`() {
        keys("8 5 0 × 4 =")
        CalcMemory.typed("34005")
        assertEquals("5", CalcMemory.text)
        keys("AC 8 5 0 × 4 =")
        CalcMemory.typed("3400-")
        assertEquals("3400-", CalcMemory.text)
    }
}
