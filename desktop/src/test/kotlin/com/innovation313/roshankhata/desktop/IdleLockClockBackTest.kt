package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** H3-16: App Lock counts quiet minutes on the running clock, so putting the computer's clock back does not hold it off. */
class IdleLockClockBackTest {

    @Test
    fun `fifteen quiet minutes lock`() {
        assertFalse(idleTooLong(1_000L, 1_000L + 15 * 60_000L))
        assertTrue(idleTooLong(1_000L, 1_001L + 15 * 60_000L))
    }

    @Test
    fun `the lock never mixes the two clocks`() {
        val lock = DeskSource.of("Main.kt").substringAfter("val lastInput = remember").substringBefore("var tradeTick")
        assertFalse("System.currentTimeMillis()" in lock)
        assertTrue("Access.touch(at)" in lock)
    }
}
