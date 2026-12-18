package com.innovation313.roshankhata.data

import java.io.File
import java.security.MessageDigest

/**
 * Master plan v2, track C, contender 1 (BASELINE): the shipped engine (rules + sense.bin) read as it is, never reimplemented.
 * Runs on the owner's laptop only, on his own exam file; nothing is written but readings (labels, sides, digits, book ids).
 *
 * args: cases.tsv book.tsv out.tsv
 *   cases.tsv  header row, columns by name: id, text            (the owner's exam, copied by baseline_inputs.py; never leaves the laptop)
 *   book.tsv   kind<TAB>id<TAB>name   kind = party or item       (the shop book the engine resolves names against; made by baseline_inputs.py)
 *   out.tsv    id, shown, label, kind, side, amount, party_ids, ms   (ASCII-safe readings; no sentence)
 * side: OUT (the shop paid) / IN (money came in) / '' (none or open).
 */
object ExamBaselineDump {
    private fun unwrap(a: Hudhud.Ask): Pair<Hudhud.Ask, Boolean> = when (a) {
        is Hudhud.Ask.Guessed -> unwrap(a.ask).first to true
        is Hudhud.Ask.Now -> unwrap(a.ask)
        else -> a to false
    }

    private fun fmt(d: Double): String = if (d == Math.rint(d)) d.toLong().toString() else d.toString()

    @JvmStatic
    fun main(args: Array<String>) {
        val shipped = HudhudModelTest.shippedModel() ?: error("sense.bin is missing")
        HudhudSense.use(shipped)
        val book = File(args[1]).readLines().filter { it.isNotBlank() }.map { it.split('\t') }
        val names = book.filter { it[0] == "party" }.map { Hudhud.Name(it[1].toLong(), it[2]) }
        val goods = book.filter { it[0] == "item" }.map { Hudhud.Name(it[1].toLong(), it[2]) }
        val topics = HudhudRealPages.topics(listOf("values-b+ur+Latn", "values", "values-ur"))
        val lines = File(args[0]).readLines(Charsets.UTF_8).filter { it.isNotBlank() && !it.startsWith("#") }
        val head = lines.first().split('\t')
        val iId = head.indexOf("id"); val iText = head.indexOf("text")
        require(iId >= 0 && iText >= 0) { "cases.tsv needs the columns id and text" }
        val rows = lines.drop(1).map { it.split('\t') }
        // warm-up on the first sentences (results dropped), then one timed read per sentence
        rows.take(50).forEach { Hudhud.understand(it[iText], names, topics, null, goods) }
        val out = StringBuilder("id\tshown\tlabel\tkind\tside\tamount\tparty_ids\tms\n")
        for (r in rows) {
            val t0 = System.nanoTime()
            val got = Hudhud.understand(r[iText], names, topics, null, goods)
            val ms = (System.nanoTime() - t0) / 1e6
            val (a, guessed) = unwrap(got)
            val shown = HudhudShown.of(got)
            val label = Hudhud.labelOf(got) ?: ""
            val kind = (if (guessed) "Guessed:" else "") + a.javaClass.simpleName
            var side = ""; var amount = ""; var ids = emptyList<Long>()
            when (a) {
                is Hudhud.Ask.Entry -> { side = if (a.isGiven) "OUT" else "IN"; amount = if (a.amount > 0) fmt(a.amount) else ""; ids = a.ids }
                is Hudhud.Ask.Parties -> ids = a.ids
                else -> HudhudEntities.sideOfShown(shown)?.let {
                    side = when (it) { HudhudEntities.Side.IN, HudhudEntities.Side.RECEIVE -> "IN"; else -> "OUT" } }
            }
            out.append("${r[iId]}\t$shown\t$label\t$kind\t$side\t$amount\t${ids.joinToString(",")}\t${"%.3f".format(ms)}\n")
        }
        File(args[2]).writeText(out.toString(), Charsets.UTF_8)
        println("rows ${rows.size}; sense.bin sha256 " + MessageDigest.getInstance("SHA-256").digest(HudhudModelTest.asset().readBytes()).joinToString("") { "%02x".format(it) })
    }
}
