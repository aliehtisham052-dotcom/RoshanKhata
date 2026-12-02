package com.innovation313.roshankhata.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * The ANR audit of 2 Dec 2026, L2: the chatbot's reading gets a time limit that the CALLER does not wait out on a thread.
 * [EngineDeadline.ask] suspends: with a one-thread "main" stand-in, a reading that takes seconds leaves that thread free
 * (a heartbeat posted to it every 10 ms never misses by more than a few frames), the answer is the fallback's once the
 * time is up, a late reading is never read and its worker is replaced so the next question is not queued behind it, a
 * reading that throws is answered by the fallback, and a caller that goes away stops the reading. Invented data.
 */
class EngineDeadlineTest {

    private val mainPool = Executors.newSingleThreadExecutor { r -> Thread(r, "test-main") }
    private val scope = CoroutineScope(SupervisorJob() + mainPool.asCoroutineDispatcher())
    private val deadline = EngineDeadline(timeoutMs = 300, name = "test-engine")

    @After
    fun stop() {
        scope.cancel()
        deadline.close()
        mainPool.shutdownNow()
    }

    /** Posts a beat to the main stand-in every 10 ms and keeps the longest gap between two beats. */
    private class Heartbeat(private val pool: java.util.concurrent.ExecutorService) {
        val longest = AtomicLong(0)
        private val last = AtomicLong(System.nanoTime())
        private val running = AtomicBoolean(true)
        private val thread = Thread {
            while (running.get()) {
                pool.execute {
                    val now = System.nanoTime()
                    longest.accumulateAndGet((now - last.get()) / 1_000_000, ::maxOf)
                    last.set(now)
                }
                Thread.sleep(10)
            }
        }.apply { isDaemon = true; start() }

        fun stop(): Long {
            running.set(false)
            thread.join()
            return longest.get()
        }
    }

    @Test
    fun `a late reading never holds the main thread and the fallback answers`() {
        val beat = Heartbeat(mainPool)
        val got = AtomicReference<EngineDeadline.Answer<String>>()
        val answered = CountDownLatch(1)
        val startedAt = System.nanoTime()
        scope.launch {
            got.set(deadline.ask(primary = { Thread.sleep(3_000); "model" }, fallback = { "rules" }))
            answered.countDown()
        }
        assertTrue(answered.await(5, TimeUnit.SECONDS))
        val tookMs = (System.nanoTime() - startedAt) / 1_000_000
        val gap = beat.stop()
        assertEquals("rules", got.get().value)
        assertTrue(got.get().late)
        assertTrue("the answer came after the limit, not at once: $tookMs ms", tookMs in 250..1_500)
        // A blocking wait on this thread (Future.get(300 ms)) would show a gap of about 300 ms.
        assertTrue("the main stand-in missed beats for $gap ms while the reading was awaited", gap < 150)
    }

    @Test
    fun `a reading in time is the answer and the fallback is never made`() {
        val fallbackCalls = AtomicInteger(0)
        val got = AtomicReference<EngineDeadline.Answer<String>>()
        val answered = CountDownLatch(1)
        scope.launch {
            got.set(deadline.ask(primary = { Thread.sleep(20); "model" }, fallback = { fallbackCalls.incrementAndGet(); "rules" }))
            answered.countDown()
        }
        assertTrue(answered.await(5, TimeUnit.SECONDS))
        assertEquals("model", got.get().value)
        assertFalse(got.get().late)
        assertFalse(got.get().failed)
        assertEquals(0, fallbackCalls.get())
    }

    @Test
    fun `the reading runs off the caller's thread`() {
        val readingThread = AtomicReference("")
        val answered = CountDownLatch(1)
        scope.launch {
            deadline.ask(primary = { readingThread.set(Thread.currentThread().name.substringBefore(" @coroutine")); 1 }, fallback = { 0 })
            answered.countDown()
        }
        assertTrue(answered.await(5, TimeUnit.SECONDS))
        assertEquals("test-engine", readingThread.get())
        assertNotEquals("test-main", readingThread.get())
    }

    @Test
    fun `a late reading is dropped and the next question is not queued behind it`() {
        val lateStopped = CountDownLatch(1)
        val first = AtomicReference<EngineDeadline.Answer<String>>()
        val second = AtomicReference<EngineDeadline.Answer<String>>()
        val secondMs = AtomicLong(-1)
        val done = CountDownLatch(1)
        scope.launch {
            first.set(deadline.ask(primary = {
                try { Thread.sleep(5_000) } catch (e: InterruptedException) { lateStopped.countDown() }
                "late model"
            }, fallback = { "rules" }))
            val t = System.nanoTime()
            second.set(deadline.ask(primary = { "model" }, fallback = { "rules" }))
            secondMs.set((System.nanoTime() - t) / 1_000_000)
            done.countDown()
        }
        assertTrue(done.await(8, TimeUnit.SECONDS))
        assertEquals("rules", first.get().value)
        assertTrue("the late reading was interrupted", lateStopped.await(2, TimeUnit.SECONDS))
        assertEquals("model", second.get().value)
        assertFalse(second.get().late)
        assertTrue("the next question waited ${secondMs.get()} ms behind the late one", secondMs.get() < 200)
    }

    @Test
    fun `a reading that throws is answered by the fallback and the line goes on`() {
        val got = AtomicReference<EngineDeadline.Answer<String>>()
        val after = AtomicReference<EngineDeadline.Answer<String>>()
        val done = CountDownLatch(1)
        scope.launch {
            got.set(deadline.ask(primary = { error("engine fell over") }, fallback = { "rules" }))
            after.set(deadline.ask(primary = { "model" }, fallback = { "rules" }))
            done.countDown()
        }
        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertEquals("rules", got.get().value)
        assertTrue(got.get().failed)
        assertFalse(got.get().late)
        assertEquals("model", after.get().value)
    }

    @Test
    fun `a caller that goes away stops the reading and the cancellation goes on`() {
        val readingStopped = CountDownLatch(1)
        val started = CountDownLatch(1)
        val ended = AtomicReference<Throwable?>(null)
        val over = CountDownLatch(1)
        val job = scope.launch {
            try {
                deadline.ask(primary = {
                    started.countDown()
                    try { Thread.sleep(5_000) } catch (e: InterruptedException) { readingStopped.countDown() }
                    "x"
                }, fallback = { "rules" })
            } catch (e: CancellationException) {
                ended.set(e)
                throw e
            } finally {
                over.countDown()
            }
        }
        assertTrue(started.await(2, TimeUnit.SECONDS))
        job.cancel()
        assertTrue(over.await(2, TimeUnit.SECONDS))
        assertTrue("the reading was interrupted", readingStopped.await(2, TimeUnit.SECONDS))
        assertTrue("the cancellation was passed on, not turned into the fallback", ended.get() is CancellationException)
    }
}
