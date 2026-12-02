package com.innovation313.roshankhata.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * The ANR audit of 2 Dec 2026, M3: a customer's entries and the counter's tickets were searched, sorted and written out
 * on the main thread at each key. [LatestRender] works them out off it and shows only the newest asking. Held here on
 * the computer with a one-thread "main" scope: the work runs off that thread, an older slow search never lands on a
 * newer one, a closed list shows nothing more, typing quickly works out the last words only, and a closed screen's
 * scope shows nothing. Invented data.
 */
class LatestRenderTest {

    private val mainPool = Executors.newSingleThreadExecutor { r -> Thread(r, "test-main") }
    private val scope = CoroutineScope(SupervisorJob() + mainPool.asCoroutineDispatcher())
    private val render = LatestRender(scope)

    @After
    fun stop() {
        scope.cancel()
        mainPool.shutdownNow()
    }

    private fun onMain(block: () -> Unit) {
        val done = CountDownLatch(1)
        mainPool.execute { block(); done.countDown() }
        assertTrue(done.await(5, TimeUnit.SECONDS))
    }

    /** Waits until the main stand-in has run everything given to it so far, plus [ms] of real time for the work. */
    private fun settle(ms: Long) {
        Thread.sleep(ms)
        onMain { }
    }

    private val tickets = List(2_000) { i -> "S-${(i + 1).toString().padStart(6, '0')} · Test Customer ${i % 50}" }

    @Test
    fun `the search runs off the main thread and its answer is shown on it`() {
        // Threads are compared as objects, never by name: with coroutine debugging on (every unit test run) the name of
        // a thread running a coroutine carries a " @coroutine#N" suffix, so "test-main" never equals it.
        var workThread: Thread? = null
        var showThread: Thread? = null
        var mainThread: Thread? = null
        var tookMs = -1L
        val shown = CountDownLatch(1)
        var found: List<String> = emptyList()
        onMain {
            mainThread = Thread.currentThread()
            val t = System.nanoTime()
            render.show(compute = {
                workThread = Thread.currentThread()
                Thread.sleep(500) // a slow phone's whole-list search
                tickets.filter { "Customer 7" in it }
            }) { rows ->
                showThread = Thread.currentThread()
                found = rows
                shown.countDown()
            }
            tookMs = (System.nanoTime() - t) / 1_000_000
        }
        assertTrue("asking held the main thread $tookMs ms", tookMs < 100)
        assertTrue(shown.await(10, TimeUnit.SECONDS))
        assertNotNull(workThread)
        assertNotSame("the search ran on the main stand-in", mainThread, workThread)
        assertSame("the answer was shown on the main stand-in", mainThread, showThread)
        assertEquals(40, found.size)
        assertEquals("S-000008 · Test Customer 7", found.first())
    }

    @Test
    fun `an older slow search never lands on a newer one`() {
        val shownQueries = Collections.synchronizedList(ArrayList<String>())
        onMain {
            // "b" is slow (the whole list), "bil" quick; the owner typed on before "b" was done.
            render.show(compute = { Thread.sleep(600); "b" }) { q -> shownQueries += q }
        }
        Thread.sleep(100)
        onMain {
            render.show(compute = { "bil" }) { q -> shownQueries += q }
        }
        settle(1_200)
        assertEquals(listOf("bil"), shownQueries.toList())
    }

    @Test
    fun `a list closed while its search runs shows nothing more`() {
        val shownQueries = Collections.synchronizedList(ArrayList<String>())
        onMain {
            render.show(compute = { Thread.sleep(300); "urea" }) { q -> shownQueries += q }
            render.cancel()
        }
        settle(800)
        assertEquals(emptyList<String>(), shownQueries.toList())
    }

    @Test
    fun `typing quickly works out only the last words once the typing rests`() {
        val worked = AtomicInteger()
        val shownQueries = Collections.synchronizedList(ArrayList<String>())
        // A key every 40 ms, each its own turn of the main thread, as a keyboard gives them.
        for (q in listOf("t", "te", "tes", "test")) {
            onMain { render.show(pause = 150, compute = { worked.incrementAndGet(); q }) { r -> shownQueries += r } }
            Thread.sleep(40)
        }
        settle(800)
        assertEquals("the search ran for words already replaced", 1, worked.get())
        assertEquals(listOf("test"), shownQueries.toList())
    }

    @Test
    fun `nothing is shown once the screen's scope is gone`() {
        val shownQueries = Collections.synchronizedList(ArrayList<String>())
        onMain {
            render.show(compute = { Thread.sleep(300); "dap" }) { q -> shownQueries += q }
            scope.cancel()
        }
        settle(800)
        assertEquals(emptyList<String>(), shownQueries.toList())
    }

    @Test
    fun `every answer of a list typed into in turn is the newest, in the order asked`() {
        val shownQueries = Collections.synchronizedList(ArrayList<String>())
        for (q in listOf("S-000001", "S-000002", "S-000003")) {
            onMain { render.show(compute = { q }) { r -> shownQueries += r } }
            settle(200)
        }
        assertEquals(listOf("S-000001", "S-000002", "S-000003"), shownQueries.toList())
    }
}
