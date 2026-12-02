package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * The one-tap phone test pack's loop ([PhoneBudgetRun], docs/phone-pack-02dec2026.md): exact percentiles on known inputs, a
 * whole run on a made-up clock, no sentence (nor a name or goods in it) in anything the pack prints or saves, the 1,500 ms
 * drill's fallback and dropped late result, the limit lines, the invented sentences, and the sources of the pack opening
 * nothing of the owner's. Each guard is held by a test that reaches it directly (lesson 129).
 */
class PhoneBudgetRunTest {

    /** A clock the engine moves: a sentence costs what [cost] says, so every figure of a run is known in advance. */
    private class FakeClock {
        val nanos = AtomicLong(0)
        fun advanceMs(ms: Double) {
            nanos.addAndGet((ms * 1_000_000).toLong())
        }
    }

    private class FakeProbe(
        val clock: FakeClock,
        var net: LongArray? = longArrayOf(1_000, 2_000),
        val heap: () -> Long = { 50L * 1024 * 1024 },
        val pss: () -> Long? = { 200_000L },
        val gap: Long = 30,
        val strict: Int? = 0,
        val model: String = "Model X"
    ) : PhoneBudgetRun.Probe {
        var netReads = 0
        override fun device() = PhoneBudgetRun.Device("Maker", model, 34, "arm64-v8a", 8, 7_600, 3_000, emulator = false)
        override fun nanos() = clock.nanos.get()
        override fun pssKb() = pss()
        override fun javaHeapBytes() = heap()
        override fun netBytes(): LongArray? {
            netReads++
            return net?.copyOf()
        }
        override fun battery() = PhoneBudgetRun.Battery(315, 80)
        override fun longestMainGapMs() = gap
        override fun strictViolations() = strict
    }

    private class FakeEngine(val clock: FakeClock, val cost: (PhoneBudgetRun.Sentence) -> Double) : PhoneBudgetRun.Engine {
        override val label = "fake engine"
        val fallbacks = AtomicLong(0)
        override fun load(): String {
            clock.advanceMs(40.0)
            return "with sense"
        }
        override fun read(s: PhoneBudgetRun.Sentence) {
            clock.advanceMs(cost(s))
        }
        override fun fallback(s: PhoneBudgetRun.Sentence) {
            fallbacks.incrementAndGet()
        }
    }

    private val quick = PhoneBudgetRun.Settings(warmUp = 5, timeoutMs = 400, drillCalls = 5, drillDelayMs = 1_500)

    @Test
    fun percentilesAreExactNearestRank() {
        val hundred = DoubleArray(100) { (it + 1).toDouble() }
        assertEquals(50.0, PhoneBudgetRun.percentile(hundred, 50.0), 0.0)
        assertEquals(95.0, PhoneBudgetRun.percentile(hundred, 95.0), 0.0)
        assertEquals(99.0, PhoneBudgetRun.percentile(hundred, 99.0), 0.0)
        val ten = DoubleArray(10) { (it + 1).toDouble() }
        assertEquals(5.0, PhoneBudgetRun.percentile(ten, 50.0), 0.0)
        assertEquals(10.0, PhoneBudgetRun.percentile(ten, 95.0), 0.0)
        assertEquals(10.0, PhoneBudgetRun.percentile(ten, 99.0), 0.0)
        assertEquals(7.0, PhoneBudgetRun.percentile(doubleArrayOf(7.0), 50.0), 0.0)
        assertEquals(0.0, PhoneBudgetRun.percentile(DoubleArray(0), 50.0), 0.0)
        // timings() sorts first: the same figures from a shuffled input, with max and mean.
        val shuffled = hundred.toList().shuffled(java.util.Random(7)).toDoubleArray()
        val t = PhoneBudgetRun.timings("x", shuffled, 120)
        assertEquals(50.0, t.p50, 0.0)
        assertEquals(95.0, t.p95, 0.0)
        assertEquals(99.0, t.p99, 0.0)
        assertEquals(100.0, t.max, 0.0)
        assertEquals(50.5, t.mean, 1e-9)
        assertTrue("100 of 120 is a pass that stopped early", t.stoppedEarly)
    }

