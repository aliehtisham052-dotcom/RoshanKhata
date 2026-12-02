package com.innovation313.roshankhata.ui.poster3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The ANR audit of 2 Dec 2026, M2: a 3D stage let go is destroyed only once the GPU has done the work given before
 * it, and only when the driver is keeping up — Filament's destroyRenderer makes the destroying thread (the main one)
 * wait for every command given so far. A fake fence and clock hold the rule ([Graves]).
 */
class GravesTest {

    /** A fence the test passes by hand; [made] is when [Graves] asked for it. */
    private class FakeFence(val made: Long) {
        var passed: Boolean? = false
        var dropped = false
    }

    private var clock = 0L
    private val fences = mutableListOf<FakeFence>()
    private val failures = mutableListOf<Throwable>()
    private val graves = Graves(
        probe = { FakeFence(clock).also { fences += it } },
        passed = { it.passed },
        drop = { f ->
            assertTrue("a fence that has not passed was dropped", f.passed != false)
            f.dropped = true
        },
        now = { clock },
        failed = { failures += it }
    )

    private fun tick(ms: Long = 16): Boolean {
        clock += ms
        return graves.tick()
    }

    @Test fun nothingIsBuriedBeforeTheProbePasses() {
        val buried = mutableListOf<Int>()
        graves.add { buried += 1 }
        assertTrue(tick())                      // the probe is made
        assertEquals(1, fences.size)
        repeat(20) { assertTrue(tick()) }       // the GPU is busy: nothing goes, nothing is dropped
        assertTrue(buried.isEmpty())
        assertFalse(fences[0].dropped)
        assertEquals("a fence not passed is waited on, not replaced", 1, fences.size)
    }

    @Test fun aProbeThatPassesAtOnceBuriesInOrder() {
        val buried = mutableListOf<Int>()
        graves.add { buried += 1 }
        graves.add { buried += 2 }
        tick()
        fences[0].passed = true
        assertFalse("nothing left to look at", tick())
        assertEquals(listOf(1, 2), buried)
        assertTrue(fences[0].dropped)
        assertEquals(0, graves.waiting)
    }

    @Test fun aStaleProbeIsReplacedSoABurialNeverWaitsBehindALongFrame() {
        val buried = mutableListOf<Int>()
        graves.add { buried += 1 }
        tick()                                   // probe 1 made
        clock += Graves.FRESH_MS + 100           // the driver was busy (shaders) for longer than a fresh probe takes
        fences[0].passed = true
        assertTrue(tick())
        assertTrue("buried behind a busy driver", buried.isEmpty())
        assertTrue(tick())                       // probe 2 made
        assertEquals(2, fences.size)
        fences[1].passed = true
        assertFalse(tick())
        assertEquals(listOf(1), buried)
    }

    @Test fun aDriverThatIsAlwaysBusyStillLetsGoAfterTheGiveUpTime() {
        val buried = mutableListOf<Int>()
        graves.add { buried += 1 }
        while (clock < Graves.GIVE_UP_MS + 2_000 && buried.isEmpty()) {
            tick()
            // Every probe passes, but always late.
            val last = fences.lastOrNull()
            if (last != null && last.passed == false && clock - last.made > Graves.FRESH_MS) last.passed = true
        }
        assertEquals(listOf(1), buried)
        assertTrue("let go before the give-up time", clock >= Graves.GIVE_UP_MS)
    }

    @Test fun gravesAddedAfterTheProbeWaitForTheirOwn() {
        val buried = mutableListOf<Int>()
        graves.add { buried += 1 }
        tick()                                   // probe 1 covers grave 1 only
        graves.add { buried += 2 }
        fences[0].passed = true
        assertTrue(tick())
        assertEquals(listOf(1), buried)
        tick()                                   // probe 2
        fences[1].passed = true
        assertFalse(tick())
        assertEquals(listOf(1, 2), buried)
    }

    @Test fun aBurialThatThrowsDoesNotStopTheRest() {
        val buried = mutableListOf<Int>()
        graves.add { buried += 1 }
        graves.add { error("broken") }
        graves.add { buried += 3 }
        tick()
        fences[0].passed = true
        tick()
        assertEquals(listOf(1, 3), buried)
        assertEquals(1, failures.size)
    }

    @Test fun aFailedFenceDoesNotHoldTheGravesForEver() {
        val buried = mutableListOf<Int>()
        graves.add { buried += 1 }
        tick()
        fences[0].passed = null
        tick()
        assertEquals(listOf(1), buried)
    }

    @Test fun idleItAsksForNothing() {
        assertFalse(graves.tick())
        assertTrue(fences.isEmpty())
    }
}
