package com.innovation313.roshankhata.data

import org.junit.Assert.assertArrayEquals
import org.junit.Test

/** One rule for the phone's and the computer's drawer (BC-3264): the same drawer opens from both. */
class DrawerPulseTest {
    @Test fun `the plain pulse, the other pin and the longer push`() {
        assertArrayEquals(EscPos.DRAWER_KICK, EscPos.pulse(otherPin = false, longer = false))
        assertArrayEquals(byteArrayOf(0x1B, 0x70, 1, 0x19, 0xFA.toByte()), EscPos.pulse(otherPin = true, longer = false))
        assertArrayEquals(byteArrayOf(0x1B, 0x70, 1, 100, 0xFA.toByte()), EscPos.pulse(otherPin = true, longer = true))
        assertArrayEquals("the shared one is not touched", byteArrayOf(0x1B, 0x70, 0, 0x19, 0xFA.toByte()), EscPos.DRAWER_KICK)
    }
}
