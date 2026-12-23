package com.innovation313.modeltest

import java.util.Locale
import kotlin.math.ceil

/** Nearest-rank percentile, as the bake-off's; null for nothing. */
fun percentile(values: List<Double>, p: Int): Double? =
    values.sorted().let { v -> if (v.isEmpty()) null else v[maxOf(1, ceil(p / 100.0 * v.size).toInt()) - 1] }

/** What "Run all" has gathered so far. Counts and times only: no sentence, no name and no amount is kept here or leaves the app. */
class Tally {
    class One {
        var n = 0; var right = 0; var wrongSide = 0; var invented = 0; var surelyWrong = 0; var found = 0; var expected = 0; var invalid = 0
        val family = LinkedHashMap<String, IntArray>()
        val script = LinkedHashMap<String, IntArray>()
        val ms = ArrayList<Double>()

        fun add(c: Case, v: Verdict, took: Double) {
            n++
            if (v.right) right++
            if (v.wrongSide) wrongSide++
            if (v.surelyWrong) surelyWrong++
            if (!v.valid) invalid++
            invented += v.invented; found += v.found; expected += v.expected
            for ((map, key) in listOf(family to c.family, script to c.script)) map.getOrPut(key) { IntArray(2) }.let { it[1]++; if (v.right) it[0]++ }
            ms += took
        }
    }

    val model = One()
    val engine = One()
    var onlyModelRight = 0
    var onlyEngineRight = 0
    var timeouts = 0
    var failures = 0

    fun add(c: Case, m: Reading, modelMs: Double, e: Reading, engineMs: Double) {
        val vm = Verdict.of(c, m)
        val ve = Verdict.of(c, e)
        model.add(c, vm, modelMs)
        engine.add(c, ve, engineMs)
        if (vm.right && !ve.right) onlyModelRight++
        if (ve.right && !vm.right) onlyEngineRight++
    }
}

/** The facts about the phone and the file that stand beside the counts. */
data class RunFacts(
    val version: String, val phone: String, val android: String, val ramMb: Long,
    val fileName: String, val fileBytes: Long, val sha256: String, val model: String,
    val threads: Int, val limitS: Int, val loadS: Double, val promptS: Double, val promptTokens: Int,
    val total: Int, val finished: Boolean, val peakMb: Long?, val heatStart: String, val heatWorst: String,
    val batteryStartC: Double?, val batteryWorstC: Double?, val madeOf: String
)

/** The short text he copies, and the numbers proposed for GO (docs/optional-model-safety-release-design-19dec2026.md, section 11). */
object Report {
    const val MAX_P95_S = 8.0
    const val MAX_PEAK_MB = 1200L

    private fun f(v: Double?): String = v?.let { String.format(Locale.US, "%.1f", it) } ?: "-"

    fun text(t: Tally, r: RunFacts): String = buildString {
        fun line(s: String) { append(s).append('\n') }
        fun both(name: String, get: (Tally.One) -> String) = line("$name: model ${get(t.model)} | engine ${get(t.engine)}")
        line("MODEL TEST ${r.version}" + if (r.finished) "" else " (STOPPED EARLY: ${t.model.n} of ${r.total})")
        line("phone: ${r.phone}, Android ${r.android}, RAM ${r.ramMb} MB")
        line("file: ${r.fileName}, ${r.fileBytes} bytes")
        line("sha256: ${r.sha256} (${if (KnownFiles.nameOf(r.sha256) != null) "the published file" else "NOT one of the two published files"})")
        line("model: ${r.model}; threads ${r.threads}; limit ${r.limitS} s")
        line("load ${f(r.loadS)} s; rules read once ${f(r.promptS)} s (${r.promptTokens} tokens)")
        both("right") { "${it.right}/${it.n}" }
        for (k in t.model.family.keys) both("  $k") { o -> o.family[k]!!.let { "${it[0]}/${it[1]}" } }
        for (k in t.model.script.keys) both("  $k") { o -> o.script[k]!!.let { "${it[0]}/${it[1]}" } }
        both("wrong money side") { "${it.wrongSide}" }
        both("invented words") { "${it.invented}" }
        both("answered but wrong") { "${it.surelyWrong}" }
        both("names and amounts found") { "${it.found}/${it.expected}" }
        line("only model right ${t.onlyModelRight}, only engine right ${t.onlyEngineRight}")
        line("model: unusable ${t.model.invalid}, out of time ${t.timeouts}, errors ${t.failures}")
        line("time per sentence: median ${f(percentile(t.model.ms, 50)?.div(1000))} s, 95% under ${f(percentile(t.model.ms, 95)?.div(1000))} s, slowest ${f(t.model.ms.maxOrNull()?.div(1000))} s")
        line("engine median ${f(percentile(t.engine.ms, 50))} ms")
        line("peak memory ${r.peakMb?.toString() ?: "-"} MB")
        line("heat: start ${r.heatStart}, worst ${r.heatWorst}; battery ${f(r.batteryStartC)} to ${f(r.batteryWorstC)} C")
        line("PHONE CHECK: ${phoneCheck(t, r)}")
        append("made of: ${r.madeOf}")
    }

    /** Only whether the PHONE copes. Whether the model is good enough is gate G's, on the sealed exam, never this list's. */
    fun phoneCheck(t: Tally, r: RunFacts): String {
        if (!r.finished) return "not finished"
        val p95 = percentile(t.model.ms, 95) ?: return "not finished"
        val why = buildList {
            if (p95 > MAX_P95_S * 1000) add("95% time over ${MAX_P95_S.toInt()} s")
            if (t.timeouts > 0) add("${t.timeouts} out of time")
            if (t.failures > 0) add("${t.failures} errors")
            if (r.peakMb == null) add("memory not read") else if (r.peakMb > MAX_PEAK_MB) add("memory over $MAX_PEAK_MB MB")
            if (r.heatWorst in Heat.TOO_HOT) add("phone too hot")
        }
        return if (why.isEmpty()) "PASS" else "NO (" + why.joinToString(", ") + ")"
    }
}