    @Test
    fun aWholeRunOnAKnownClockGivesKnownFigures() {
        val sentences = (1..100).map { PhoneBudgetRun.Sentence("en", "invented sentence $it") }
        val cost = sentences.withIndex().associate { (i, s) -> s to (i + 1).toDouble() }
        val clock = FakeClock()
        val heaps = ArrayDeque(listOf(10L, 12L, 15L, 40L, 13L).map { it * 1024 * 1024 })
        val probe = FakeProbe(clock, heap = { heaps.removeFirstOrNull() ?: (14L * 1024 * 1024) })
        val r = PhoneBudgetRun(FakeEngine(clock) { cost.getValue(it) }, probe, sentences, quick).run()
        assertEquals(100, r.allThreads.n)
        assertEquals(50.0, r.allThreads.p50, 0.0)
        assertEquals(95.0, r.allThreads.p95, 0.0)
        assertEquals(99.0, r.allThreads.p99, 0.0)
        assertEquals(100.0, r.allThreads.max, 0.0)
        assertEquals(40.0, r.loadMs, 0.0)
        assertNull("the fake engine has no thread switch: no one-thread pass", r.oneThread)
        // heap: 10 before, 12 after the load, a 40 MB peak sampled during the questions -> growth 28 MB
        assertEquals(40L * 1024 * 1024, r.peakHeap)
        assertEquals(28L * 1024 * 1024, r.heapGrowth)
        assertEquals(0L, r.sent)
        assertEquals(0L, r.received)
        assertEquals(2, probe.netReads)
        val report = PhoneBudgetRun.report(r)
        assertTrue(report, report.startsWith(PhoneBudgetRun.MARK))
        assertTrue(report, report.contains("timed: n=100/100 P50 50.0 ms, P95 95.0 ms, P99 99.0 ms, max 100.0 ms"))
        assertTrue(report, report.contains(" Java heap growth <= 20 MB: FAIL"))
        assertTrue(report, report.contains("e5 model in this APK: no; NOT measured"))
        assertTrue(report, report.lines().size in 20..35)
    }

    @Test
    fun noSentenceNameOrGoodsReachesTheOutput() {
        val clock = FakeClock()
        val sentences = PhoneBudgetRun.SENTENCES
        // An engine whose failures quote the sentence, as a careless exception might.
        val engine = object : PhoneBudgetRun.Engine {
            override val label = "fake engine"
            override fun load() = "with sense"
            override fun read(s: PhoneBudgetRun.Sentence) {
                clock.advanceMs(1.0)
                if (s.text.length % 7 == 0) throw IllegalStateException("could not read: " + s.text)
            }
        }
        val r = PhoneBudgetRun(engine, FakeProbe(clock), sentences, quick).run()
        assertTrue("some sentences failed on purpose", r.errors > 0)
        val out = PhoneBudgetRun.report(r)
        for (s in sentences) assertFalse("a sentence reached the output", out.contains(s.text))
        val words = PhoneBudgetRun.NAMES_BY_SCRIPT.values.flatten() + PhoneBudgetRun.GOODS_BY_SCRIPT.values.flatten() +
            PhoneBudgetRun.bookNames()
        for (w in words) assertFalse("an invented name or goods ($w) reached the output", out.contains(w))
        assertFalse(out.contains("could not read"))
        assertTrue(out, r.firstErrors.all { Regex("""#\d+ IllegalStateException""").matches(it) })
        assertFalse("no phone number in the output", Regex("""03\d\d[ -]?\d{7}""").containsMatchIn(out))
        // The sentence object never shows its text either.
        val one = sentences.first()
        assertFalse(one.toString().contains(one.text))
    }

    @Test
    fun theDeviceLineCannotCarryMoreThanOneLine() {
        val clock = FakeClock()
        val probe = FakeProbe(clock, model = "Reno\nserial: ABC123 imei=1;‮evil")
        val r = PhoneBudgetRun(FakeEngine(clock) { 1.0 }, probe, PhoneBudgetRun.SENTENCES.take(40), quick).run()
        val out = PhoneBudgetRun.report(r)
        val device = out.lines()[1]
        assertTrue(device, device.startsWith("device: Maker Reno serial ABC123 imei 1"))
        assertFalse(device.contains("‮"))
        assertFalse(device.contains("serial:"))
        assertEquals("a newline in a model name made no extra line", PhoneBudgetRun.report(
            PhoneBudgetRun(FakeEngine(clock) { 1.0 }, FakeProbe(clock), PhoneBudgetRun.SENTENCES.take(40), quick).run()
        ).lines().size, out.lines().size)
        assertTrue(PhoneBudgetRun.clean("x".repeat(100)).length <= 40)
    }

