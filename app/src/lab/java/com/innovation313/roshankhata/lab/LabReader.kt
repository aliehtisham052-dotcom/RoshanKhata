package com.innovation313.roshankhata.lab

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.innovation313.modeltest.ChatShape
import com.innovation313.modeltest.Json
import com.innovation313.modeltest.KnownFiles
import com.innovation313.modeltest.Model
import com.innovation313.modeltest.ModelNative
import com.innovation313.modeltest.PhoneState
import com.innovation313.modeltest.Prompt
import com.innovation313.modeltest.Reading
import com.innovation313.modeltest.Rules
import com.innovation313.modeltest.Told
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.Alias
import com.innovation313.roshankhata.data.AnswerCard
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.data.HudhudAliasRead
import com.innovation313.roshankhata.data.HudhudBook
import com.innovation313.roshankhata.data.HudhudDialogue
import com.innovation313.roshankhata.data.HudhudLabDoor
import com.innovation313.roshankhata.data.HudhudLabExplain
import com.innovation313.roshankhata.data.HudhudLabJoin
import com.innovation313.roshankhata.data.LabMode
import com.innovation313.roshankhata.ui.Format
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

/**
 * The second reader of Khata Lab (w23/wp22_LAB.md; ONLY in the lab build). It keeps the one model file the owner picked, loads it when
 * the assistant's sheet opens and lets go of it when the app is left. Every call into the model is made on [worker], one at a time;
 * [read] waits for it on the sheet's own background thread, never on the screen's. Nothing here writes to the book: what comes out is a
 * question ([Hudhud.Ask]) that the app's own answer layer and its permission doors answer.
 */
object LabReader {

    /** What the line under the answer and the lab's page say of the model now. */
    class State(val text: String, val ready: Boolean = false, val asking: Boolean = false)

    /** One question as both readers took it: for the line, the list and the "show the other's answer" tap. */
    class Turn(
        val heard: String, val today: String, val model: String, val seconds: Double?, val why: HudhudLabJoin.Why, val other: Hudhud.Ask?,
        /** Which model read it ("Qwen 2B"), so that two of them can be told apart in the line and in the list. */
        val by: String
    )

