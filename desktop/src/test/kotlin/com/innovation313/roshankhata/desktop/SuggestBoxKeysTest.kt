package com.innovation313.roshankhata.desktop

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Test

/** RK-234: the suggestion list answers the arrows and Enter. */
class SuggestBoxKeysTest {

    @Test
    fun `down walks in, up walks out, Enter takes the row`() {
        assertEquals(SuggestStep.Move(0), suggestKey(Key.DirectionDown, -1, 3))
        assertEquals(SuggestStep.Move(2), suggestKey(Key.DirectionDown, 2, 3))
        assertEquals(SuggestStep.Move(-1), suggestKey(Key.DirectionUp, 0, 3))
        assertEquals(SuggestStep.Pick(1), suggestKey(Key.Enter, 1, 3))
    }

    @Test
    fun `while he only types, every key is the box's own`() {
        assertEquals(SuggestStep.None, suggestKey(Key.Enter, -1, 3))
        assertEquals(SuggestStep.None, suggestKey(Key.DirectionUp, -1, 3))
        assertEquals(SuggestStep.None, suggestKey(Key.A, 1, 3))
        assertEquals(SuggestStep.None, suggestKey(Key.DirectionDown, -1, 0))
    }
}
