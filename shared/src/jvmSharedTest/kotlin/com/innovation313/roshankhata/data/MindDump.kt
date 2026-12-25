package com.innovation313.roshankhata.data

import java.io.File

/**
 * The trainer's eyes (scripts/experiments/mind): every row's features exactly as the phone makes them ([HudhudUtterance.tokens],
 * [HudhudUtterance.features], [HudhudUtterance.id]), so the learner in Python never writes its own. Not part of the app; run by hand ([MindDumpRunTest], .github/workflows/mind-train.yml).
 * args: train.tsv taught.txt out.txt [rows.tsv out2.txt]... ; with "-" for train.tsv the taught words are read, not made.
 */
object MindDump {
    @JvmStatic fun main(a: Array<String>) {
        fun rows(p: String) = File(p).readLines().map { it.split('\t') }.filter { it.size >= 4 }
        fun ws(s: String) = VoiceQuestion.normalise(s.replace("{NAME}", " qqname ").replace("{ITEM}", " qqitem ")).split(' ').filter { it.isNotEmpty() }
        if (a[0] != "-") {
            val count = HashMap<String, HashSet<String>>()
            for (r in rows(a[0])) for (w in ws(r[3]).toSet()) if (!w.startsWith("qq") && w.none { it.isDigit() }) for (k in HudhudUtterance.wordKeys(w)) count.getOrPut(k) { HashSet() } += r[0]
            // A word is taught when two groups of examples hold it: one stray word of one pattern teaches nothing.
            File(a[1]).writeText(count.filterValues { it.size >= 2 }.keys.map { HudhudUtterance.id(it) }.distinct().sorted().joinToString("\n"))
        }
        val taught = File(a[1]).readLines().map { it.toInt() }.toHashSet()
        val knows = { w: String -> HudhudUtterance.wordKeys(w).any { HudhudUtterance.id(it) in taught } }
        val pairs = if (a[0] != "-") listOf(a[0] to a[2]) + (3 until a.size step 2).map { a[it] to a[it + 1] } else (2 until a.size step 2).map { a[it] to a[it + 1] }
        val random = java.util.Random(313)
        for ((i, pair) in pairs.withIndex()) File(pair.second).printWriter().use { out ->
            for (r in rows(pair.first)) {
                fun line(ts: List<String>, copy: Int) = out.println(r[0] + "\t" + r[1] + "\t" + r[2] + "\t" + copy + "\t" + HudhudUtterance.features(ts).entries.joinToString(" ") { "${HudhudUtterance.id(it.key)}:${it.value}" })
                val ts = HudhudUtterance.tokens(r[3], knows)
                line(ts, 0)
                // A second copy with some words unknown: on the phone there is always a word it was never taught.
                if (i == 0 && a[0] != "-" && ts.size > 2) {
                    val holes = ArrayList<String>()
                    for (t in ts) { val x = if (random.nextFloat() < 0.18f) "<u>" else t; if (!(x == "<u>" && holes.lastOrNull() == "<u>")) holes += x }
                    if (holes != ts) line(holes, 1)
                }
            }
        }
        println("taught ${taught.size}")
    }
}
