package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.CalcKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-186: after "=" a digit starts the next sum; an operator or % builds on the answer; back edits it. */
class CalcAfterEqualsTest {

    private fun settled() = CalcKeys().apply { digit("850"); operator("*"); digit("4"); settle("3400") }

    @Test fun `a digit, 00 or the dot starts afresh`() {
        assertEquals("5", settled().apply { digit("5") }.expression)
        assertEquals("00", settled().apply { digit("00") }.expression)
        assertEquals(".", settled().apply { digit(".") }.expression)
        assertEquals("57", settled().apply { digit("5"); digit("7") }.expression)
    }

    @Test fun `an operator or a percent builds on the answer`() {
        assertEquals("3400+5", settled().apply { operator("+"); digit("5") }.expression)
        assertEquals("3400%", settled().apply { percent() }.expression)
        assertEquals("3400-10%", settled().apply { operator("-"); digit("10"); percent() }.expression)
    }

    @Test fun `back edits the answer, and a digit then goes on with it`() {
        assertEquals("3405", settled().apply { back(); digit("5") }.expression)
    }

    @Test fun `the state is kept with the screen`() {
        val kept = settled()
        assertTrue(kept.settled)
        assertEquals("5", CalcKeys(kept.expression, kept.settled).apply { digit("5") }.expression)
        assertTrue(BatchSource.code("CalculatorActivity.kt").contains("putBoolean(STATE_SETTLED, keys.settled)"))
    }

    @Test fun `the keys keep their old rules`() {
        val k = CalcKeys()
        k.operator("+"); assertEquals("", k.expression)
        k.operator("-"); assertEquals("-", k.expression)
        k.clear(); k.digit("1"); k.digit("."); k.digit("."); assertEquals("1.", k.expression)
        k.digit("5"); k.operator("+"); k.operator("*"); assertEquals("1.5*", k.expression)
        k.digit("8"); k.percent(); k.percent(); k.digit("3"); assertEquals("1.5*8%", k.expression)
        k.clear(); k.back(); assertEquals("", k.expression)
    }

}
