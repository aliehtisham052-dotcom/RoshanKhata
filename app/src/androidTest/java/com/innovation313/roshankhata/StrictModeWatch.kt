package com.innovation313.roshankhata

import android.annotation.SuppressLint
import android.os.Build
import android.os.StrictMode
import android.os.strictmode.Violation
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Android's StrictMode on the main thread while a test runs (the ANR audit of 2 Dec 2026, "Tests to add" 2; L10: the
 * app sets no StrictMode anywhere): a disk read or write, a network call, or a slow call marked with
 * StrictMode.noteSlowCall on the main thread is a violation. Only violations with the APP's own code in their stack
 * count ([appFrames]): Android's and the libraries' own main-thread reads are not ours to fix, and the test's own
 * frames (this package's androidTest classes, [TEST_CLASSES]) are left out.
 *
 * REPORT mode by default ([failOnApp] false): the app has known main-thread disk work that is not fixed yet (the
 * audit's L3 logo decode in onResume, L4 PNG decode on the customer screen, L6 the check log, preferences read the
 * first time on the main thread), so failing at once would turn every screen red. Each case logs one line under
 * [TAG] (the count, the kinds, the first app frame), and the on-device workflow's ANR step sums them into an
 * annotation. To make it fail: the instrumentation argument `strictFail true`, or [FAIL_DEFAULT] = true once the
 * count is zero.
 *
 * Needs Android 9 (API 28) for the listener; below it nothing is watched ([supported] false). CI's emulator is 30.
 */
class StrictModeWatch(private val failOnApp: Boolean = failByArgument()) {

    /** One distinct app violation: its kind and the first app frame. */
    data class Seen(val kind: String, val where: String)

    private val seen = ConcurrentHashMap<Seen, Int>()
    private var old: StrictMode.ThreadPolicy? = null
    val supported: Boolean get() = Build.VERSION.SDK_INT >= 28

    @SuppressLint("NewApi") // penaltyListener: API 28, checked by [supported] first
    fun start(): StrictModeWatch {
        if (!supported) return this
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            old = StrictMode.getThreadPolicy()
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .detectCustomSlowCalls()
                    .penaltyListener(LISTENER) { v -> take(v) }
                    .build()
            )
        }
        return this
    }

    @RequiresApi(28)
    private fun take(v: Violation) {
        val frames = appFrames(v.stackTrace)
        if (frames.isEmpty()) return
        val key = Seen(v.javaClass.simpleName, frames.first())
        seen.merge(key, 1) { a, b -> a + b }
    }

    /** Puts the main thread's policy back; returns the distinct app violations seen, with how often each came. */
    fun stop(): Map<Seen, Int> {
        if (!supported) return emptyMap()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // StrictMode hands a violation over once the main thread's message has finished: let them arrive.
        instrumentation.waitForIdleSync()
        Thread.sleep(SETTLE_MS)
        instrumentation.runOnMainSync { old?.let { StrictMode.setThreadPolicy(it) } }
        return HashMap(seen)
    }

    /** [stop], one log line under [TAG], and a failure in fail mode. [what] names the case. */
    fun stopAndReport(what: String, extra: String = "") {
        val found = stop()
        val kinds = found.entries.groupBy({ it.key.kind }, { it.value }).mapValues { it.value.sum() }
        val line = "case=$what | strict=${found.size} | kinds=" +
            kinds.entries.joinToString(",") { "${it.key}:${it.value}" } +
            " | first=" + (found.keys.firstOrNull()?.let { "${it.kind}@${it.where}" } ?: "-") +
            (if (extra.isNotEmpty()) " | $extra" else "")
        Log.i(TAG, line)
        if (failOnApp && found.isNotEmpty()) {
            throw AssertionError(
                "$what: the app's own code did disk, network or slow work on the main thread: " +
                    found.keys.take(6).joinToString("; ") { "${it.kind} at ${it.where}" }
            )
        }
    }

    companion object {
        const val TAG = "AnrWatch"
        /** Report mode until the app's own main-thread violations are fixed (see the class comment). */
        const val FAIL_DEFAULT = false
        private const val SETTLE_MS = 150L
        private const val APP = "com.innovation313."
        /** This androidTest package's own classes: their frames are the test's, not the app's. */
        private val TEST_CLASSES = listOf(
            "com.innovation313.roshankhata.StrictModeWatch", "com.innovation313.roshankhata.MainThreadWatchdog",
            "com.innovation313.roshankhata.EveryScreenOpensTest", "com.innovation313.roshankhata.ContrastCheck",
            "com.innovation313.roshankhata.StrictModeWatchTest", "com.innovation313.roshankhata.MainThreadWatchdogTest"
        )
        private val LISTENER = Executors.newSingleThreadExecutor { r -> Thread(r, "strict-mode-watch").apply { isDaemon = true } }

        fun failByArgument(): Boolean =
            InstrumentationRegistry.getArguments().getString("strictFail")?.toBooleanStrictOrNull() ?: FAIL_DEFAULT

        /** The app's own frames of a stack, top first, as "Class.method(File:line)"; empty when none is the app's. */
        fun appFrames(stack: Array<StackTraceElement>): List<String> = stack
            .filter { f -> f.className.startsWith(APP) && TEST_CLASSES.none { f.className.startsWith(it) } }
            .map { "${it.className.substringAfterLast('.')}.${it.methodName}(${it.fileName}:${it.lineNumber})" }
    }
}
