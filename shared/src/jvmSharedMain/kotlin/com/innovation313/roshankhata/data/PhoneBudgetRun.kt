package com.innovation313.roshankhata.data

import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.math.ceil

/**
 * The one-tap phone test pack's measuring loop (docs/phone-budget-all-meanings.md s.4 and s.5; what was built and why:
 * docs/phone-pack-02dec2026.md). Pure Kotlin, no Android: the phone's pack screen (app/src/devtools, only in the dev and
 * debug APKs, never in the Play bundle) gives it an [Engine] and a [Probe]; the Windows laptop can run the same loop with
 * its own probe and print the same block.
 *
 * What it promises, and the tests that hold it (PhoneBudgetRunTest):
 *  - It reads only [SENTENCES]: invented sentences written in this file (invented names and goods, the only phone numbers
 *    are of the 0300 000000x family). It opens no file, no database and no network: the probe brings the platform's
 *    numbers (memory, network byte counters, battery), never data.
 *  - No sentence ever leaves the loop: the [report] holds numbers, the device line and words written in this file. A
 *    failure is counted as "sentence #N" with its exception's class name, never its message (a message may quote the
 *    sentence). [Sentence.toString] does not show the text.
 *  - The timeout drill ([Deadline]) runs each call on a worker thread of its own and waits at most [Settings.timeoutMs]
 *    (1,500 ms, the proposed G2 timeout): a late call's result is dropped, the worker is replaced (a blocked native call
 *    cannot be cancelled), and the [Engine.fallback] answers instead.
 *
 * Today's engine is the CURRENT one (the rules and sense.bin, `Hudhud.understand`): there is no e5 model or tokenizer in
 * the app (checked 2 Dec 2026), so the pack measures the baseline the new model will be compared with (spec s.6,
 * recommendation 2) and says that the model was not measured. The future model plugs in as another [Engine]
 * ([Engine.useThreads] for the one-thread pass, [Engine.parity] for the tokenizer check) with no change here.
 */
