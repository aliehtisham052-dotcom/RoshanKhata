package com.innovation313.roshankhata

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The watchdog itself (the ANR audit of 2 Dec 2026, "Tests to add" 1): a test that relies on it must know it sees a
 * stalled main thread, keeps the stack of the stall, and fails a budget it was given. On the CI emulator.
 */
@RunWith(AndroidJUnit4::class)
class MainThreadWatchdogTest {

    @Test
    fun aMainThreadHeldIsMeasuredAndWhereItWasHeldIsKept() {
        val watch = MainThreadWatchdog().start()
        InstrumentationRegistry.getInstrumentation().runOnMainSync { holdTheMainThread(400L) }
        val seen = watch.stop()
        assertTrue("a 400 ms hold measured as ${seen.longestGapMs} ms", seen.longestGapMs >= 400L)
        assertTrue("the stall is the gap past one period: ${seen.stallMs}", seen.stallMs >= 400L - MainThreadWatchdog.PERIOD_MS)
        assertTrue(
            "the stack at the stall names the line holding the main thread: ${seen.stack.take(6)}",
            seen.stack.any { it.methodName.contains("holdTheMainThread") }
        )
    }

    @Test
    fun aBudgetPassedFailsWithTheLineAndOneKeptPasses() {
        val watch = MainThreadWatchdog().start()
        InstrumentationRegistry.getInstrumentation().runOnMainSync { holdTheMainThread(250L) }
        val seen = watch.stop()
        val failure = runCatching { seen.assertGapUnder(100L, "a 250 ms hold") }.exceptionOrNull()
        if (failure !is AssertionError) fail("a 250 ms hold passed a 100 ms budget (${seen.longestGapMs} ms)")
        assertTrue(failure?.message.orEmpty(), failure?.message.orEmpty().contains("budget 100 ms"))
        // Generous on purpose: an idle main thread on a loaded emulator still answers well within 5 s.
        seen.assertGapUnder(5_000L, "the same hold against 5 s")
    }

    @Test
    fun anIdleMainThreadKeepsBeating() {
        val (_, seen) = MainThreadWatchdog.during { Thread.sleep(300L) }
        assertTrue("an idle main thread beat ${seen.beats} times in 300 ms", seen.beats >= 3)
    }

    @Test
    fun startingOnTheMainThreadIsRefused() {
        var refused = false
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            refused = runCatching { MainThreadWatchdog().start() }.isFailure
        }
        assertTrue("the watchdog started from the main thread would measure itself", refused)
    }

    private fun holdTheMainThread(ms: Long) = Thread.sleep(ms)
}
