package com.innovation313.modeltest

/** Both readings of one sentence. [told] is the model's own call: its state and its time. */
data class Both(val model: Reading, val told: Told, val engine: Reading, val engineMs: Double) {
    val modelMs get() = told.msRead + told.msWrite
}

/**
 * The work itself, with no Android in it (SessionTest runs it with a stand-in model). One caller at a time, on the worker's thread;
 * [stop] may come from any.
 */
class Session(private val model: Model, private val engine: EngineToday, private val prompt: Prompt, private val clock: () -> Long = System::nanoTime) {
    @Volatile private var stopped = false
    var ready = false; private set
    var loadS = 0.0; private set
    var promptS = 0.0; private set
    var promptTokens = 0; private set

    /** Loads the file, reads the shared text once and asks one throw-away question. Null when ready, else what went wrong. */
    fun load(fd: Int, threads: Int, progress: (step: Int, part: Float) -> Unit): Told? {
        begin()
        ready = false
        model.close()
        val t0 = clock()
        val opened = model.open(fd) { progress(0, it) }
        loadS = (clock() - t0) / 1e9
        if (!opened.ok) return failed(opened)
        val t1 = clock()
        val primed = model.prime(prompt.shared, prompt.grammar, threads, prompt.maxOut, null) { progress(1, it) }
        promptS = (clock() - t1) / 1e9
        promptTokens = primed.tokensIn
        if (!primed.ok) return failed(primed)
        // The first question also warms the caches; its answer is dropped, as the bake-off does.
        val first = model.ask(prompt.rest("salaam alaikum"), WARM_UP_MS)
        if (!first.ok && first.status != "TOO_LONG") return failed(first)
        ready = true
        return null
    }

    private fun failed(t: Told): Told { model.close(); return t }

    fun ask(sentence: String, limitMs: Long): Both {
        val t0 = clock()
        val e = try { engine.read(Rules.clean(sentence)) } catch (x: Exception) { Reading(null, Rules.UNSUPPORTED, "NONE", valid = false, note = "error:" + x.javaClass.simpleName) }
        val ms = (clock() - t0) / 1e6
        val told = model.ask(prompt.rest(sentence), limitMs)
        val m = if (told.ok) Rules.parse(told.text, prompt.labels.keys)
        else Reading(null, Rules.UNSUPPORTED, "NONE", valid = false, note = told.status.lowercase())
        return Both(m, told, e, ms)
    }

    /** Every sentence in turn. A sentence that was stopped half way is not counted. True when the whole list was read. */
    fun runAll(cases: List<Case>, limitMs: Long, tally: Tally, each: (done: Int) -> Unit): Boolean {
        begin()
        for ((i, c) in cases.withIndex()) {
            if (stopped) return false
            val p = ask(c.text, limitMs)
            if (stopped || p.told.status == "STOPPED") return false
            if (p.told.status == "TIMEOUT") tally.timeouts++
            if (p.told.status == "FAILED") tally.failures++
            tally.add(c, p.model, p.modelMs, p.engine, p.engineMs)
            each(i + 1)
        }
        return true
    }

    fun describe(): String = model.describe()

    fun begin() { stopped = false; model.clearStop() }

    fun stop() { stopped = true; model.stop() }

    fun close() { ready = false; model.close() }

    private companion object { const val WARM_UP_MS = 120_000L }
}
