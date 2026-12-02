package com.innovation313.roshankhata.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The ANR audit of 2 Dec 2026, L3: the shop's logo was decoded on the main thread each time Home or the Khata list came
 * back. [OffMainPaint] loads it off that thread and paints on it. Held here on the computer with a one-thread "main"
 * scope: the load runs off it and a slow load never holds it, the empty look is painted first and once, the logo
 * replaces it, a screen coming back with the same logo paints nothing more (no flicker), a removed logo brings the
 * empty look back, and an older slow load never lands over a newer one. The "logo" is a plain string; invented data.
 */
class OffMainPaintTest {

    private val mainPool = Executors.newSingleThreadExecutor { r -> Thread(r, "test-main") }
    private val scope = CoroutineScope(SupervisorJob() + mainPool.asCoroutineDispatcher())
    private val painter = OffMainPaint<String>(scope)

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

    private fun settle(ms: Long) {
        Thread.sleep(ms)
        onMain { }
    }

    private val painted = Collections.synchronizedList(mutableListOf<String>())
    private val paintThreads = Collections.synchronizedList(mutableListOf<String>())
    private val paint: (String?) -> Unit = { painted += it ?: "<empty>"; paintThreads += Thread.currentThread().name.substringBefore(" @coroutine") }

    @Test
    fun `the load runs off the main thread and the logo is painted on it after the empty look`() {
        var loadThread = ""
        var askedForMs = -1L
        onMain {
            val t = System.nanoTime()
            painter.request(load = { loadThread = Thread.currentThread().name.substringBefore(" @coroutine"); Thread.sleep(400); "logo-A" }, paint = paint)
            askedForMs = (System.nanoTime() - t) / 1_000_000
        }
        assertTrue("asking held the main thread $askedForMs ms", askedForMs < 100)
        assertEquals("the empty look is painted at once, before the load ends", listOf("<empty>"), painted.toList())
        settle(900)
        assertEquals(listOf("<empty>", "logo-A"), painted.toList())
        assertNotEquals("test-main", loadThread)
        assertTrue("every paint was on the main thread: $paintThreads", paintThreads.all { it == "test-main" })
    }

    @Test
    fun `a screen coming back with the same logo paints nothing more`() {
        val logo = "logo-A"
        onMain { painter.request(load = { logo }, paint = paint) }
        settle(300)
        onMain { painter.request(load = { logo }, paint = paint) }
        settle(300)
        onMain { painter.request(load = { logo }, paint = paint) }
        settle(300)
        assertEquals("no empty look in between, no second paint", listOf("<empty>", "logo-A"), painted.toList())
    }

    @Test
    fun `a shop with no logo paints the empty look once`() {
        onMain { painter.request(load = { null }, paint = paint) }
        settle(300)
        onMain { painter.request(load = { null }, paint = paint) }
        settle(300)
        assertEquals(listOf("<empty>"), painted.toList())
    }

    @Test
    fun `a removed logo brings the empty look back and a changed one replaces it`() {
        onMain { painter.request(load = { "logo-A" }, paint = paint) }
        settle(300)
        onMain { painter.request(load = { "logo-B" }, paint = paint) }
        settle(300)
        onMain { painter.request(load = { null }, paint = paint) }
        settle(300)
        assertEquals(listOf("<empty>", "logo-A", "logo-B", "<empty>"), painted.toList())
    }

    @Test
    fun `an older slow load never lands over a newer one`() {
        onMain {
            painter.request(load = { Thread.sleep(600); "old logo" }, paint = paint)
            painter.request(load = { "new logo" }, paint = paint)
        }
        settle(1_200)
        assertEquals(listOf("<empty>", "new logo"), painted.toList())
    }

    @Test
    fun `a screen that is gone paints nothing`() {
        onMain { painter.request(load = { Thread.sleep(300); "logo-A" }, paint = paint) }
        scope.cancel()
        Thread.sleep(700)
        assertEquals(listOf("<empty>"), painted.toList())
    }
}
