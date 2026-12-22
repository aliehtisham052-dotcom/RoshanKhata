package com.innovation313.roshankhata.desktop

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** RK-286: the arrows walk the party list. */
class PartyListArrowsTest {

    @Test
    fun `one row at a time and never past an end`() {
        assertEquals(0, partyStep(Key.DirectionDown, -1, 3))
        assertEquals(2, partyStep(Key.DirectionDown, 1, 3))
        assertNull(partyStep(Key.DirectionDown, 2, 3))
        assertEquals(0, partyStep(Key.DirectionUp, 1, 3))
        assertNull(partyStep(Key.DirectionUp, 0, 3))
        assertNull(partyStep(Key.DirectionUp, -1, 3))
        assertNull(partyStep(Key.DirectionDown, -1, 0))
        assertNull(partyStep(Key.Enter, 1, 3))
    }
}