    @Test
    fun aLateCallFallsBackAndDoesNotHoldTheNextOne() {
        val fellBack = AtomicBoolean(false)
        PhoneBudgetRun.Deadline(200).use { gate ->
            val t = System.nanoTime()
            // A late call that ignores the interrupt, as a blocked native call would.
            val late = gate.ask({ uninterruptibleWait(3_000) }, { fellBack.set(true) })
            val waited = (System.nanoTime() - t) / 1_000_000
            assertTrue("the late call was given up", late.late && !late.answered)
            assertTrue("the fallback answered", fellBack.get())
            assertTrue("waited $waited ms, not the 3 s sleep", waited < 1_500)
            val next = gate.ask({ }, { })
            assertTrue("the next call is answered in time (the late worker no longer holds it)", next.answered && !next.late)
            val failed = gate.ask({ throw IllegalArgumentException("x") }, { fellBack.set(false) })
            assertTrue(failed.failed && !failed.answered)
            assertFalse("a failing call falls back too", fellBack.get())
        }
    }

    @Test
    fun theDrillInARunTakesTheFallbackAndDropsTheLateResult() {
        val clock = FakeClock()
        val engine = FakeEngine(clock) { 1.0 }
        val r = PhoneBudgetRun(engine, FakeProbe(clock), PhoneBudgetRun.SENTENCES.take(40), quick).run()
        assertEquals(5, r.drill.calls)
        assertEquals(5, r.drill.inTime)
        assertTrue(r.drill.fallbackTaken)
        assertTrue(r.drill.lateDiscarded)
        assertEquals(1L, engine.fallbacks.get())
        val out = PhoneBudgetRun.report(r)
        assertTrue(out, out.contains("timeout drill: 5/5 in time; late call: fallback taken yes, late result dropped yes"))
        assertTrue(out, out.contains(" timeout fallback: pass"))
        assertTrue(out, out.trimEnd().endsWith("VERDICT: PASS (11/11 counted)"))
    }

    @Test
    fun limitsFailOnNetworkMainThreadAndStrictMode() {
        val clock = FakeClock()
        var reads = 0
        val probe = object : PhoneBudgetRun.Probe by FakeProbe(clock, gap = 701, strict = 2) {
            override fun netBytes(): LongArray = if (reads++ == 0) longArrayOf(100, 100) else longArrayOf(100, 164)
        }
        val r = PhoneBudgetRun(FakeEngine(clock) { 1.0 }, probe, PhoneBudgetRun.SENTENCES.take(40), quick).run()
        assertEquals(0L, r.sent)
        assertEquals(64L, r.received)
        val out = PhoneBudgetRun.report(r)
        assertTrue(out, out.contains(" network 0 / 0: FAIL"))
        assertTrue(out, out.contains(" main-thread gap <= 700 ms: FAIL"))
        assertTrue(out, out.contains(" StrictMode 0: FAIL"))
        assertTrue(out, out.contains("VERDICT: FAIL (3 of 11)"))
        // A phone that cannot count is "n/a", never a pass.
        val none = PhoneBudgetRun(FakeEngine(clock) { 1.0 }, FakeProbe(clock, net = null, strict = null), PhoneBudgetRun.SENTENCES.take(40), quick).run()
        val noneOut = PhoneBudgetRun.report(none)
        assertTrue(noneOut, noneOut.contains(" network 0 / 0: n/a"))
        assertTrue(noneOut, noneOut.contains("network bytes: not counted on this phone"))
        assertTrue(noneOut, noneOut.contains("VERDICT: PASS (9/9 counted)"))
        // Slow figures fail their lines.
        val slow = PhoneBudgetRun(FakeEngine(clock) { 300.0 }, FakeProbe(clock), PhoneBudgetRun.SENTENCES.take(40), quick).run()
        val slowOut = PhoneBudgetRun.report(slow)
        for (l in listOf(" P50 <= 60 ms: FAIL", " P95 <= 120 ms: FAIL", " P99 <= 250 ms: FAIL")) assertTrue(slowOut, slowOut.contains(l))
    }

    @Test
    fun aLoadThatFailsIsSaidAndFailsItsLine() {
        val clock = FakeClock()
        val engine = object : PhoneBudgetRun.Engine {
            override val label = "fake engine"
            override fun load(): String = throw java.io.IOException("asset hudhud/secret-name missing")
            override fun read(s: PhoneBudgetRun.Sentence) = clock.advanceMs(1.0)
        }
        val r = PhoneBudgetRun(engine, FakeProbe(clock), PhoneBudgetRun.SENTENCES.take(40), quick).run()
        val out = PhoneBudgetRun.report(r)
        assertTrue(out, out.contains("FAILED (IOException)"))
        assertTrue(out, out.contains(" cold load <= 3000 ms: FAIL"))
        assertFalse(out.contains("secret-name"))
    }