class PhoneBudgetRun(
    private val engine: Engine,
    private val probe: Probe,
    private val sentences: List<Sentence> = SENTENCES,
    private val settings: Settings = Settings()
) {

    /** One invented sentence and the language it is in. Its text is read by the engine only. */
    class Sentence(val language: String, val text: String) {
        override fun toString(): String = "Sentence($language, ${text.length} chars)"
    }

    data class Settings(
        /** Untimed sentences before each timed pass (the on-device speed test's warm-up). */
        val warmUp: Int = 30,
        /** The proposed G2 hard timeout for one question. */
        val timeoutMs: Long = 1_500,
        /** Calls under the timeout before the deliberately late one. */
        val drillCalls: Int = 20,
        /** How long the drill's late call sleeps on its worker before it reads. */
        val drillDelayMs: Long = 2_000,
        /** A timed pass stops here and says so (a slow phone must not hold the owner for ever). */
        val passCapMs: Long = 120_000,
        /** Memory is sampled after every this many timed sentences. */
        val sampleEvery: Int = 16,
        /** The idle baseline for the network counters: how long the app sits untouched before the timed passes. */
        val idleMs: Long = 10_000
    )

    /** What is timed. The phone's is the current engine; the e5 model will be another. */
    interface Engine {
        /** A fixed label written in code (never data). */
        val label: String

        /** Opens the engine from the app's own files; returns a short state word written in code ("with sense"). */
        fun load(): String

        /** Reads one sentence; the answer is dropped. */
        fun read(s: Sentence)

        /** What answers when [read] is late or throws in the drill: today a clarifying question (no reading at all). */
        fun fallback(s: Sentence) {}

        /** Pins the engine to [threads] threads; false when it has no such switch (the current engine reads on one). */
        fun useThreads(threads: Int): Boolean = false

        /** Tokenizer parity against the bundled reference: (same, of), or null when the engine has no tokenizer. */
        fun parity(): Pair<Int, Int>? = null
    }

    /** The device line's facts. No serial, IMEI, account, number or place: the type has nowhere to put one. */
    data class Device(
        val maker: String, val model: String, val api: Int, val abi: String, val cores: Int,
        val totalRamMb: Long, val freeRamMb: Long, val emulator: Boolean
    )

    /** Battery temperature in tenths of a degree C and level in percent. */
    data class Battery(val tenthsC: Int, val levelPct: Int)

    /** The platform's numbers. Android: SystemClock, Debug, TrafficStats, BatteryManager, a main-thread heartbeat. */
    interface Probe {
        fun device(): Device
        fun nanos(): Long
        /** The app's PSS in KB, or null where it cannot be read. */
        fun pssKb(): Long?
        fun javaHeapBytes(): Long
        /** The app's native heap in bytes (Android: Debug.getNativeHeapAllocatedSize), or null where it cannot be read. */
        fun nativeHeapBytes(): Long? = null
        /** Bytes [sent, received] by the app's uid since boot, or null where the phone cannot count them. */
        fun netBytes(): LongArray?
        fun battery(): Battery?
        /** Starts the main-thread heartbeat (and the StrictMode count). */
        fun watchStart() {}
        /** The longest gap between two heartbeats since [watchStart], in ms; -1 where there is no main thread to watch. */
        fun longestMainGapMs(): Long = -1
        /** Main-thread StrictMode violations since [watchStart], or null where they are not counted. */
        fun strictViolations(): Int? = null
        /** The drill's deliberate delay, on the worker thread. */
        fun sleep(ms: Long) = Thread.sleep(ms)
        /** Step [step] of [of] has started (the screen's progress line). */
        fun progress(step: Int, of: Int) {}
    }

    class Timings(
        val label: String, val n: Int, val of: Int, val p50: Double, val p95: Double, val p99: Double,
        val max: Double, val mean: Double, val stoppedEarly: Boolean
    )

    class Drill(
        val inTime: Int, val calls: Int, val fallbackTaken: Boolean, val lateDiscarded: Boolean,
        val waitedMs: Double, val failures: Int
    )

    class Result(
        val engineLabel: String,
        val engineState: String,
        val modelFiles: Int,
        val device: Device,
        val pssBeforeKb: Long?,
        val heapBefore: Long,
        val nativeBefore: Long?,
        val loadMs: Double,
        val loadFailed: String?,
        /** The first question after the load, timed once before any warm-up (null when there is no sentence). */
        val firstQuestionMs: Double?,
        val pssAfterLoadKb: Long?,
        val heapAfterLoad: Long,
        val nativeAfterLoad: Long?,
        val allThreads: Timings,
        val oneThread: Timings?,
        val peakPssKb: Long?,
        val peakHeap: Long,
        val peakNative: Long?,
        val drill: Drill,
        val mainGapMs: Long,
        val strict: Int?,
        val parity: Pair<Int, Int>?,
        /** [sent, received] bytes of the app's uid over the timed passes only, or null when the phone cannot count. */
        val passNet: LongArray?,
        /** [sent, received] bytes over the idle baseline of [idleMs], or null. */
        val idleNet: LongArray?,
        val idleMs: Long,
        val batteryBefore: Battery?,
        val batteryAfter: Battery?,
        val errors: Int,
        val firstErrors: List<String>
    ) {
        /** Java heap growth over the level after the load, while questions were read (G2: at most 20 MB). */
        val heapGrowth: Long get() = (peakHeap - heapAfterLoad).coerceAtLeast(0)

        /** Bytes sent by the timed passes minus the idle baseline's, or null where either could not be counted. */
        val sent: Long? get() = netMinusIdle(passNet, idleNet)?.get(0)

        /** Bytes received by the timed passes minus the idle baseline's, or null where either could not be counted. */
        val received: Long? get() = netMinusIdle(passNet, idleNet)?.get(1)
    }

    private var errors = 0
    private val firstErrors = ArrayList<String>()
    private var peakPss: Long? = null
    private var peakHeap = 0L
    private var peakNative: Long? = null
    private var passNet: LongArray? = longArrayOf(0, 0)

    /**
     * The whole pack, on the caller's thread (the phone calls it on a background thread; the main thread only draws).
     * [modelFiles]: how many files of the future model the platform found in the app's assets (0 today), said in the
     * report so a baseline is never read as the model's figures.
     */
    fun run(modelFiles: Int = 0): Result {
        errors = 0
        firstErrors.clear()
        passNet = longArrayOf(0, 0)
        probe.watchStart()
        probe.progress(1, STEPS)
        val device = probe.device()
        val battery0 = probe.battery()
        probe.progress(2, STEPS)
        val pss0 = probe.pssKb()
        val heap0 = probe.javaHeapBytes()
        val native0 = probe.nativeHeapBytes()
        probe.progress(3, STEPS)
        val t0 = probe.nanos()
        var loadFailed: String? = null
        val state = try {
            engine.load()
        } catch (e: Exception) {
            loadFailed = nameOf(e)
            "not loaded"
        }
        val loadMs = msSince(t0)
        // The first question after the load: timed once, right here, before any warm-up.
        val first = sentences.firstOrNull()?.let { s ->
            val tq = probe.nanos()
            readCounting(s, 0)
            msSince(tq)
        }
        val pss1 = probe.pssKb()
        val heap1 = probe.javaHeapBytes()
        val native1 = probe.nativeHeapBytes()
        peakPss = pss1
        peakHeap = heap1
        peakNative = native1
        probe.progress(4, STEPS)
        // The idle baseline: the app's uid counters over [Settings.idleMs] of doing nothing, before the timed passes.
        val idleA = probe.netBytes()
        if (settings.idleMs > 0) probe.sleep(settings.idleMs)
        val idle = netDelta(idleA, probe.netBytes())
        probe.progress(5, STEPS)
        val all = pass("all threads")
        probe.progress(6, STEPS)
        val one = if (engine.useThreads(1)) pass("one thread").also { engine.useThreads(0) } else null
        probe.progress(7, STEPS)
        val drill = drill()
        probe.progress(8, STEPS)
        val parity = runCatching { engine.parity() }.getOrNull()
        probe.progress(9, STEPS)
        val battery1 = probe.battery()
        return Result(
            engineLabel = engine.label, engineState = state, modelFiles = modelFiles, device = device,
            pssBeforeKb = pss0, heapBefore = heap0, nativeBefore = native0, loadMs = loadMs, loadFailed = loadFailed,
            firstQuestionMs = first, pssAfterLoadKb = pss1, heapAfterLoad = heap1, nativeAfterLoad = native1, allThreads = all, oneThread = one,
            peakPssKb = peakPss, peakHeap = peakHeap, peakNative = peakNative, drill = drill, mainGapMs = probe.longestMainGapMs(),
            strict = probe.strictViolations(), parity = parity, passNet = passNet, idleNet = idle, idleMs = settings.idleMs,
            batteryBefore = battery0, batteryAfter = battery1, errors = errors, firstErrors = firstErrors.toList()
        )
    }

    /** One timed pass: the warm-up untimed, then every sentence once, one at a time. */
    private fun pass(label: String): Timings {
        sentences.take(settings.warmUp).forEachIndexed { i, s -> readCounting(s, i) }
        val times = DoubleArray(sentences.size)
        var n = 0
        val net0 = probe.netBytes()
        val start = probe.nanos()
        for ((i, s) in sentences.withIndex()) {
            if (msSince(start) > settings.passCapMs) break
            val t = probe.nanos()
            readCounting(s, i)
            times[n++] = msSince(t)
            if (n % settings.sampleEvery == 0) sample()
        }
        // The counters are read right after the last timed sentence; the warm-up and the samples are outside.
        passNet = addNet(passNet, netDelta(net0, probe.netBytes()))
        sample()
        return timings(label, times.copyOf(n), sentences.size)
    }

    private fun readCounting(s: Sentence, index: Int) {
        try {
            engine.read(s)
        } catch (e: Exception) {
            countError(index, e)
        }
    }

    private fun countError(index: Int, e: Throwable) {
        errors++
        if (firstErrors.size < 3) firstErrors += "#${index + 1} ${nameOf(e)}"
    }

    private fun sample() {
        probe.pssKb()?.let { p -> peakPss = maxOf(peakPss ?: 0L, p) }
        peakHeap = maxOf(peakHeap, probe.javaHeapBytes())
        probe.nativeHeapBytes()?.let { v -> peakNative = maxOf(peakNative ?: 0L, v) }
    }

    /**
     * The 1,500 ms drill: [Settings.drillCalls] sentences under the timeout, one call made late on purpose (it sleeps
     * [Settings.drillDelayMs] on its worker first), and one more call after it, which must be in time: the late worker's
     * result is dropped and it no longer holds the queue.
     */
    private fun drill(): Drill {
        if (sentences.isEmpty()) return Drill(0, 0, fallbackTaken = false, lateDiscarded = false, waitedMs = 0.0, failures = 0)
        Deadline(settings.timeoutMs).use { gate ->
            var inTime = 0
            var failures = 0
            val calls = minOf(settings.drillCalls, sentences.size)
            for (i in 0 until calls) {
                val s = sentences[i]
                val o = gate.ask({ engine.read(s) }, { engine.fallback(s) })
                if (o.answered) inTime++
                if (o.failed) failures++
            }
            val s = sentences[calls % sentences.size]
            val t = probe.nanos()
            val late = gate.ask({ probe.sleep(settings.drillDelayMs); engine.read(s) }, { engine.fallback(s) })
            val waited = msSince(t)
            val after = gate.ask({ engine.read(s) }, { engine.fallback(s) })
            if (after.failed) failures++
            return Drill(
                inTime = inTime, calls = calls, fallbackTaken = late.late && !late.answered,
                lateDiscarded = late.late && after.answered, waitedMs = waited, failures = failures
            )
        }
    }

    private fun msSince(startNanos: Long): Double = (probe.nanos() - startNanos) / 1_000_000.0

    /**
     * One call at a time on a worker thread of its own, waited for at most [timeoutMs]. A late call is cancelled
     * (interrupted), its worker shut down and replaced, and its result never read: the next call does not queue behind it.
     */
    internal class Deadline(private val timeoutMs: Long) : AutoCloseable {
        class Outcome(val answered: Boolean, val late: Boolean, val failed: Boolean)

        private var worker: ExecutorService = newWorker()

        fun ask(primary: () -> Unit, fallback: () -> Unit): Outcome {
            val f = worker.submit(Callable { primary() })
            return try {
                f.get(timeoutMs, TimeUnit.MILLISECONDS)
                Outcome(answered = true, late = false, failed = false)
            } catch (e: TimeoutException) {
                f.cancel(true)
                worker.shutdownNow()
                worker = newWorker()
                runCatching { fallback() }
                Outcome(answered = false, late = true, failed = false)
            } catch (e: ExecutionException) {
                runCatching { fallback() }
                Outcome(answered = false, late = false, failed = true)
            }
        }

        override fun close() {
            worker.shutdownNow()
        }

        private fun newWorker(): ExecutorService = Executors.newSingleThreadExecutor { r ->
            Thread(r, "phone-pack-worker").apply { isDaemon = true }
        }
    }

    companion object {
        /** The report's first words; scripts/check_phone_pack.py looks for them in the Play bundle (they must be absent). */
        const val MARK = "PHONE BUDGET RUN"
        const val STEPS = 9

        /** Proposed G2 limits (spec s.3), applied to the engine measured as its baseline. */
        const val P50_MS = 60.0
        const val P95_MS = 120.0
        const val P99_MS = 250.0
        const val COLD_MS = 3_000.0
        const val HEAP_GROWTH_MB = 20.0
        const val PSS_TOTAL_MB = 450.0
        const val MAIN_GAP_MS = 700L

        /** Said under the network figures: the counter is the whole app's, so only airplane mode settles it. */
        const val NET_ADVICE = "network proof: run with airplane mode ON for the strongest proof; with it OFF this is only a counter of the app's uid"

        private const val MB = 1024.0 * 1024.0

        /** Nearest rank: the smallest value with at least [p] percent of the values at or below it. */
        internal fun percentile(sorted: DoubleArray, p: Double): Double {
            if (sorted.isEmpty()) return 0.0
            val rank = ceil(p / 100.0 * sorted.size).toInt().coerceIn(1, sorted.size)
            return sorted[rank - 1]
        }

        internal fun timings(label: String, times: DoubleArray, of: Int): Timings {
            val sorted = times.sortedArray()
            return Timings(
                label = label, n = sorted.size, of = of,
                p50 = percentile(sorted, 50.0), p95 = percentile(sorted, 95.0), p99 = percentile(sorted, 99.0),
                max = sorted.lastOrNull() ?: 0.0, mean = if (sorted.isEmpty()) 0.0 else sorted.average(),
                stoppedEarly = sorted.size < of
            )
        }

        /** A word from the platform, cut to letters, digits and a few marks, one line, at most [max] characters. */
        internal fun clean(s: String, max: Int = 40): String =
            s.map { c -> if (c.isLetterOrDigit() || c in " ._-+()/") c else ' ' }.joinToString("")
                .replace(Regex(" +"), " ").trim().take(max).ifEmpty { "?" }

        private fun nameOf(e: Throwable): String = clean(e.javaClass.simpleName.ifEmpty { "Throwable" }, 40)

        private fun f1(x: Double): String = String.format(Locale.US, "%.1f", x)
        private fun mb(kb: Long?): String = if (kb == null) "n/a" else f1(kb / 1024.0)
        private fun mbBytes(b: Long): String = f1(b / MB)
        private fun nativeMb(b: Long?): String = if (b == null) "n/a" else mbBytes(b)
        private fun nativeGrowth(before: Long?, after: Long?): String =
            if (before == null || after == null) "n/a" else "+" + mbBytes((after - before).coerceAtLeast(0))

        /** Bytes between two [sent, received] readings; null when either is missing or a counter went backwards. */
        internal fun netDelta(before: LongArray?, after: LongArray?): LongArray? {
            if (before == null || after == null || before.size < 2 || after.size < 2) return null
            val d = longArrayOf(after[0] - before[0], after[1] - before[1])
            return if (d[0] < 0 || d[1] < 0) null else d
        }

        /** Sum of two deltas; null as soon as one of them is unknown. */
        internal fun addNet(a: LongArray?, b: LongArray?): LongArray? =
            if (a == null || b == null) null else longArrayOf(a[0] + b[0], a[1] + b[1])

        /** The passes' delta minus the idle baseline's (may be negative); null where either is unknown. */
        internal fun netMinusIdle(passes: LongArray?, idle: LongArray?): LongArray? =
            if (passes == null || idle == null) null else longArrayOf(passes[0] - idle[0], passes[1] - idle[1])

        /** The network limit: no bytes beyond the idle baseline; null (n/a) where the phone cannot count. */
        internal fun netOk(r: Result): Boolean? {
            val s = r.sent
            val v = r.received
            return if (s == null || v == null) null else s <= 0L && v <= 0L
        }

        /** The network lines: the passes, the idle baseline, the difference, and the plain word on airplane mode. */
        internal fun netLines(r: Result): List<String> {
            val p = r.passNet
            val i = r.idleNet
            if (p == null || i == null) return listOf("network bytes: not counted on this phone", NET_ADVICE)
            return listOf(
                "network bytes, timed passes only (the app's uid): sent ${p[0]}, received ${p[1]}; " +
                    "idle ${r.idleMs / 1000} s: sent ${i[0]}, received ${i[1]}; passes minus idle: sent ${r.sent}, received ${r.received}",
                NET_ADVICE
            )
        }

        /** One limit line: "name: pass" / "fail" / "n/a". */
        internal class Check(val name: String, val ok: Boolean?)

        internal fun checks(r: Result): List<Check> {
            val pssPeakMb = r.peakPssKb?.let { it / 1024.0 }
            return listOf(
                Check("P50 <= ${P50_MS.toInt()} ms", r.allThreads.n > 0 && r.allThreads.p50 <= P50_MS),
                Check("P95 <= ${P95_MS.toInt()} ms", r.allThreads.n > 0 && r.allThreads.p95 <= P95_MS),
                Check("P99 <= ${P99_MS.toInt()} ms", r.allThreads.n > 0 && r.allThreads.p99 <= P99_MS),
                Check("cold load <= ${COLD_MS.toInt()} ms", r.loadFailed == null && r.loadMs <= COLD_MS),
                Check("Java heap growth <= ${HEAP_GROWTH_MB.toInt()} MB", r.heapGrowth / MB <= HEAP_GROWTH_MB),
                Check("app PSS <= ${PSS_TOTAL_MB.toInt()} MB", pssPeakMb?.let { it <= PSS_TOTAL_MB }),
                Check("main-thread gap <= $MAIN_GAP_MS ms", if (r.mainGapMs < 0) null else r.mainGapMs <= MAIN_GAP_MS),
                Check("timeout fallback", r.drill.fallbackTaken && r.drill.lateDiscarded),
                Check("network passes minus idle 0 / 0", netOk(r)),
                Check("StrictMode 0", r.strict?.let { it == 0 }),
                Check("errors 0", r.errors == 0 && r.drill.failures == 0)
            )
        }

        /**
         * The text block the screen shows, "Copy text" copies and the cache file holds: numbers, the device line and words
         * written here. About 30 lines.
         */
        fun report(r: Result, packDay: String = "2 Dec 2026"): String = buildString {
            val d = r.device
            appendLine("$MARK v1 (pack $packDay)")
            appendLine(
                "device: ${clean(d.maker, 20)} ${clean(d.model)}, Android ${d.api}, ${clean(d.abi, 16)}, ${d.cores} cores, " +
                    "RAM ${d.totalRamMb} MB (free ${d.freeRamMb} MB), " + if (d.emulator) "EMULATOR" else "real device"
            )
            appendLine("engine: ${clean(r.engineLabel, 60)}; ${clean(r.engineState, 40)}")
            appendLine(
                if (r.modelFiles > 0) "e5 model files in this APK: ${r.modelFiles} (not read by this pack yet)"
                else "e5 model in this APK: no; NOT measured. The figures are the current engine's (baseline)"
            )
            appendLine("before load: PSS ${mb(r.pssBeforeKb)} MB, Java heap ${mbBytes(r.heapBefore)} MB, native heap ${nativeMb(r.nativeBefore)} MB")
            appendLine(
                "cold load: ${f1(r.loadMs)} ms" + (r.loadFailed?.let { " FAILED ($it)" } ?: "") +
                    "; PSS ${mb(r.pssAfterLoadKb)} MB; Java heap +${mbBytes((r.heapAfterLoad - r.heapBefore).coerceAtLeast(0))} MB" +
                    "; native heap " + nativeGrowth(r.nativeBefore, r.nativeAfterLoad) + " MB"
            )
            appendLine(
                "first question after load: " + (r.firstQuestionMs?.let { "${f1(it)} ms" } ?: "n/a") +
                    " (timed once, right after the load, before any warm-up)"
            )
            for (t in listOfNotNull(r.allThreads, r.oneThread)) {
                appendLine(
                    "timed: n=${t.n}/${t.of} P50 ${f1(t.p50)} ms, P95 ${f1(t.p95)} ms, P99 ${f1(t.p99)} ms, " +
                        "max ${f1(t.max)} ms, mean ${f1(t.mean)} ms (${t.label})" + if (t.stoppedEarly) " STOPPED AT THE CAP" else ""
                )
            }
            if (r.oneThread == null) appendLine("timed (one thread): n/a, this engine reads on one thread")
            appendLine(
                "peak PSS ${mb(r.peakPssKb)} MB; peak Java heap ${mbBytes(r.peakHeap)} MB; heap growth ${mbBytes(r.heapGrowth)} MB; " +
                    "peak native heap ${nativeMb(r.peakNative)} MB"
            )
            val dr = r.drill
            appendLine(
                "timeout drill: ${dr.inTime}/${dr.calls} in time; late call: fallback taken ${yes(dr.fallbackTaken)}, " +
                    "late result dropped ${yes(dr.lateDiscarded)}, waited ${f1(dr.waitedMs)} ms"
            )
            appendLine("main thread longest gap: " + if (r.mainGapMs < 0) "n/a" else "${r.mainGapMs} ms")
            appendLine("StrictMode (main thread): " + (r.strict?.let { "$it violations" } ?: "not counted on this Android"))
            appendLine("tokenizer parity: " + (r.parity?.let { "${it.first}/${it.second}" } ?: "n/a (no tokenizer in this APK)"))
            for (l in netLines(r)) appendLine(l)
            appendLine("battery: ${battery(r.batteryBefore)} -> ${battery(r.batteryAfter)}")
            appendLine("errors: ${r.errors + r.drill.failures}" + if (r.firstErrors.isEmpty()) "" else " (" + r.firstErrors.joinToString(", ") + ")")
            val list = checks(r)
            appendLine("LIMITS (proposed G2, applied to this engine as its baseline):")
            for (c in list) appendLine(" ${c.name}: " + when (c.ok) { true -> "pass"; false -> "FAIL"; null -> "n/a" })
            val failed = list.count { it.ok == false }
            val counted = list.count { it.ok != null }
            append("VERDICT: " + if (failed == 0) "PASS ($counted/$counted counted)" else "FAIL ($failed of $counted)")
        }

        private fun yes(b: Boolean) = if (b) "yes" else "no"

        private fun battery(b: Battery?): String =
            if (b == null) "n/a" else "${f1(b.tenthsC / 10.0)} C ${b.levelPct}%"

        /** Invented customers for the engine's book: 1,000 names, as a shop's size (the on-device speed test's pairs). */
        fun bookNames(size: Int = 1_000): List<String> {
            val out = LinkedHashSet<String>(size * 2)
            out += NAMES_BY_SCRIPT.values.flatten()
            outer@ for (first in FIRST) for (second in SECOND) {
                if (out.size >= size) break@outer
                out += "$first $second"
            }
            return out.take(size)
        }

        /** Invented goods in every script the sentences use. */
        fun goods(): List<String> = GOODS_BY_SCRIPT.values.flatten()

        private val FIRST = listOf(
            "Zarnosh", "Qadeer", "Waleed", "Shahzeb", "Arsalan", "Danish", "Fahad", "Haris", "Ibad", "Junaid",
            "Kashif", "Luqman", "Moiz", "Nabeel", "Owais", "Rameez", "Sarmad", "Taimoor", "Umair", "Wajid",
            "Yasir", "Zeeshan", "Adeel", "Basit", "Daniyal", "Ehsan", "Faraz", "Ghazanfar", "Hammad", "Irfan",
            "Jawad", "Kamil", "Laeeq", "Mudassar", "Nauman", "Obaid", "Qasim", "Rizwan", "Sohaib", "Talha"
        )
        private val SECOND = listOf(
            "Store", "Kiryana", "Sons", "Brothers", "Mart", "Agency", "Centre", "Depot", "House", "Point",
            "Sahab", "Bhai", "Malik", "Sheikh", "Mirza", "Qureshi", "Siddiqui", "Ansari", "Farooqi",
            "Hashmi", "Jafri", "Naqvi", "Rizvi", "Zaidi", "Traders"
        )

        /** Invented names per script (lesson 80: no real customer, no real shop). */
        internal val NAMES_BY_SCRIPT: Map<String, List<String>> = linkedMapOf(
            "latin" to listOf("Zarnosh Mart", "Qadeer Sons", "Waleed Depot"),
            "urdu" to listOf("زرنوش مارٹ", "قدیر سنز", "ولید ڈپو"),
            "arabic" to listOf("زرنوش", "قدير", "وليد"),
            "hindi" to listOf("ज़रनोश मार्ट", "क़दीर संस", "वलीद डिपो"),
            "bengali" to listOf("জারনোশ মার্ট", "কাদির সন্স", "ওয়ালিদ ডিপো")
        )

        /** Invented goods per script. */
        internal val GOODS_BY_SCRIPT: Map<String, List<String>> = linkedMapOf(
            "latin" to listOf("Chandni Atta", "Moti Chai", "Sabz Beej"),
            "urdu" to listOf("چاندنی آٹا", "موتی چائے", "سبز بیج"),
            "arabic" to listOf("دقيق القمر", "شاي موتي", "بذور خضراء"),
            "hindi" to listOf("चांदनी आटा", "मोती चाय", "सब्ज़ बीज"),
            "bengali" to listOf("চাঁদনী আটা", "মোতি চা", "সবুজ বীজ")
        )

        private val AMOUNTS = listOf("450", "1200", "75")

        /** Which script each language's names and goods are written in. */
        private val SCRIPT = mapOf(
            "en" to "latin", "ur-Latn" to "latin", "id" to "latin", "ur" to "urdu", "sd" to "urdu", "fa" to "urdu",
            "ar" to "arabic", "hi" to "hindi", "bn" to "bengali"
        )

        /** Twelve frames per language, written for this pack: {N} a name, {G} goods, {A} an amount. */
        internal val FRAMES: Map<String, List<String>> = linkedMapOf(
            "en" to listOf(
                "how much does {N} owe me", "{N} paid {A} rupees today", "I gave {N} {A} on credit",
                "what is the rate of {G}", "how much {G} is left in stock", "show {N}'s statement for this month",
                "who owes me more than {A}", "add {A} cash in to the cashbook", "remind {N} to pay",
                "how much {G} did I sell today", "{N} took two bags of {G}", "save {N}'s number 0300 0000001"
            ),
            "ur-Latn" to listOf(
                "{N} ka kitna baqaya hai", "{N} ne aaj {A} rupay diye", "maine {N} ko {A} udhaar diye",
                "{G} ka rate kya hai", "{G} kitni bachi hai", "{N} ka is mahine ka hisaab dikhao",
                "kis ka baqaya {A} se zyada hai", "cashbook mein {A} jama karo", "{N} ko yaad dilao paise dene hain",
                "aaj {G} kitni biki", "{N} ne {G} ki do bori li", "{N} ka number 0300 0000002 save karo"
            ),
            "ur" to listOf(
                "{N} کا کتنا بقایا ہے", "{N} نے آج {A} روپے دیے", "میں نے {N} کو {A} ادھار دیے",
                "{G} کا ریٹ کیا ہے", "{G} کتنی باقی ہے", "{N} کا اس مہینے کا حساب دکھاؤ",
                "کس کا بقایا {A} سے زیادہ ہے", "کیش بک میں {A} جمع کرو", "{N} کو یاد دلاؤ کہ پیسے دینے ہیں",
                "آج {G} کتنی بکی", "{N} نے {G} کی دو بوریاں لیں", "{N} کا نمبر محفوظ کرو"
            ),
            "sd" to listOf(
                "{N} جو ڪيترو بقايا آهي", "{N} اڄ {A} رپيا ڏنا", "مون {N} کي {A} اڌار ڏنا",
                "{G} جو اگهه ڇا آهي", "{G} ڪيترو بچيل آهي", "{N} جو هن مهيني جو حساب ڏيکاريو",
                "ڪنهن جو بقايا {A} کان وڌيڪ آهي", "ڪيش بڪ ۾ {A} جمع ڪريو", "{N} کي ياد ڏياريو ته پئسا ڏيڻا آهن",
                "اڄ {G} ڪيترو وڪاميو", "{N} {G} جون ٻه ٻوريون ورتيون", "{N} جو نمبر محفوظ ڪريو"
            ),
            "fa" to listOf(
                "{N} چقدر بدهکار است", "{N} امروز {A} پرداخت کرد", "به {N} {A} نسیه دادم",
                "قیمت {G} چند است", "چقدر {G} باقی مانده", "صورت حساب این ماه {N} را نشان بده",
                "بدهی چه کسی بیشتر از {A} است", "{A} نقد به دفتر صندوق اضافه کن", "به {N} یادآوری کن که پول بدهد",
                "امروز چقدر {G} فروختم", "{N} دو کیسه {G} برد", "شماره {N} را ذخیره کن"
            ),
            "ar" to listOf(
                "كم يدين لي {N}", "دفع {N} اليوم {A}", "أعطيت {N} {A} بالدين",
                "ما سعر {G}", "كم بقي من {G} في المخزن", "اعرض كشف حساب {N} لهذا الشهر",
                "من عليه دين أكثر من {A}", "أضف {A} نقدا إلى دفتر الصندوق", "ذكر {N} بالدفع",
                "كم بعت من {G} اليوم", "أخذ {N} كيسين من {G}", "احفظ رقم {N}"
            ),
            "hi" to listOf(
                "{N} का कितना बकाया है", "{N} ने आज {A} रुपये दिए", "मैंने {N} को {A} उधार दिए",
                "{G} का रेट क्या है", "{G} कितना बचा है", "{N} का इस महीने का हिसाब दिखाओ",
                "किसका बकाया {A} से ज़्यादा है", "कैशबुक में {A} जमा करो", "{N} को याद दिलाओ कि पैसे देने हैं",
                "आज {G} कितना बिका", "{N} ने {G} की दो बोरी ली", "{N} का नंबर सेव करो"
            ),
            "bn" to listOf(
                "{N} এর কাছে কত বাকি", "{N} আজ {A} টাকা দিয়েছে", "আমি {N} কে {A} টাকা বাকিতে দিয়েছি",
                "{G} এর দাম কত", "{G} কত বাকি আছে", "{N} এর এই মাসের হিসাব দেখাও",
                "কার বাকি {A} টাকার বেশি", "ক্যাশবুকে {A} জমা করো", "{N} কে টাকা দেওয়ার কথা মনে করিয়ে দাও",
                "আজ {G} কত বিক্রি হলো", "{N} দুই বস্তা {G} নিয়েছে", "{N} এর নম্বর সেভ করো"
            ),
            "id" to listOf(
                "berapa utang {N}", "{N} bayar {A} hari ini", "saya kasih {N} {A} sebagai utang",
                "berapa harga {G}", "berapa sisa stok {G}", "tampilkan laporan {N} bulan ini",
                "siapa yang utangnya lebih dari {A}", "tambah kas masuk {A}", "ingatkan {N} untuk bayar",
                "berapa {G} terjual hari ini", "{N} ambil dua karung {G}", "simpan nomor {N} 0300 0000003"
            )
        )

        /** The pack's 300 sentences: every frame of every language filled three ways, the languages taken in turn. */
        val SENTENCES: List<Sentence> by lazy { build(300) }

        internal fun build(count: Int): List<Sentence> {
            val perLanguage = FRAMES.map { (lang, frames) ->
                val script = SCRIPT.getValue(lang)
                val names = NAMES_BY_SCRIPT.getValue(script)
                val goods = GOODS_BY_SCRIPT.getValue(script)
                (0 until 3).flatMap { k ->
                    frames.mapIndexed { i, fr ->
                        Sentence(
                            lang,
                            fr.replace("{N}", names[(i + k) % names.size]).replace("{G}", goods[(i + 2 * k) % goods.size])
                                .replace("{A}", AMOUNTS[(i + k) % AMOUNTS.size])
                        )
                    }
                }
            }
            val out = ArrayList<Sentence>(count)
            var i = 0
            while (out.size < count && perLanguage.any { i < it.size }) {
                for (list in perLanguage) if (i < list.size && out.size < count) out += list[i]
                i++
            }
            return out
        }
    }
}
