package com.innovation313.roshankhata.devtools

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.data.HudhudBook
import com.innovation313.roshankhata.data.HudhudSense
import com.innovation313.roshankhata.data.HudhudSenseState
import com.innovation313.roshankhata.data.PhoneBudgetRun
import java.util.concurrent.atomic.AtomicInteger

/**
 * The phone's numbers for [PhoneBudgetRun] (dev and debug APKs only, the devtools source set). Each read is a platform
 * counter: the clock, the app's own memory, the app uid's network byte counters, the battery's sticky broadcast, and the
 * main-thread heartbeat. Nothing here opens a file, the book, contacts, messages or the network, and the device line has
 * no serial, IMEI, account or place (PhoneBudgetRun.Device has no field for one).
 */
class PhoneProbe(
    private val app: Context,
    private val beat: PhoneBudgetActivity.Heartbeat,
    private val strict: AtomicInteger,
    private val strictCounted: Boolean,
    private val onStep: (Int, Int) -> Unit
) : PhoneBudgetRun.Probe {

    override fun device(): PhoneBudgetRun.Device {
        val mem = ActivityManager.MemoryInfo()
        app.getSystemService(ActivityManager::class.java)?.getMemoryInfo(mem)
        return PhoneBudgetRun.Device(
            maker = Build.MANUFACTURER ?: "?", model = Build.MODEL ?: "?", api = Build.VERSION.SDK_INT,
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "?", cores = Runtime.getRuntime().availableProcessors(),
            totalRamMb = mem.totalMem / MB, freeRamMb = mem.availMem / MB, emulator = emulator()
        )
    }

    override fun nanos(): Long = SystemClock.elapsedRealtimeNanos()

    override fun pssKb(): Long? = runCatching {
        val info = Debug.MemoryInfo()
        Debug.getMemoryInfo(info)
        info.totalPss.toLong()
    }.getOrNull()

    override fun javaHeapBytes(): Long = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }

    /** The native (C/C++) heap the app has allocated, in bytes. */
    override fun nativeHeapBytes(): Long? = runCatching { Debug.getNativeHeapAllocatedSize() }.getOrNull()

    /** The app uid's byte counters (UNSUPPORTED, -1, on a phone that cannot count them: then "not counted"). */
    override fun netBytes(): LongArray? {
        val uid = android.os.Process.myUid()
        val sent = TrafficStats.getUidTxBytes(uid)
        val received = TrafficStats.getUidRxBytes(uid)
        return if (sent < 0 || received < 0) null else longArrayOf(sent, received)
    }

    override fun battery(): PhoneBudgetRun.Battery? = runCatching {
        // The sticky battery broadcast: a null receiver only reads the last one, nothing is registered.
        val i = ContextCompat.registerReceiver(app, null, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
            ?: return@runCatching null
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        PhoneBudgetRun.Battery(i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0), if (level < 0) -1 else level * 100 / scale)
    }.getOrNull()

    override fun watchStart() {
        strict.set(0)
        beat.start()
    }

    override fun longestMainGapMs(): Long = beat.longest

    override fun strictViolations(): Int? = if (strictCounted) strict.get() else null

    override fun progress(step: Int, of: Int) = onStep(step, of)

    private fun emulator(): Boolean = Build.FINGERPRINT.startsWith("generic") || Build.FINGERPRINT.contains("emulator") ||
        Build.HARDWARE.contains("ranchu") || Build.HARDWARE.contains("goldfish") || Build.PRODUCT.contains("sdk")

    private companion object {
        const val MB = 1024L * 1024L
    }
}

/**
 * The CURRENT on-phone engine, as Hudhud's sheet asks it: `Hudhud.understand` (the rules and the learnt sense.bin) over a
 * shop-sized invented book (PhoneBudgetRun.bookNames, goods) and the app's own help pages (HudhudBook.topics: the app's
 * strings, not the owner's data). The load re-reads sense.bin from the app's own assets exactly as RoshanKhataApp does, so
 * it is timed cold.
 *
 * THE FUTURE MODEL'S HOOK: there is no e5 model, tokenizer or ONNX runtime in the app today (2 Dec 2026). When one ships,
 * an engine reading it (opened by file path or memory map, never into a Java array) implements PhoneBudgetRun.Engine
 * beside this one, with useThreads (the one-thread pass), parity (the 20 sentences' tokenizer ids against the bundled PC
 * reference) and fallback (this rules engine), and the screen runs both. [modelFiles] already says whether its files are in
 * the APK, so a baseline is never read as the model's figures.
 */
class CurrentEngine(private val app: Context) : PhoneBudgetRun.Engine {

    override val label = "current: rules + sense.bin (Hudhud.understand)"

    private val names = PhoneBudgetRun.bookNames().mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = PhoneBudgetRun.goods().mapIndexed { i, n -> Hudhud.Name(100_000L + i, n) }
    private var topics: List<Hudhud.Topic> = emptyList()

    override fun load(): String {
        HudhudSense.useModel(HudhudSenseState.reading(MODEL) { app.assets.open(MODEL).use { it.readBytes() } })
        HudhudSense.warmUp()
        topics = HudhudBook.topics(app)
        return when (HudhudSenseState.check()) {
            HudhudSenseState.Mode.WITH_SENSE -> "with sense"
            HudhudSenseState.Mode.RULES_ONLY -> "RULES ONLY: sense.bin did not load"
            HudhudSenseState.Mode.UNCHECKED -> "unchecked"
        }
    }

    override fun read(s: PhoneBudgetRun.Sentence) {
        Hudhud.understand(listOf(s.text), names, topics, s.language, goods)
    }

    companion object {
        const val MODEL = "hudhud/sense.bin"

        /** How many files of the future e5 model are in the APK's assets (names only, nothing is read): 0 today. */
        fun modelFiles(app: Context): Int = runCatching {
            listOf("", "hudhud", "model", "e5").sumOf { dir ->
                (app.assets.list(dir) ?: emptyArray()).count { n ->
                    val l = n.lowercase()
                    l.endsWith(".onnx") || l.endsWith(".tflite") || l == "tokenizer.json" || l == "sentencepiece.bpe.model" ||
                        (l.contains("e5") && (l.endsWith(".bin") || l.endsWith(".model")))
                }
            }
        }.getOrDefault(0)
    }
}
