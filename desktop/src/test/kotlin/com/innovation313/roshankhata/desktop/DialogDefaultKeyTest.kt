package com.innovation313.roshankhata.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-245 (W1-44): Ctrl+Enter presses a dialog's one accent button, Enter alone only where nothing is typed. */
class DialogDefaultKeyTest {

    @Test
    fun `the keys that answer`() {
        val a = DialogAnswer()
        assertTrue(a.takes(KeyEventType.KeyDown, Key.Enter, ctrl = true))
        assertTrue(a.takes(KeyEventType.KeyDown, Key.NumPadEnter, ctrl = true))
        assertFalse(a.takes(KeyEventType.KeyDown, Key.Enter, ctrl = false))
        assertFalse(a.takes(KeyEventType.KeyUp, Key.Enter, ctrl = true))
        a.plainEnter = true
        assertTrue(a.takes(KeyEventType.KeyDown, Key.Enter, ctrl = false))
    }

    @Test
    fun `one enabled answer is pressed, a grey one or two are not`() {
        val a = DialogAnswer()
        var saved = 0
        assertFalse(a.press())
        val save: () -> (() -> Unit)? = { { saved++ } }
        val grey: () -> (() -> Unit)? = { null }
        a.add(save)
        assertTrue(a.press())
        assertEquals(1, saved)
        a.add(grey)
        assertFalse(a.press())
        a.remove(save)
        assertFalse(a.press())
        assertEquals(1, saved)
    }
}