    @Test
    fun theSentencesAreInventedAndCoverNineLanguages() {
        val s = PhoneBudgetRun.SENTENCES
        assertEquals(300, s.size)
        val byLang = s.groupingBy { it.language }.eachCount()
        assertEquals(setOf("en", "ur-Latn", "ur", "sd", "fa", "ar", "hi", "bn", "id"), byLang.keys)
        assertTrue(byLang.toString(), byLang.values.all { it >= 33 })
        assertEquals("no two sentences alike", s.size, s.map { it.language + it.text }.toSet().size)
        assertEquals("the warm-up spans every language", 9, s.take(30).map { it.language }.toSet().size)
        val phone = Regex("""0?3\d\d[ -]?\d{7}""")
        val protectedWord = Regex("""seal|reserve|situation|test[\s_.\-]?a\b""", RegexOption.IGNORE_CASE)
        for (x in s) {
            assertFalse(x.text, x.text.contains("{") || x.text.contains("}"))
            for (m in phone.findAll(x.text)) assertTrue(m.value, Regex("""0300 000000\d""").matches(m.value))
            assertFalse(x.text, protectedWord.containsMatchIn(x.text))
        }
        assertEquals(1_000, PhoneBudgetRun.bookNames().size)
        assertEquals(1_000, PhoneBudgetRun.bookNames().toSet().size)
    }

    /**
     * The pack's own sources open nothing of the owner's: no database, contacts, messages, shared files, location, device
     * ids or network in the shared loop or the phone's screen; the phone writes only its one file in the app's cache and
     * opens only the app's own sense.bin asset. Comments are not read (they describe what is NOT done).
     */
    @Test
    fun thePackSourcesOpenNothingOfTheOwners() {
        val loop = source("shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/PhoneBudgetRun.kt")
        for (bad in listOf("java.io", "java.net", "java.nio", "File(", "URL(", "Socket", "println", "Log.", "System.out", "System.err"))
            assertFalse("PhoneBudgetRun.kt holds $bad", loop.contains(bad))
        val dir = "app/src/devtools/java/com/innovation313/roshankhata/devtools"
        val phone = listOf("$dir/PhoneBudgetActivity.kt", "$dir/PhonePackParts.kt").joinToString("\n") { source(it) }
        val refused = listOf(
            "KhataDatabase", "KhataDao", "Room", "contentResolver", "ContentResolver", "ContactsContract", "Telephony",
            "SmsManager", "MediaStore", "Environment.", "getExternalFilesDir", "openFileInput", "filesDir", "getDatabasePath",
            "SharedPreferences", "getSharedPreferences", "LocationManager", "Settings.Secure", "ANDROID_ID", "Build.SERIAL",
            "getSerial", "getImei", "getDeviceId", "AccountManager", "java.net", "HttpURLConnection", "okhttp3", "Socket",
            "URL(", "Log.", "println", "speed_sample", "heldout", "seal", "reserve", "situation", "test-a", "Snapshots",
            "Backup", "Drive"
        )
        for (bad in refused) assertFalse("the phone pack holds $bad", phone.contains(bad))
        assertEquals("the only file is the one in the app's cache", listOf("File(app.cacheDir, FILE_NAME)"),
            Regex("""File\([^)]*\)""").findAll(phone).map { it.value }.toList())
        assertEquals("the only asset opened is sense.bin", listOf("assets.open(MODEL)"),
            Regex("""assets\.open\([^)]*\)""").findAll(phone).map { it.value }.toList())
        assertTrue(phone.contains("const val MODEL = \"hudhud/sense.bin\""))
        assertTrue("TrafficStats counts the bytes", phone.contains("TrafficStats.getUidTxBytes") && phone.contains("TrafficStats.getUidRxBytes"))
    }

    private fun uninterruptibleWait(ms: Long) {
        val end = System.nanoTime() + ms * 1_000_000
        while (System.nanoTime() < end) {
            try {
                Thread.sleep(10)
            } catch (e: InterruptedException) {
                // keeps waiting, as native code does
            }
        }
    }

    /** A repository file's code without its comment lines, from the shared module's folder (Gradle) or the root (harness). */
    private fun source(path: String): String {
        val f = listOf(File("../$path"), File(path)).first { it.isFile }
        return f.readLines().filterNot {
            val t = it.trimStart()
            t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")
        }.joinToString("\n") { it.substringBefore(" // ") }
    }
}
