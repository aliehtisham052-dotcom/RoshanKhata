package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Calc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** BC-3107 (R2a-19, R2a-37): what a money box means is what the book writes; under half a paisa is no amount, not an entry of Rs 0. */
class MoneyBoxNothingLeftTest {
    @Test fun `a figure that rounds to nothing is no amount`() {
        for (nothing in listOf("0.004", "0.0049", "1/1000", "0", "", "-500", "abc")) assertNull(nothing, Calc.evalMoney(nothing))
        assertEquals(0.01, Calc.evalMoney("0.005")!!, 0.0)
        assertEquals(333.33, Calc.evalMoney("1000/3")!!, 0.0)
        assertEquals(1_500.5, Calc.evalMoney("1,500.50")!!, 0.0)
        // A quantity keeps its decimals.
        assertEquals(0.004, Calc.evalAmount("0.004")!!, 0.0)
    }
}
