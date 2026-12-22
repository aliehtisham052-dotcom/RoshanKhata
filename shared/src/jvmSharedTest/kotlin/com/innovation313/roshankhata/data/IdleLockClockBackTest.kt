package com.innovation313.roshankhata.data

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** H3-16 (22 Dec 2026): the counter's idle time runs on a clock nobody can set back. */
class IdleLockClockBackTest {

    private var ticks = 1_000L

    @Before fun counter() {
        Access.resetForTest()
        Access.clock = { ticks }
        Access.switchCounterMode(true)
    }

    @After fun clean() { Access.clock = null; Access.resetForTest() }

    @Test fun `five idle minutes end the owner's session, counted on the clock that only goes forward`() {
        Access.signInOwner()
        ticks += Access.ELEVATED_IDLE_MS - 1
        assertFalse(Access.expireIfIdle())
        Access.touch()
        ticks += Access.ELEVATED_IDLE_MS - 1
        assertFalse("a touch starts the five minutes again", Access.expireIfIdle())
        ticks += 1
        assertTrue(Access.expireIfIdle())
        assertTrue(Access.locked)
    }

    @Test fun `the defaults never read the wall clock`() {
        // The wall clock is some 1.7 trillion here and [ticks] a few thousand: were one of them still the wall clock, the
        // session would end at once or never.
        Access.signIn(Staff(id = 3, name = "Kamran", monthlySalary = 0.0, role = Role.MANAGER))
        Access.touch()
        assertFalse(Access.expireIfIdle())
        ticks += Access.ELEVATED_IDLE_MS
        Access.touch()
        assertTrue("the touch that finds it idle ends it", Access.locked)
    }

    @Test fun `a platform clock set later starts the count again`() {
        Access.clock = null
        Access.signInOwner()
        ticks = 5L
        Access.clock = { ticks }
        assertFalse(Access.expireIfIdle())
        ticks += Access.ELEVATED_IDLE_MS
        assertTrue(Access.expireIfIdle())
    }
}
