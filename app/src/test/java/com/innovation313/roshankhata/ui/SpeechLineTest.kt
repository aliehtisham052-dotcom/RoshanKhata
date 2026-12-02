package com.innovation313.roshankhata.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The ANR audit of 2 Dec 2026, M1: every call into the phone's speech engine (its voices, setVoice, speak, stop,
 * shutdown) is a binder call into the engine's process, which can wait seconds while it starts. Hudhud's voice and the
 * payment voice hand them to a [SpeechLine]. Held here on the computer (plain Kotlin): a slow call never holds the
 * thread that asked, calls reach the engine in the order given, every answer comes back on the "main" thread, and a
 * call that throws still answers and does not stop the line.
 */
class SpeechLineTest {

    /** A stand-in for the main thread: one thread of its own, its name known. */
    private val mainPool = Executors.newSingleThreadExecutor { r -> Thread(r, "test-main") }
    private val line = SpeechLine("test-speech") { r -> mainPool.execute(r) }

    private fun onMain(block: () -> Unit) {
        val done = CountDownLatch(1)
        mainPool.execute { block(); done.countDown() }
        assertTrue("the main stand-in did not run", done.await(5, TimeUnit.SECONDS))
    }

    @Test
    fun `a slow engine call does not hold the thread that asked`() {
        val answered = CountDownLatch(1)
        var tookMs = -1L
        var workThread = ""
        var answerThread = ""
        onMain {
            val t = System.nanoTime()
            line.ask(emptyList<String>(), {
                workThread = Thread.currentThread().name.substringBefore(" @coroutine")
                Thread.sleep(2_000) // an engine still starting: its voice list takes two seconds
                listOf("ur-pk-x-test")
            }) { _ ->
                answerThread = Thread.currentThread().name.substringBefore(" @coroutine")
                answered.countDown()
            }
            tookMs = (System.nanoTime() - t) / 1_000_000
        }
        assertTrue("asking held the main thread $tookMs ms", tookMs < 100)
        assertTrue("no answer", answered.await(10, TimeUnit.SECONDS))
        assertEquals("test-speech", workThread)
        assertNotEquals("test-main", workThread)
        assertEquals("the answer is heard on the main thread", "test-main", answerThread)
    }

    @Test
    fun `a slow engine call given without a question does not hold the thread that asked either`() {
        val ran = CountDownLatch(1)
        var workThread = ""
        var tookMs = -1L
        onMain {
            val t = System.nanoTime()
            // A stop or a shutdown: nothing to answer, still a binder call that can wait.
            line.run { workThread = Thread.currentThread().name.substringBefore(" @coroutine"); Thread.sleep(1_500); ran.countDown() }
            tookMs = (System.nanoTime() - t) / 1_000_000
        }
        assertTrue("giving the call held the main thread $tookMs ms", tookMs < 100)
        assertTrue(ran.await(10, TimeUnit.SECONDS))
        assertEquals("test-speech", workThread)
    }

    @Test
    fun `calls reach the engine in the order they were given`() {
        val seen = Collections.synchronizedList(ArrayList<String>())
        val done = CountDownLatch(1)
        onMain {
            // The first is slow: a stop given after a speak must still come after it, never overtake it.
            line.run { Thread.sleep(300); seen += "setVoice" }
            line.run { seen += "speak" }
            line.run { Thread.sleep(50); seen += "stop" }
            line.ask(0, { seen += "shutdown"; 1 }) { done.countDown() }
        }
        assertTrue(done.await(10, TimeUnit.SECONDS))
        assertEquals(listOf("setVoice", "speak", "stop", "shutdown"), seen.toList())
    }

    @Test
    fun `a call that throws answers with its stand-in and the line goes on`() {
        val got = Collections.synchronizedList(ArrayList<Boolean>())
        val done = CountDownLatch(2)
        onMain {
            line.run { throw IllegalStateException("engine gone") }
            line.ask(true, { throw IllegalStateException("engine gone") }) { ok -> got += ok; done.countDown() }
            line.ask(false, { true }) { ok -> got += ok; done.countDown() }
        }
        assertTrue("an answer was lost", done.await(10, TimeUnit.SECONDS))
        assertEquals(listOf(true, true), got.toList())
    }
}
