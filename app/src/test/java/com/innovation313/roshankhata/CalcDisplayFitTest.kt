package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-187: the sum and its answer shrink into their boxes, and the newest digits stay in sight. */
class CalcDisplayFitTest {

    @Test fun `both lines shrink, in boxes whose height does not follow the text`() {
        for ((id, min) in listOf("tvExpression" to 18f, "tvResult" to 14f)) {
            val v = BatchSource.view("activity_calculator", id)
            assertEquals("uniform", v.getAttribute("app:autoSizeTextType"))
            assertEquals(min, BatchSource.dp(v.getAttribute("app:autoSizeMinTextSize")), 0f)
            assertTrue("$id: Android cannot size text to a height that follows it", v.getAttribute("android:layout_height") != "wrap_content")
        }
        val render = BatchSource.body(BatchSource.code("CalculatorActivity.kt"), "render")
        assertTrue(render.contains("bringPointIntoView(tvExpression.text.length)"))
        assertTrue("the too-large sentence may take three lines", render.contains("if (value != null) 1 else 3"))
    }

    @Test fun `the operator keys shrink their signs at large text`() {
        for (id in listOf("btnDivide", "btnMultiply", "btnMinus", "btnPlus", "btnEquals"))
            assertEquals(id, "uniform", BatchSource.view("activity_calculator", id).getAttribute("app:autoSizeTextType"))
    }

}
