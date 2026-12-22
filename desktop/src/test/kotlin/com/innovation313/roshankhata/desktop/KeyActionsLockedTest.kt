package com.innovation313.roshankhata.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-222: behind the PIN screen no key works, the counter's own F12 included; after the unlock it works once per press. */
class KeyActionsLockedTest {

    @Test
    fun `F12 on the PIN screen does not reach the ticket`() {
        while (OpenDialogs.count > 0) OpenDialogs.closed()
        var locked = true
        var posted = 0
        var gave = 0
        val keys = KeyActions().apply { shut = { locked }; this.gave = { gave++ } }
        fun f12() = keys.handle(KeyEventType.KeyDown, Key.F12, false) { posted++; true }
        assertFalse(f12())
        assertFalse(keys.handle(KeyEventType.KeyDown, Key.F2, false))
        assertEquals(0, posted + gave)
        locked = false
        assertTrue(f12())
        assertEquals(1, posted)
    }

    @Test
    fun `the window shuts the keys for App Lock and for the counter's sign-in`() {
        assertTrue("keys.shut = { !unlocked || com.innovation313.roshankhata.data.Access.locked }" in DeskSource.of("Main.kt"))
    }
}
