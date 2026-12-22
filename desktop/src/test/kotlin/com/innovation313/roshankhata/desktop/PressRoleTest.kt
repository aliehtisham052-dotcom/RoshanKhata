package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-232: what is clickable says what it is, which one is chosen, and shows where the keyboard is. */
class PressRoleTest {

    @Test
    fun `press gives a role, a chosen state, a name and the keyboard ring`() {
        val press = DeskSource.function("Motion.kt", "fun Modifier.press(")
        listOf("role: Role = Role.Button", "role = role", "this.selected = it", "contentDescription = it", ".focusRing(focused && enabled, shape)").forEach {
            assertTrue(it, it in press)
        }
    }

    @Test
    fun `pills, two-way choices and the rail say which is chosen`() {
        assertTrue("selected = on" in DeskSource.function("Fluent.kt", "fun FluentPill("))
        assertTrue("selected = on" in DeskSource.function("Panes.kt", "fun TwoWay("))
        assertTrue("selected = on" in DeskSource.function("Panes.kt", "fun RailRow("))
        assertTrue("stateDescription = state" in DeskSource.function("Panes.kt", "fun GroupRow("))
    }

    @Test
    fun `a box says its label`() {
        assertTrue("(label ?: placeholder)?.let { contentDescription = it }" in DeskSource.function("Fluent.kt", "fun FluentField("))
    }

    @Test
    fun `a money figure takes the largest size that fits and the smallest when none does`() {
        assertEquals(0, firstThatFits(listOf(175, 143, 127, 111), 180))
        assertEquals(2, firstThatFits(listOf(175, 143, 127, 111), 130))
        assertEquals(3, firstThatFits(listOf(175, 143, 127, 111), 90))
    }
}
