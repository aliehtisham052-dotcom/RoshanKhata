package com.innovation313.modeltest

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.Executors

/**
 * The one screen: pick a file, ask one sentence, run the whole invented list, copy the counts. Everything but drawing is done on
 * [worker], one job at a time; Stop works from the screen at any moment. The sentences typed here are never stored.
 */
class MainActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("model_test", MODE_PRIVATE) }
    private val phone by lazy { PhoneState(applicationContext) }

    // Touched on the worker's thread only, except session's stop().
    @Volatile private var session: Session? = null
    @Volatile private var stopAsked = false
    private var facts: FileFacts? = null
    private lateinit var cases: List<Case>

    private var busy = false
    private var stopWhenLeft = false
    private var threads = minOf(4, Runtime.getRuntime().availableProcessors())
    private var limitS = LIMITS.first()
    private var report = ""

    private lateinit var status: TextView
    private lateinit var bar: ProgressBar
    private lateinit var fileText: TextView
    private lateinit var choose: Button
    private lateinit var again: Button
    private lateinit var threadsButton: Button
    private lateinit var limitButton: Button
    private lateinit var typed: EditText
    private lateinit var ask: Button
    private lateinit var list: Button
    private lateinit var byModel: TextView
    private lateinit var byEngine: TextView
    private lateinit var runAll: Button
    private lateinit var stop: Button
    private lateinit var reportText: TextView
    private lateinit var copy: Button

    private class FileFacts(val name: String, val bytes: Long, val sha256: String, val threads: Int)

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        draw()
        say(getString(R.string.s_start))
        worker.execute {
            cases = Case.list(asset("cases.tsv"))
            val died = prefs.getString(DOING, null)
            // How far the last file got: said once, so a phone that is out of memory is told apart from a bad file.
            if (died != null) prefs.edit().remove(DOING).commit()
            main.post {
                runAll.text = getString(R.string.run_all, cases.size)
                if (died != null) say(getString(R.string.e_died, died))
                buttons()
            }
        }
    }

    // ---------- the screen ----------

    private fun draw() {
        val pad = (16 * resources.displayMetrics.density).toInt()
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }
        fun <V : View> V.put(): V = also { column.addView(it, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = pad / 2 }) }
        fun words(text: CharSequence = "", sp: Float = 16f) = TextView(this).apply { this.text = text; textSize = sp }.put()
        fun button(text: CharSequence, tap: () -> Unit) = Button(this).apply { this.text = text; isAllCaps = false; minHeight = pad * 3; setOnClickListener { tap() } }.put()

        words(getString(R.string.app_name), 24f)
        words(getString(R.string.intro), 14f)
        status = words(sp = 18f).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; visibility = View.GONE }.put()
        stop = button(getString(R.string.stop)) { stopNow() }
        choose = button(getString(R.string.choose)) { pick() }
        again = button("") { lastUri()?.let { load(it) } }
        fileText = words(sp = 13f).apply { setTextIsSelectable(true) }
        threadsButton = button("") { threads = THREADS[(THREADS.indexOf(threads) + 1).mod(THREADS.size)]; buttons() }
        limitButton = button("") { limitS = LIMITS[(LIMITS.indexOf(limitS) + 1) % LIMITS.size]; buttons() }
        typed = EditText(this).apply { hint = getString(R.string.hint); maxLines = 4; textDirection = View.TEXT_DIRECTION_FIRST_STRONG }.put()
        ask = button(getString(R.string.ask)) { askOne() }
        list = button(getString(R.string.ready_list)) { choices() }
        byModel = words()
        byEngine = words()
        runAll = button("") { everything() }
        reportText = words(sp = 13f).apply { setTextIsSelectable(true); textDirection = View.TEXT_DIRECTION_LTR }
        copy = button(getString(R.string.copy)) {
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("report", report))
            Toast.makeText(this, R.string.copied, Toast.LENGTH_LONG).show()
        }
        words(getString(R.string.licences), 12f)
        val scroll = ScrollView(this).apply { addView(column); isFillViewport = true }
        // From Android 15 the screen is drawn behind the bars and the keyboard: keep the words clear of them.
        scroll.setOnApplyWindowInsetsListener { v, i ->
            if (Build.VERSION.SDK_INT >= 30) {
                val s = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(s.left, s.top, s.right, s.bottom)
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(i.systemWindowInsetLeft, i.systemWindowInsetTop, i.systemWindowInsetRight, i.systemWindowInsetBottom)
            }
            i
        }
        setContentView(scroll)
        if (Build.VERSION.SDK_INT >= 30) {
            // Dark signs on a light bar by day, light ones by night.
            val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            window.insetsController?.setSystemBarsAppearance(if (night) 0 else light, light)
        }
        buttons()
    }

    private fun buttons() {
        val open = session?.ready == true
        val last = prefs.getString(LAST_NAME, null)
        choose.isEnabled = !busy
        again.visibility = if (last != null && !open) View.VISIBLE else View.GONE
        again.text = getString(R.string.again, last ?: "")
        again.isEnabled = !busy
        threadsButton.text = getString(R.string.threads, threads)
        limitButton.text = getString(R.string.limit, limitS)
        // The number of threads is fixed when the model is loaded.
        threadsButton.isEnabled = !busy && !open
        limitButton.isEnabled = !busy
        ask.isEnabled = open && !busy
        list.isEnabled = !busy
        runAll.isEnabled = open && !busy
        stop.visibility = if (busy) View.VISIBLE else View.GONE
        copy.visibility = if (report.isNotEmpty() && !busy) View.VISIBLE else View.GONE
        reportText.text = report
        if (!busy) bar.visibility = View.GONE
        // A sleeping screen slows the processor and would spoil the times.
        if (busy) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun say(text: String) { status.text = text }

    private fun show(id: Int, part: Float) {
        val p = (part * 100).toInt().coerceIn(0, 100)
        main.post { if (busy) { say(getString(id, p)); bar.visibility = View.VISIBLE; bar.progress = p } }
    }

    // ---------- jobs ----------

    /** One job on the worker. [step] is written down first, so that a phone that ends the app in the middle can be told of it next time. */
    private fun job(step: String, leaveStops: Boolean, work: () -> String) {
        if (busy) return
        busy = true
        stopWhenLeft = leaveStops
        stopAsked = false
        buttons()
        worker.execute {
            prefs.edit().putString(DOING, step).commit()
            val end = try { work() } catch (e: Throwable) { getString(R.string.s_failed, e.javaClass.simpleName + ": " + (e.message ?: "")) }
            prefs.edit().remove(DOING).commit()
            main.post { busy = false; if (!isDestroyed) { say(end); buttons() } }
        }
    }

    private fun stopNow() { stopAsked = true; session?.stop() }

    private fun pick() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        try { startActivityForResult(i, PICK) } catch (_: android.content.ActivityNotFoundException) { say(getString(R.string.e_no_file)) }
    }

    @Deprecated("The framework's own Activity has no other way; no library is added for one picker.")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        val uri = data?.data ?: return
        if (request != PICK || result != RESULT_OK) return
        // Some file apps give only this one opening; then the file is picked again next time.
        runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        load(uri)
    }

    private fun lastUri(): Uri? = prefs.getString(LAST_URI, null)?.let(Uri::parse)

    private fun load(uri: Uri) = job("load", leaveStops = false) {
        val at = threads
        session?.close()
        facts = null
        val pfd: ParcelFileDescriptor = runCatching { contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
            ?: return@job getString(R.string.e_no_file)
        pfd.use { file ->
            val name = nameOf(uri)
            val bytes = file.statSize
            if (bytes <= 0) return@job getString(R.string.e_no_file)
            val sha = fingerprint(file, bytes) ?: return@job getString(if (stopAsked) R.string.s_stopped else R.string.e_not_gguf)
            val f = FileFacts(name, bytes, sha, at)
            val known = KnownFiles.nameOf(sha)
            main.post {
                fileText.text = getString(R.string.file_facts, name, bytes, bytes / 1e6, sha) + "\n" +
                    if (known != null) getString(R.string.file_known, known) else getString(R.string.file_other)
            }
            phone.tooSmallFor(bytes)?.let { (free, need) -> return@job getString(R.string.e_memory, free, need) }
            val s = session ?: Session(ModelNative(applicationInfo.nativeLibraryDir),
                EngineToday(assets.open("sense.bin").use { it.readBytes() }, asset("pages.tsv"), asset("book.tsv")), prompt()).also { session = it }
            if (stopAsked) return@job getString(R.string.s_stopped)
            val wrong = s.load(file.fd, at) { step, part -> show(if (step == 0) R.string.s_load else R.string.s_prompt, part) }
            if (wrong != null) return@job if (wrong.status == "STOPPED") getString(R.string.s_stopped) else getString(R.string.s_failed, wrong.error.ifEmpty { wrong.status })
            facts = f
            prefs.edit().putString(LAST_URI, uri.toString()).putString(LAST_NAME, name).commit()
            getString(R.string.s_ready, s.loadS, s.promptS)
        }
    }

    /** The file's SHA-256, or null when it is not a model file or Stop was pressed. */
    private fun fingerprint(file: ParcelFileDescriptor, size: Long): String? {
        val md = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(1 shl 20)
        var done = 0L
        var shown = -1
        // Not closed: closing it would close the descriptor the model is loaded from next.
        val input = FileInputStream(file.fileDescriptor)
        while (true) {
            if (stopAsked) return null
            val n = input.read(buffer)
            if (n < 0) break
            if (done == 0L && (n < 4 || String(buffer, 0, 4, Charsets.US_ASCII) != "GGUF")) return null
            md.update(buffer, 0, n)
            done += n
            val p = (done * 100 / size).toInt()
            if (p != shown) { shown = p; show(R.string.s_hash, p / 100f) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun nameOf(uri: Uri): String = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull() ?: "?"

    private fun askOne() {
        val sentence = typed.text.toString()
        if (Rules.clean(sentence).isEmpty()) return
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(typed.windowToken, 0)
        say(getString(R.string.s_asking))
        byModel.text = ""
        byEngine.text = ""
        val limit = limitS
        job("ask", leaveStops = true) {
            val s = session ?: return@job getString(R.string.s_start)
            s.begin()
            val p = s.ask(sentence, limit * 1000L)
            val labels = prompt().labels
            main.post {
                byModel.text = words(R.string.by_model, p.model, sentence, String.format(Locale.US, "%.1f s", p.modelMs / 1000), labels)
                byEngine.text = words(R.string.by_engine, p.engine, null, String.format(Locale.US, "%.1f ms", p.engineMs), labels)
            }
            getString(if (p.told.status == "STOPPED") R.string.s_stopped else R.string.s_done_one)
        }
    }

    /** A reading in words. With [sentence], a name or amount that does not stand in it is hidden: the model shows nothing of its own. */
    private fun words(title: Int, r: Reading, sentence: String?, time: String, labels: Map<String, String>): String = buildString {
        append(getString(title)).append(if (r.note == "guess") " " + getString(R.string.r_guess) else "").append('\n')
        if (!r.valid) append(getString(R.string.r_bad, r.note)).append('\n')
        else {
            append(getString(R.string.r_meaning, r.meaning?.let { m -> m + (labels[m]?.let { " ($it)" } ?: "") } ?: getString(R.string.r_none))).append('\n')
            append(getString(when (r.action) { Rules.ANSWER -> R.string.r_answer; Rules.CLARIFY -> R.string.r_clarify; else -> R.string.r_unsupported })).append('\n')
            when (r.side) { "IN" -> append(getString(R.string.r_in)).append('\n'); "OUT" -> append(getString(R.string.r_out)).append('\n') }
            for (s in r.slots) {
                append(if (sentence == null || Rules.inSentence(s.text, sentence)) getString(R.string.r_word, s.role, s.text) else getString(R.string.r_hidden, s.role)).append('\n')
            }
        }
        append(getString(R.string.r_time, time)).append('\n')
    }

    private fun choices() {
        val all = cases.map { it.text }.toTypedArray()
        AlertDialog.Builder(this).setTitle(R.string.ready_list).setItems(all) { _, i -> typed.setText(all[i]) }.show()
    }

    private fun everything() {
        report = ""
        val limit = limitS
        job("run all", leaveStops = true) {
            val s = session ?: return@job getString(R.string.s_start)
            val f = facts ?: return@job getString(R.string.s_start)
            val tally = Tally()
            val heat0 = phone.heat
            val battery0 = phone.batteryC
            var worst = heat0
            var hottest = battery0
            main.post { say(getString(R.string.s_running, 0, cases.size)); bar.visibility = View.VISIBLE; bar.progress = 0 }
            val all = s.runAll(cases, limit * 1000L, tally) { done ->
                phone.heat.let { if (Heat.NAMES.indexOf(it) > Heat.NAMES.indexOf(worst)) worst = it }
                phone.batteryC?.let { if (it > (hottest ?: 0.0)) hottest = it }
                main.post { say(getString(R.string.s_running, done, cases.size)); bar.progress = done * 100 / cases.size }
            }
            val text = Report.text(tally, RunFacts(
                version = packageManager.getPackageInfo(packageName, 0).versionName ?: "?",
                phone = Build.MANUFACTURER + " " + Build.MODEL + " (" + Build.HARDWARE + ")", android = Build.VERSION.RELEASE, ramMb = phone.totalMb,
                fileName = f.name, fileBytes = f.bytes, sha256 = f.sha256, model = s.describe(), threads = f.threads, limitS = limit,
                loadS = s.loadS, promptS = s.promptS, promptTokens = s.promptTokens, total = cases.size, finished = all, peakMb = phone.peakMb,
                heatStart = heat0, heatWorst = worst, batteryStartC = battery0, batteryWorstC = hottest, madeOf = asset("made_of.txt")))
            main.post { report = text }
            getString(if (all) R.string.s_done else R.string.s_stopped)
        }
    }

    // ---------- the app's own files ----------

    private fun asset(name: String): String = assets.open(name).use { it.readBytes().toString(Charsets.UTF_8) }

    private fun prompt() = Prompt(asset("prompt.txt"), asset("prompt_before.txt"), asset("prompt_after.txt"), asset("grammar.gbnf"),
        asset("labels.tsv").lines().filter { '\t' in it }.associate { it.substringBefore('\t') to it.substringAfter('\t') }, asset("max_tokens.txt").trim().toInt())

    /** The model never works for a screen nobody looks at. Loading goes on: it is long, and it ends by itself. */
    override fun onStop() {
        super.onStop()
        if (busy && stopWhenLeft) stopNow()
    }

    override fun onDestroy() {
        stopNow()
        worker.execute { session?.close(); session = null }
        worker.shutdown()
        super.onDestroy()
    }

    private companion object {
        const val PICK = 1
        const val DOING = "doing"
        const val LAST_URI = "last_uri"
        const val LAST_NAME = "last_name"
        val THREADS = listOf(2, 4, 6, 8).filter { it <= maxOf(2, Runtime.getRuntime().availableProcessors()) }
        /** 12 s is the plan's hard limit; 30 s only shows how far off a slow phone is. */
        val LIMITS = listOf(12, 30)
    }
}
