package com.innovation313.roshankhata.data

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * 21 Dec 2026 review, L4 (BC-1581): resuming a held ticket parks the open one first (Counter.hold) without the guard
 * ordinary Hold sets (draft.posting), so Charge tapped in that moment could complete the open ticket while it was also
 * kept as held; charging the held copy later sold it twice. Both platforms now set posting around the park. A SOURCE
 * check (the screens cannot run here); the race itself is only provable by hand on a phone or the computer.
 */
class CounterRecallPostingSourceTest {
    private val root: File? = generateSequence(File(".").absoluteFile) { it.parentFile }.firstOrNull { File(it, "app/src/main").isDirectory }

    private fun parkBlock(path: String): String {
        assumeTrue("the app's sources are not beside this module", root != null)
        val s = File(root, path).readText()
        val at = s.indexOf("val parked = Counter.holdTicket(draft)")
        assertTrue("no park in $path", at > 0)
        return s.substring(at, s.indexOf("draft.load(full", at))
    }

    private fun holdsTheGuard(block: String) {
        val on = block.indexOf("draft.posting = true")
        // The computer's one way to park since 23 Dec 2026 (parkTicket, BC-3301), or the call itself.
        val hold = maxOf(block.indexOf("Counter.hold(dao, parked)"), block.indexOf("parkTicket(dao, draft, parked)"))
        // Where a screen that is left cannot cut it short between the book and the till (R6a-02).
        assertTrue("the park outlives its screen", block.contains("AppScope.async"))
        val off = maxOf(block.indexOf("finally { draft.posting = false }"), block.indexOf("{ till.posting = false }"))
        assertTrue("posting is set before the park", on in 0 until hold)
        assertTrue("and cleared in a finally after it", off > hold)
    }

    @Test fun thePhoneGuardsThePark() = holdsTheGuard(parkBlock("app/src/main/java/com/innovation313/roshankhata/CounterSaleActivity.kt"))

    @Test fun theComputerGuardsThePark() = holdsTheGuard(parkBlock("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/CounterSalePane.kt"))
}
