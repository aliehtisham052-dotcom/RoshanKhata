package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.ui.SpeakingFlow.Kind
import org.junit.Assert.assertEquals
import org.junit.Test

/** The shade's "speaking" sign stands exactly while he is heard, whatever the order of events (23 Dec 2026, BC-2745). */
class SpeakingFlowTest {

    /** The line's work, done when the test says so, as a busy phone would. */
    private val waiting = ArrayDeque<() -> Unit>()
    private val seen = ArrayList<String>()
    private var standing = false

    private val flow = SpeakingFlow({ waiting += it }, object : SpeakingFlow.Board {
        override fun put(kind: Kind, longestMs: Long) { standing = true; seen += "put $kind $longestMs" }
        override fun take() { standing = false; seen += "take" }
    })

    private fun work() { while (waiting.isNotEmpty()) waiting.removeFirst()() }

    @Test fun `it stands from the first sound to the end`() {
        flow.speaking(Kind.KHATA, 20_000); work()
        assertEquals(true, standing)
        flow.quiet(); work()
        assertEquals(false, standing)
        assertEquals(listOf("put KHATA 20000", "take"), seen)
    }

    @Test fun `a stop that comes before the phone has shown it shows nothing`() {
        flow.speaking(Kind.OTHER, 1); flow.quiet(); work()
        assertEquals(listOf("take"), seen)
    }

    @Test fun `a new answer over the old one ends with one sign, the new one's`() {
        flow.speaking(Kind.KHATA, 1); flow.quiet(); flow.speaking(Kind.OTHER, 2); work()
        assertEquals(true, standing)
        assertEquals("put OTHER 2", seen.last())
        flow.quiet(); work()
        assertEquals(false, standing)
    }

    @Test fun `quiet without a voice asks the phone nothing`() {
        flow.quiet(); flow.quiet(); work()
        assertEquals(emptyList<String>(), seen)
        flow.speaking(Kind.OTHER, 1); work(); flow.quiet(); flow.quiet(); work()
        assertEquals(listOf("put OTHER 1", "take"), seen)
    }

    @Test fun `whatever the order, once he is quiet nothing stands`() {
        // Every order of six tellings, with the line working after each or only at the end.
        for (mask in 0 until 64) for (late in listOf(false, true)) {
            for (i in 0 until 6) {
                if (mask shr i and 1 == 1) flow.speaking(Kind.KHATA, 1) else flow.quiet()
                if (!late) work()
            }
            work()
            assertEquals("$mask $late", mask shr 5 and 1 == 1, standing)
            flow.quiet(); work()
            assertEquals("$mask $late", false, standing)
        }
    }
}