    /** A model file the owner has picked: [uri] and what is known of it. The one in use stands first in the list. */
    class Kept(val uri: String, val name: String, val bytes: Long, val sha: String) {
        val known: KnownFiles.Known get() = KnownFiles.orBySize(sha, bytes, name)
        fun line() = listOf(uri, name.replace('\t', ' ').replace('\n', ' '), bytes.toString(), sha).joinToString("\t")
    }

    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "lab-model") }
    private val main = Handler(Looper.getMainLooper())
    private var model: Model? = null
    private var prompt: Prompt? = null
    @Volatile private var shape: ChatShape? = null
    @Volatile private var guard: HudhudLabExplain? = null
    /** The names of the book as the last question saw them: only for the guard over the model's words, and gone with the sheet. */
    @Volatile private var people: List<Hudhud.Name> = emptyList()
    @Volatile private var things: List<String> = emptyList()
    @Volatile private var ready = false
    @Volatile private var asking = false
    @Volatile private var stopLoading = false
    /** Loadings asked for and not over yet. */
    private val pending = java.util.concurrent.atomic.AtomicInteger()
    private val loading get() = pending.get() > 0
    @Volatile private var about = ""
    /** The sheet is open: the model is wanted. */
    @Volatile private var wanted = false
    private var installed = false
    private var visible = 0

    @Volatile var state: State = State("")
        private set
    @Volatile var last: Turn? = null
        private set
    /** Told on the main thread whenever [state] changes. */
    var listener: (() -> Unit)? = null
    /** The lab page's own listener, so that the sheet's under it is kept. */
    var pageListener: (() -> Unit)? = null

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("lab", Context.MODE_PRIVATE)

    // ---------- the owner's switches ----------

    fun mode(c: Context): LabMode = runCatching { LabMode.valueOf(prefs(c).getString("mode", null) ?: "BOTH") }.getOrDefault(LabMode.BOTH)
    fun nextMode(c: Context): LabMode = LabMode.values().let { it[(mode(c).ordinal + 1) % it.size] }.also { prefs(c).edit().putString("mode", it.name).apply() }
    fun threads(c: Context): Int = prefs(c).getInt("threads", minOf(4, Runtime.getRuntime().availableProcessors()))
    /** Takes effect at the next loading. */
    fun nextThreads(c: Context): Int {
        val all = listOf(2, 4, 6, 8).filter { it <= maxOf(2, Runtime.getRuntime().availableProcessors()) }
        val n = all[(all.indexOf(threads(c)) + 1).mod(all.size)]
        prefs(c).edit().putInt("threads", n).apply()
        reload(c)
        return n
    }
    /** Each model has its own limit: a bigger one is given longer, and the page says so. */
    fun limitS(c: Context): Int = files(c).firstOrNull()?.let { prefs(c).getInt("limit-${it.sha}", it.known.limits.first()) } ?: 12
    fun nextLimit(c: Context) {
        val f = files(c).firstOrNull() ?: return
        val all = f.known.limits
        prefs(c).edit().putInt("limit-${f.sha}", all[(all.indexOf(limitS(c)) + 1).mod(all.size)]).apply()
    }

    /** The files picked so far, the one in use first. */
    fun files(c: Context): List<Kept> = prefs(c).getString("files", null).orEmpty().lines().map { it.split('\t') }
        .filter { it.size == 4 }.map { Kept(it[0], it[1], it[2].toLongOrNull() ?: 0, it[3]) }
    private fun keep(c: Context, all: List<Kept>) { prefs(c).edit().putString("files", all.joinToString("\n") { it.line() }).commit() }
    fun hasFile(c: Context): Boolean = files(c).isNotEmpty() || prefs(c).getString("new", null) != null

    /** Another of the files picked before is to be used. */
    fun use(c: Context, sha: String) {
        val all = files(c)
        val f = all.firstOrNull { it.sha == sha } ?: return
        keep(c, listOf(f) + all.filter { it.sha != sha })
        prefs(c).edit().remove("doing").apply()
        reload(c)
    }
    /** True once: the lab's page opens by itself the first time, to ask for the file. */
    fun firstTime(c: Context): Boolean = !hasFile(c) && !prefs(c).getBoolean("told", false).also { if (!it) prefs(c).edit().putBoolean("told", true).apply() }

    fun take(c: Context, uri: Uri) {
        prefs(c).edit().putString("new", uri.toString()).remove("doing").apply()
        reload(c)
    }

    // ---------- loading, and letting go ----------

    private fun say(text: String) {
        state = State(text, ready, asking)
        main.post { listener?.invoke(); pageListener?.invoke() }
    }

    /** The sheet is open (or the lab's page asks): load, unless it is loaded or being loaded. */
    fun wake(c: Context) {
        val app = c.applicationContext
        install(app)
        wanted = true
        if (!ready && !loading) begin(app)
    }

    fun sleepSoon() { wanted = false; people = emptyList(); things = emptyList() }

    fun reload(c: Context) {
        val app = c.applicationContext
        install(app)
        stopLoading = true
        model?.stop()
        begin(app)
    }

    private fun begin(app: Context) {
        pending.incrementAndGet()
        worker.execute {
            stopLoading = false
            try { load(app) } catch (e: Throwable) {
                free()
                say(app.getString(R.string.lab_e_load, e.javaClass.simpleName + ": " + (e.message ?: "")))
            } finally { pending.decrementAndGet() }
        }
    }

    private fun free() { ready = false; model?.close() }

    private fun load(app: Context) {
        free()
        val p = prefs(app)
        val new = p.getString("new", null)
        val used = files(app).firstOrNull()
        val uri = Uri.parse(new ?: used?.uri ?: return say(app.getString(R.string.lab_s_none)))
        // A phone that ended the app in the middle last time is not sent there again by itself.
        p.getString("doing", null)?.let { p.edit().remove("doing").commit(); return say(app.getString(R.string.lab_e_died, it)) }
        val f = runCatching { app.contentResolver.openFileDescriptor(uri, "r") }.getOrNull() ?: return say(app.getString(R.string.lab_e_file))
        f.use { file ->
            val size = file.statSize
            if (size <= 0) return say(app.getString(R.string.lab_e_file))
            val one = if (new == null && used != null && used.bytes == size) used else {
                val sha = fingerprint(app, file, size) ?: return say(app.getString(if (stopLoading) R.string.lab_s_away else R.string.lab_e_gguf))
                Kept(uri.toString(), nameOf(app, uri), size, sha).also { k ->
                    keep(app, listOf(k) + files(app).filter { it.sha != sha && it.uri != k.uri })
                    p.edit().remove("new").commit()
                }
            }
            PhoneState(app).tooSmallFor(size, one.known.workingMb)?.let { (free, need) -> return say(app.getString(R.string.lab_e_memory, free, need)) }
            val m = model ?: ModelNative(app.applicationInfo.nativeLibraryDir).also { model = it }
            m.clearStop()
            if (stopLoading) return say(app.getString(R.string.lab_s_away))
            p.edit().putString("doing", one.known.title).commit()
            try {
                var told = m.open(file.fd, percent(app, R.string.lab_s_load))
                if (told.ok) {
                    // How the talk is written is the model's own affair: its file says it.
                    val shape = ChatShape.of(m.template())
                    if (shape == null) { free(); return say(app.getString(R.string.lab_e_shape)) }
                    val text = read(app, shape)
                    told = m.prime(text.shared, text.grammar, threads(app), text.maxOut, kept(app, one.sha, text).path, percent(app, R.string.lab_s_prompt))
                    if (told.ok) { prompt = text; this.shape = shape }
                }
                if (!told.ok) {
                    free()
                    return say(if (told.status == "STOPPED") app.getString(R.string.lab_s_away) else app.getString(R.string.lab_e_load, told.error.ifEmpty { told.status }))
                }
            } finally { p.edit().remove("doing").commit() }
            about = one.known.title
            ready = true
            say(readyText(app))
        }
    }

    private fun readyText(app: Context): String = app.getString(R.string.lab_s_ready, about) +
        if (files(app).firstOrNull()?.known?.big == true) " " + app.getString(R.string.lab_s_slow, limitS(app)) else ""

    private fun percent(app: Context, words: Int): (Float) -> Unit {
        var shown = -1
        return { part -> val n = (part * 100).toInt().coerceIn(0, 100); if (n != shown) { shown = n; say(app.getString(words, n)) } }
    }

    /** The shared text as this very model read it, in the app's cache: one file for each picked model, any other is deleted. */
    private fun kept(app: Context, sha: String, text: Prompt): File {
        val dir = File(app.cacheDir, "lab").apply { mkdirs() }
        val mark = MessageDigest.getInstance("SHA-256").digest((text.shared + text.grammar + text.maxOut).toByteArray()).joinToString("") { "%02x".format(it) }
        val f = File(dir, "${sha.take(16)}-${mark.take(16)}.kept")
        val mine = files(app).map { it.sha.take(16) }
        dir.listFiles()?.forEach { if (it.name != f.name && (it.name.take(16) !in mine || it.name.startsWith(sha.take(16)))) it.delete() }
        return f
    }

    private fun fingerprint(app: Context, file: ParcelFileDescriptor, size: Long): String? {
        val md = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(1 shl 20)
        val tell = percent(app, R.string.lab_s_hash)
        var done = 0L
        // Not closed: that would close the descriptor the model is loaded from next.
        val input = FileInputStream(file.fileDescriptor)
        while (true) {
            if (stopLoading) return null
            val n = input.read(buffer)
            if (n < 0) break
            if (done == 0L && (n < 4 || String(buffer, 0, 4, Charsets.US_ASCII) != "GGUF")) return null
            md.update(buffer, 0, n)
            done += n
            tell(done.toFloat() / size)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun nameOf(app: Context, uri: Uri): String = runCatching {
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull() ?: "?"

    private fun read(app: Context, shape: ChatShape): Prompt {
        fun asset(name: String) = app.assets.open("lab/$name").use { it.readBytes().toString(Charsets.UTF_8) }
        val talk = asset("messages.jsonl").lines().filter { it.isNotBlank() }.map { l -> (Json.read(l) as List<*>).let { it[0] as String to it[1] as String } }
        return shape.prompt(talk, asset("grammar.gbnf"),
            asset("labels.tsv").lines().filter { '\t' in it }.associate { it.substringBefore('\t') to it.substringAfter('\t') }, asset("max_tokens.txt").trim().toInt())
    }

    /** Let go of the memory when the last screen of the app goes; taken up again when it comes back with the sheet still open. */
    private fun install(app: Context) {
        if (installed) return
        installed = true
        visible = 1
        (app as Application).registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: Activity) { if (visible++ == 0 && wanted && !ready && !loading && hasFile(a)) begin(app) }
            override fun onActivityStopped(a: Activity) {
                visible = maxOf(0, visible - 1)
                if (visible > 0 || a.isChangingConfigurations) return
                stopLoading = true
                model?.stop()
                worker.execute { free(); if (hasFile(app)) say(app.getString(R.string.lab_s_away)) }
            }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }

    // ---------- one question ----------

    /** Ends the question being thought about (a new one was asked, the sheet closed, the owner's tap); never a loading. */
    @JvmStatic fun stop() { if (asking) model?.stop() }

    /**
     * The hook in the sheet's question() (tools/patch_sheet.py): today's reader first, as always; then the model, and the joining rule.
     * Called on Dispatchers.Default. Whatever goes wrong here, today's own reading is the answer.
     */
    fun read(
        c: Context, candidates: List<String>, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?,
        goods: List<Hudhud.Name>, staff: List<Hudhud.Name>, s: HudhudDialogue.State, aliases: List<Alias>
    ): HudhudAliasRead.Result {
        val mine = HudhudAliasRead.read(candidates, names, topics, language, goods, staff, s, aliases)
        val app = c.applicationContext
        people = names
        things = goods.map { it.name } + staff.map { it.name }
        return try { both(app, mine, names, topics, language, goods, s) } catch (e: InterruptedException) { throw e } catch (e: Exception) {
            last = Turn(mine.heard, label(app, mine.ask), e.javaClass.simpleName, null, HudhudLabJoin.Why.TODAY, null, name(app))
            mine
        }
    }

    private fun both(
        app: Context, mine: HudhudAliasRead.Result, names: List<Hudhud.Name>, topics: List<Hudhud.Topic>, language: String?,
        goods: List<Hudhud.Name>, s: HudhudDialogue.State
    ): HudhudAliasRead.Result {
        val mode = mode(app)
        val today = label(app, mine.ask)
        val text = prompt
        if (mode == LabMode.TODAY || !ready || text == null) {
            last = Turn(mine.heard, today, app.getString(R.string.lab_not_asked), null, HudhudLabJoin.Why.TODAY, null, name(app))
            return mine
        }
        val sentence = mine.heard
        // A short sentence inside a talk may lean on the question before it: its meaning and the one man, nothing of the book else.
        val before = if (Rules.clean(sentence).split(' ').size <= FOLLOW_UP_WORDS) HudhudLabDoor.before(s, names) else null
        val told = ask(app, if (before == null) text.rest(sentence) else text.rest(sentence, before.first, before.second))
        val r: Reading? = if (told.ok) Rules.parse(told.text, text.labels.keys) else null
        val said = r?.takeIf { it.valid }?.let { said(it, sentence, before?.second) }
        val asked = said?.let { HudhudLabDoor.ask(it, sentence, names, topics, language, goods, s) }
        val j = HudhudLabJoin.join(mode, mine.ask, said, asked, names)
        last = Turn(sentence, today, words(app, told, r, said, asked), (told.msRead + told.msWrite) / 1000, j.why, j.other, name(app))
        return if (j.ask == mine.ask) mine else HudhudAliasRead.Result(mine.heard, j.ask)
    }

    /** The name of the model in use, for the line and the list. */
    private fun name(app: Context): String = about.ifEmpty { files(app).firstOrNull()?.known?.title ?: app.getString(R.string.lab_model) }

    private fun ask(app: Context, rest: String): Told = run(app) { m, limit -> m.ask(rest, limit) }

    private fun run(app: Context, work: (Model, Long) -> Told): Told {
        val m = model ?: return Told("FAILED", 0, 0, 0.0, 0.0, "", "")
        val limit = limitS(app) * 1000L
        asking = true
        say(app.getString(R.string.lab_thinking))
        var job: Future<Told>? = null
        try {
            job = worker.submit(Callable {
                if (!ready) return@Callable Told("STOPPED", 0, 0, 0.0, 0.0, "", "")
                m.clearStop()
                prefs(app).edit().putString("doing", "sochna").commit()
                try { work(m, limit) } finally { prefs(app).edit().remove("doing").commit() }
            })
            // The native code keeps the limit itself; a little more is a backstop, and today's reader answers then.
            return job.get(limit + 3000, TimeUnit.MILLISECONDS)
        } catch (e: java.util.concurrent.TimeoutException) {
            m.stop()
            return Told("TIMEOUT", 0, 0, 0.0, limit.toDouble(), "", "")
        } catch (e: java.util.concurrent.ExecutionException) {
            return Told("FAILED", 0, 0, 0.0, 0.0, e.cause?.javaClass?.simpleName.orEmpty(), "")
        } finally {
            asking = false
            say(if (ready) readyText(app) else app.getString(R.string.lab_s_away))
        }
    }

    /** The model's reading as the door takes it: only words that stand in the sentence (or the one name it was told). */
    private fun said(r: Reading, sentence: String, talkMan: String?) = HudhudLabDoor.Said(
        r.meaning, r.action == Rules.ANSWER, r.side, r.copied("party", sentence, talkMan), r.copied("item", sentence),
        r.copied("amount", sentence)?.let(Rules::value), r.confidence != "low")

    private fun label(app: Context, a: Hudhud.Ask): String = HudhudLabDoor.meaning(a)
        ?: if (a == Hudhud.Ask.Unknown) app.getString(R.string.lab_none)
        else if (a is Hudhud.Ask.DidYouMean || a is Hudhud.Ask.NeedName || a is Hudhud.Ask.NeedGoods) app.getString(R.string.lab_asks) else a.javaClass.simpleName

    private fun words(app: Context, told: Told, r: Reading?, said: HudhudLabDoor.Said?, asked: Hudhud.Ask?): String = when {
        told.status == "TIMEOUT" -> app.getString(R.string.lab_late)
        told.status == "STOPPED" -> app.getString(R.string.lab_stopped)
        r == null || !r.valid || said == null -> app.getString(R.string.lab_bad)
        r.action == Rules.CLARIFY -> app.getString(R.string.lab_asks)
        r.meaning == null -> app.getString(R.string.lab_none)
        asked == null -> app.getString(R.string.lab_refused, r.meaning)
        else -> r.meaning + (said.party?.let { " (" + Format.isolate(it) + ")" } ?: "")
    }

    fun line(c: Context, t: Turn): String =
        c.getString(R.string.lab_line, t.today, t.model, t.seconds?.let { String.format(Locale.US, "%.1f", it) } ?: "-", t.by)

    /** Whether the model may be asked for its own words about [a]: a card with a result on it, not a question, a faith matter or a form. */
    fun mayExplain(a: HudhudBook.Answer, ask: Hudhud.Ask?): Boolean =
        ready && !a.reverent && !a.choice && a.options.isEmpty() && (a.figure != null || a.rows.isNotEmpty()) && people.isNotEmpty() &&
            ask !is Hudhud.Ask.Entry && ask !is Hudhud.Ask.Entries

    /**
     * The model's own words about the engine's card, or null when it has none or the guard refuses them ([HudhudLabExplain]): then nothing
     * of them is kept or shown. The card itself is never touched. On a background thread.
     */
    fun explain(c: Context, a: HudhudBook.Answer, ask: Hudhud.Ask?): String? {
        val app = c.applicationContext
        val form = shape ?: return null
        val book = people
        val about = ask?.let { HudhudLabDoor.people(it) }.orEmpty().mapNotNull { id -> book.firstOrNull { it.id == id }?.name }
        val card = HudhudLabExplain.Card(listOfNotNull(a.label, a.figure) + a.lines, a.rows.take(ROWS).map { HudhudLabExplain.Row(it.name, listOfNotNull(it.figure, it.sub)) }, about)
        val lines = (about + card.head + card.rows.map { r -> (listOf(r.name) + r.words).joinToString(", ") }).distinct().filter { it.isNotBlank() }
        val prompt = form.single(EXPLAIN.replace("LANGUAGE", language(c)), lines.joinToString("\n") { Rules.clean(it) })
        val told = run(app) { m, limit -> m.tell(prompt, EXPLAIN_GRAMMAR, EXPLAIN_TOKENS, limit) }
        // Cut off by its own length it may still hold a whole sentence; late or stopped, it is nothing.
        val text = HudhudLabExplain.whole(told.text, !told.ok).takeIf { told.ok || told.status == "TOO_LONG" } ?: return null
        val judge = guard ?: HudhudLabExplain(app.assets.open("lab/words.txt").use { it.readBytes().toString(Charsets.UTF_8) }.lines()).also { guard = it }
        return text.takeIf { judge.problem(it, card, book.map { n -> n.name } + things) == null }
    }

    private fun language(c: Context): String = c.resources.configuration.locales[0].let { l ->
        when { l.language == "ur" && l.script == "Latn" -> "Roman Urdu"; l.language == "ur" -> "Urdu"; l.language == "hi" -> "Hindi"; else -> "English" }
    }

    /** The hook in the sheet's answer(): the one question the app has no card for, "which of the two sums?" ([HudhudLabJoin.sums]). */
    fun card(c: Context, ask: Hudhud.Ask, card: AnswerCard): AnswerCard {
        val two = HudhudLabJoin.sums(ask) ?: return card
        if (com.innovation313.roshankhata.data.ViewerMode.isOn(c)) return card
        return AnswerCard(AnswerCard.Mood.CALM, label = c.getString(R.string.lab_which_sum), options = two, optionLabels = two.associate { (it as Hudhud.Ask) to Format.moneyLtr(it.amount) })
    }

    private const val FOLLOW_UP_WORDS = 6
    private const val ROWS = 5
    private const val EXPLAIN_TOKENS = 90
    private const val EXPLAIN = "You say one result of a shop's ledger app again to the shopkeeper, in one or two short sentences in LANGUAGE. " +
        "Use only what stands in the result. Copy every name, number and date exactly as written, numbers in digits, never in words. " +
        "Who has to give or to take: only in the result's own words, or leave it out. Add nothing."
    private const val EXPLAIN_GRAMMAR = "root ::= [^\\x00-\\x1f{}<>|]{8,240}"
}
