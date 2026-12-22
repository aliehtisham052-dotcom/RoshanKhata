package com.innovation313.roshankhata.desktop

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-004: a double click on Save writes once. [Saving.run] is busy from the click itself, before anything is launched. */
class SaveOnceDeskTest {

    private fun scope(failed: MutableList<Throwable> = ArrayList()) =
        CoroutineScope(SupervisorJob() + Dispatchers.Unconfined + CoroutineExceptionHandler { _, e -> failed += e })

    @Test
    fun `two clicks while the first write is still running write one row`() {
        val saving = Saving()
        val disk = CompletableDeferred<Unit>()
        var rows = 0
        val scope = scope()
        repeat(2) { saving.run(scope) { disk.await(); rows++ } }
        assertTrue(saving.busy)
        disk.complete(Unit)
        assertEquals(1, rows)
        assertFalse(saving.busy)
        saving.run(scope) { rows++ }
        assertEquals(2, rows)
    }

    @Test
    fun `a failed write lets the button go, keeps the form and is told once`() {
        val saving = Saving()
        val failed = ArrayList<Throwable>()
        var kept = 0
        saving.run(scope(failed), onFail = { kept++ }) { error("disk full") }
        assertFalse(saving.busy)
        assertEquals(1, kept)
        assertEquals("disk full", failed.single().message)
    }

    @Test
    fun `a page already left does not hold the button for good`() {
        val saving = Saving()
        val gone = scope().also { it.cancel() }
        saving.run(gone) { error("never runs") }
        assertFalse(saving.busy)
    }

    @Test
    fun `the entry form, Add anyway and the party form go through the latch`() {
        val main = DeskSource.of("Main.kt")
        assertEquals("the one insert of a new entry", 1, Regex("insertEntryWithItemsAudited\\(").findAll(main).count())
        assertTrue("savingEntry.run(scope) { writeNew(d) }" in main)
        assertFalse("a new entry written outside the latch", Regex("scope\\.launch \\{\\s*writeNew").containsMatchIn(main))
        assertTrue("savingParty.run(scope)" in main)
        assertTrue(Regex("busy = savingEntry\\.busy").findAll(main).count() == 3)
    }
}
