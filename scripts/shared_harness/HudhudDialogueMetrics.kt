package com.innovation313.roshankhata.data

import java.io.File

/**
 * Marhala 6 dialogue metrics (report only, 14 Dec 2026): plays every scenario of scripts/experiments/dialogue/scenarios.tsv through
 * [HudhudDialogue.read] with a fixed clock ([HudhudDialogueScenarios.play]) and prints, as markdown: turn accuracy, task success per
 * scenario (every turn right), and the wrong-money count (side / amount / person / a draft nobody said), which must be 0.
 * Run by scripts/hudhud_dialogue_metrics.sh with the working directory `shared/` (the shipped sense model is required).
 *
 *   args: [scenarios.tsv] [--all]   --all prints every turn, not only the missed ones
 */
object HudhudDialogueMetrics {
    @JvmStatic
    fun main(args: Array<String>) {
        HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped sense model (run from <repo>/shared)" })
        val all = "--all" in args
        val f = args.firstOrNull { !it.startsWith("--") }?.let(::File) ?: HudhudDialogueScenarios.file()
        val (book, turns) = HudhudDialogueScenarios.parse(f)
        val results = HudhudDialogueScenarios.scenarios(turns).map { (id, ts) -> id to HudhudDialogueScenarios.play(book, ts) }
        val n = results.sumOf { it.second.size }
        val ok = results.sumOf { r -> r.second.count { it.ok } }
        val tasks = results.count { r -> r.second.all { it.ok } }
        val money = results.flatMap { r -> r.second.flatMap(HudhudDialogueScenarios::moneyKinds) }
        println("# Dialogue scenarios (Marhala 6): ${f.path}")
        println()
        println("| measure | value |")
        println("|---|---|")
        println("| scenarios | ${results.size} |")
        println("| turns | $n |")
        println("| turn accuracy | $ok / $n (${pct(ok, n)}) |")
        println("| task success (every turn of the scenario right) | $tasks / ${results.size} (${pct(tasks, results.size)}) |")
        println("| wrong money (must be 0) | ${money.size} |")
        for (k in listOf("side", "amount", "person", "draft", "amount/person")) println("| wrong money: $k | ${money.count { it == k }} |")
        println()
        println("| scenario | turns right | task |")
        println("|---|---|---|")
        for ((id, rs) in results) println("| $id | ${rs.count { it.ok }}/${rs.size} | ${if (rs.all { it.ok }) "ok" else "MISS"} |")
        println()
        println("## Turns${if (all) "" else " missed"}")
        for ((id, rs) in results) for (r in rs) {
            if (!all && r.ok) continue
            val mark = if (r.ok) "ok" else if (r.wrongMoney.isNotEmpty()) "WRONG-MONEY" else "MISS"
            println("- $mark `$id` [${r.turn.ctx}] \"${r.turn.said}\" -> ${HudhudDialogueScenarios.show(r.ask, book).take(220)}" +
                (if (r.chosen != r.turn.said) " (guess taken: \"${r.chosen}\")" else "") +
                (r.failures + r.wrongMoney).joinToString("; ", prefix = " — ").takeIf { !r.ok }.orEmpty())
        }
    }

    private fun pct(a: Int, b: Int) = if (b == 0) "-" else "%.1f%%".format(100.0 * a / b)
}
