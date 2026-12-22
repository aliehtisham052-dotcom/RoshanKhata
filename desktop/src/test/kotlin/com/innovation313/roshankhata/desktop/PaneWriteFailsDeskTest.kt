package com.innovation313.roshankhata.desktop

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-051: a write that fails in a page is told and ends neither the app nor the page's next write ([saveScope]). */
class PaneWriteFailsDeskTest {

    @Test
    fun `one failed write is told and the next one still runs`() {
        val page = CoroutineScope(Job() + Dispatchers.Unconfined)
        val told = ArrayList<Throwable>()
        val scope = saveScope(page) { told += it }
        scope.launch { throw java.io.IOException("disk full") }
        assertEquals("disk full", told.single().message)
        var written = false
        scope.launch { written = true }
        assertTrue(written)
        assertTrue("the page itself is alive", page.isActive)
    }

    @Test
    fun `a page that is left says nothing`() {
        val page = CoroutineScope(Job() + Dispatchers.Unconfined)
        val told = ArrayList<Throwable>()
        val scope = saveScope(page) { told += it }
        scope.launch { throw CancellationException("left") }
        page.cancel()
        assertTrue(told.isEmpty())
        assertTrue(!scope.isActive)
    }
}
