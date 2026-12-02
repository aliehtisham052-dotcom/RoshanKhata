package com.innovation313.roshankhata

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import org.junit.Assert.assertTrue
import kotlin.concurrent.thread

/**
 * How long the main thread went without answering, measured on a real Android (the ANR audit of 2 Dec 2026,
 * "Tests to add" 1). A beat is posted to the main thread every [periodMs] (16 ms, one frame); each beat writes when it
 * ran, and the longest gap between two beats is the longest time the main thread was busy with something else (plus
 * one period). A sampler thread looks every [periodMs]: once no beat has run for [sampleAfterMs], it keeps the main
 * thread's stack at the worst moment seen, so a failure names the line the main thread was stuck on.
 *
 * Usable by any test:
 * ```
 * val watch = MainThreadWatchdog().start()
 * ... the action (on the test thread: a tap, a launch, a sentence) ...
 * watch.stop().assertGapUnder(100, "the microphone's picker")
 * ```
 * Budgets the audit names: 100 ms for an action, 700 ms for a screen opening (emulator figures).
 *
 * Start and stop it from the test thread, never from the main thread (a stop there would itself be the gap).
 * Not for Espresso or Compose tests while it runs: a beat always due within 16 ms keeps their idle wait waiting.
 * ActivityScenario and Instrumentation.waitForIdleSync are fine (the queue is idle between beats).
 */
class MainThreadWatchdog(
    private val periodMs: Long = PERIOD_MS,
    private val sampleAfterMs: Long = 100L
) {
    /** What one watch saw. [longestGapMs] includes one period; [stallMs] is the gap past it. */
    class Result(
        val longestGapMs: Long,
        val periodMs: Long,
        val beats: Int,
        /** The main thread's stack at the worst moment the sampler saw (empty when it never passed sampleAfterMs). */
        val stack: List<StackTraceElement>
    ) {
        val stallMs: Long get() = (longestGapMs - periodMs).coerceAtLeast(0L)

        /** The app's own frames of [stack], top first (the line the main thread was stuck on). */
        fun appFrames(limit: Int = 4): List<String> = stack
            .filter { it.className.startsWith(APP_PACKAGE) && !it.className.startsWith(MainThreadWatchdog::class.java.name) }
            .take(limit)
            .map { "${it.className.substringAfterLast('.')}.${it.methodName}(${it.fileName}:${it.lineNumber})" }

        fun assertGapUnder(budgetMs: Long, what: String) {
            assertTrue(
                "$what: the main thread did not answer for $longestGapMs ms (budget $budgetMs ms); " +
                    "stuck at ${appFrames().ifEmpty { stack.take(4).map { it.toString() } }.joinToString(" <- ")}",
                longestGapMs < budgetMs
            )
        }

        override fun toString(): String = "gap=${longestGapMs}ms beats=$beats at=${appFrames(2).joinToString(" <- ")}"
    }

    private val main = Handler(Looper.getMainLooper())
    @Volatile private var running = false
    @Volatile private var lastBeat = 0L
    @Volatile private var longest = 0L
    @Volatile private var beats = 0
    @Volatile private var worstSeen = 0L
    @Volatile private var worstStack: List<StackTraceElement> = emptyList()
    private var sampler: Thread? = null

    private val beat = object : Runnable {
        override fun run() {
            val now = SystemClock.uptimeMillis()
            val gap = now - lastBeat
            if (gap > longest) longest = gap
            lastBeat = now
            beats++
            if (running) main.postDelayed(this, periodMs)
        }
    }

    fun start(): MainThreadWatchdog {
        check(!running) { "already watching" }
        check(Looper.myLooper() != Looper.getMainLooper()) { "start the watchdog from the test thread" }
        longest = 0L; beats = 0; worstSeen = 0L; worstStack = emptyList()
        lastBeat = SystemClock.uptimeMillis()
        running = true
        // The first beat counts too: a main thread already busy when the watch starts is a gap like any other.
        main.post(beat)
        sampler = thread(isDaemon = true, name = "main-thread-watchdog") {
            val mainThread = Looper.getMainLooper().thread
            while (running) {
                try { Thread.sleep(periodMs) } catch (e: InterruptedException) { break }
                val silent = SystemClock.uptimeMillis() - lastBeat
                if (silent >= sampleAfterMs && silent > worstSeen) {
                    worstSeen = silent
                    worstStack = mainThread.stackTrace.toList()
                }
            }
        }
        return this
    }

    fun stop(): Result {
        check(Looper.myLooper() != Looper.getMainLooper()) { "stop the watchdog from the test thread" }
        running = false
        main.removeCallbacks(beat)
        sampler?.interrupt()
        sampler?.join(1_000L)
        sampler = null
        // A gap still open at the stop (the main thread busy right now) counts as well.
        val open = SystemClock.uptimeMillis() - lastBeat
        return Result(maxOf(longest, open), periodMs, beats, worstStack)
    }

    companion object {
        const val PERIOD_MS = 16L
        const val APP_PACKAGE = "com.innovation313."

        /** [block] (on the test thread) under a watch: its value and what the main thread did meanwhile. */
        fun <T> during(block: () -> T): Pair<T, Result> {
            val watch = MainThreadWatchdog().start()
            val value = try { block() } catch (e: Throwable) { watch.stop(); throw e }
            return value to watch.stop()
        }
    }
}
