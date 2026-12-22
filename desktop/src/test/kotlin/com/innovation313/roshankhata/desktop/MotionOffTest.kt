package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-246: Home does not rise where Windows' animation effects are off. */
class MotionOffTest {

    @Test
    fun `Home stands in its place at once`() {
        val t = DeskSource.text("HomePane.kt")
        assertTrue(t.contains("Animatable(if (DeskMotion.on) 0f else 1f)"))
        assertTrue(t.contains("if (appear.value < 1f) appear.animateTo("))
        // The other two pages move only through `eased`, which asks the same switch.
        for (f in listOf("KhataList.kt", "KhataCustomer.kt")) assertFalse(f, DeskSource.text(f).contains("tween("))
    }
}
