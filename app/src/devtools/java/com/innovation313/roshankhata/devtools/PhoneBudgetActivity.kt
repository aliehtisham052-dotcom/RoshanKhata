package com.innovation313.roshankhata.devtools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.res.Configuration
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.StrictMode
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.innovation313.roshankhata.BaseActivity
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.PhoneBudgetRun
import java.io.File
import java.lang.ref.WeakReference
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * The one-tap phone test pack (docs/phone-pack-02dec2026.md; spec docs/phone-budget-all-meanings.md s.4-5).
 *
 * ONLY in the dev APK (the owner's kmp-test/latest "Roshan Khata TEST") and the debug APK: this file lives in the
 * app/src/devtools source set, which app/build.gradle.kts adds to those two build types and never to release, so the Play
 * bundle has neither this screen nor its manifest entry (scripts/check_phone_pack.py holds the wiring; aab.yml looks in the
 * bundle itself). The way in is About's seven taps on the version line (BuildConfig.DEV_TOOLS).
 *
 * What it does: the first screen says, in Roman Urdu and English, that the test uses only invented sentences built into the
 * app, reads none of the owner's files or data and sends nothing out. "Start test" runs [PhoneBudgetRun] on a background
 * thread with [PhoneProbe] and [CurrentEngine]; the main thread only draws, beats a heartbeat (the longest gap is reported)
 * and runs under a StrictMode thread policy for the run. The result is a text block on screen, a "Copy text" button
 * (nothing is sent by itself) and one small file in the app's private cache holding the same block: numbers and the device
 * line only. No sentence is shown, logged or saved.
 */
class PhoneBudgetActivity : BaseActivity() {

    private lateinit var status: TextView
    private lateinit var output: TextView
    private lateinit var start: Button
    private lateinit var copy: Button
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTitle(R.string.phone_pack_title)
        val pad = dp(16)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        column.addView(label(getString(R.string.phone_pack_title), 20f, bold = true))
        // The privacy promise in Roman Urdu and in English, whatever language the app is in.
        column.addView(label(inLocale("ur-Latn", R.string.phone_pack_privacy), 16f).apply { setPadding(0, dp(12), 0, 0) })
        column.addView(label(inLocale("en", R.string.phone_pack_privacy), 16f).apply { setPadding(0, dp(8), 0, 0) })
        start = Button(this).apply {
            text = getString(R.string.phone_pack_start)
            isAllCaps = false
            setOnClickListener { startRun() }
        }
        column.addView(start, wide())
        status = label("", 15f).apply { setPadding(0, dp(8), 0, 0) }
        column.addView(status)
        output = label("", 13f).apply {
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(0, dp(12), 0, 0)
        }
        column.addView(output)
        copy = Button(this).apply {
            text = getString(R.string.phone_pack_copy)
            isAllCaps = false
            setOnClickListener { copyText() }
        }
        column.addView(copy, wide())
        setContentView(ScrollView(this).apply { addView(column) })
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)
        shown = WeakReference(this)
        show()
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    /** Draws what the process holds: the run in progress, or the last block (a turned screen keeps it). */
    private fun show() {
        val report = lastReport
        output.text = report ?: ""
        copy.isEnabled = report != null
        start.isEnabled = !running
        status.text = when {
            running -> getString(R.string.phone_pack_running) + "  " + step
            report != null -> getString(R.string.phone_pack_done)
            else -> ""
        }
    }

    private fun startRun() {
        if (running) return
        running = true
        lastReport = null
        step = ""
        show()
        val app = applicationContext
        val strict = AtomicInteger(0)
        val oldPolicy = StrictMode.getThreadPolicy()
        val counted = strictOn(strict)
        val beat = Heartbeat()
        val probe = PhoneProbe(app, beat, strict, counted) { n, of ->
            main.post { step = "$n/$of"; redraw() }
        }
        Thread({
            val report = try {
                PhoneBudgetRun.report(PhoneBudgetRun(CurrentEngine(app), probe).run(modelFiles = CurrentEngine.modelFiles(app)))
            } catch (e: Throwable) {
                // Only the class name: a message could quote a sentence.
                PhoneBudgetRun.MARK + " FAILED: " + e.javaClass.simpleName
            }
            // The one file: numbers and the device line, in the app's own cache, written off the main thread.
            runCatching { File(app.cacheDir, FILE_NAME).writeText(report + "\n") }
            main.post {
                beat.stop()
                StrictMode.setThreadPolicy(oldPolicy)
                lastReport = report
                running = false
                redraw()
            }
        }, "phone-pack").start()
    }

    /** Disk and slow calls on the main thread are counted while the pack runs (Android 9+); else logged by StrictMode. */
    private fun strictOn(count: AtomicInteger): Boolean {
        val b = StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().detectNetwork().detectCustomSlowCalls()
        val counted = Build.VERSION.SDK_INT >= 28
        if (counted) b.penaltyListener(mainExecutor) { count.incrementAndGet() } else b.penaltyLog()
        StrictMode.setThreadPolicy(b.build())
        return counted
    }

    private fun copyText() {
        val report = lastReport ?: return
        val cm = getSystemService(ClipboardManager::class.java) ?: return
        cm.setPrimaryClip(ClipData.newPlainText(getString(R.string.phone_pack_title), report))
        Toast.makeText(this, R.string.phone_pack_copied, Toast.LENGTH_SHORT).show()
    }

    private fun inLocale(tag: String, id: Int): String {
        val config = Configuration(resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return createConfigurationContext(config).getString(id)
    }

    private fun label(s: String, sp: Float, bold: Boolean = false) = TextView(this).apply {
        text = s
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun wide() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        .apply { topMargin = dp(12) }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    /** A beat on the main thread every [BEAT_MS]; the longest gap between two beats is how long the main thread was held. */
    class Heartbeat : Runnable {
        private val handler = Handler(Looper.getMainLooper())
        @Volatile private var last = 0L
        @Volatile var longest = 0L
            private set
        @Volatile private var on = false

        fun start() {
            last = android.os.SystemClock.uptimeMillis()
            longest = 0
            on = true
            handler.postDelayed(this, BEAT_MS)
        }

        override fun run() {
            if (!on) return
            val now = android.os.SystemClock.uptimeMillis()
            longest = maxOf(longest, now - last)
            last = now
            handler.postDelayed(this, BEAT_MS)
        }

        fun stop() {
            on = false
            handler.removeCallbacks(this)
        }
    }

    companion object {
        /** The cache file; scripts/check_phone_pack.py also looks for this name in the Play bundle (it must be absent). */
        const val FILE_NAME = "phone-budget-run.txt"
        const val BEAT_MS = 16L

        /** One run per process; a turned or reopened screen shows the same run. */
        @Volatile var running = false
        @Volatile var lastReport: String? = null
        @Volatile var step = ""

        /** The screen on show, if any: a run started on a screen that was closed and opened again draws on the new one. */
        @Volatile private var shown: WeakReference<PhoneBudgetActivity>? = null

        private fun redraw() {
            shown?.get()?.takeIf { !it.isDestroyed && !it.isFinishing }?.show()
        }
    }
}
