package com.innovation313.roshankhata.data

import java.io.File
import java.security.MessageDigest

/**
 * Bake-off A0 (14 Dec 2026, MEASURE ONLY): the shipped sense.bin read as it is, never reimplemented.
 * args: inputs.tsv (set<TAB>id<TAB>prepared text) outPrefix
 *  - outPrefix.sense.tsv     set, id, top-1 label of HudhudSense.rank (sense alone), score; and the ms per sentence (stderr/summary)
 *  - outPrefix.pipeline.tsv  HudhudBaseline.pass rows (the whole Hudhud.understand pipeline = what the baseline report counts)
 */
object A0Dump {
    @JvmStatic
    fun main(args: Array<String>) {
        val shipped = HudhudModelTest.shippedModel() ?: error("sense.bin is missing")
        HudhudSense.use(shipped)
        val rows = File(args[0]).readLines().filter { it.isNotBlank() }.map { it.split('\t', limit = 3) }
        // warm-up, then one timed pass
        rows.take(600).forEach { HudhudSense.rank(it[2], top = 1) }
        val out = StringBuilder()
        val t0 = System.nanoTime()
        val got = rows.map { HudhudSense.rank(it[2], top = 1).firstOrNull() }
        val ms = (System.nanoTime() - t0) / 1e6 / rows.size
        rows.forEachIndexed { i, r -> out.append("${r[0]}\t${r[1]}\t${got[i]?.label ?: "(none)"}\t${got[i]?.score ?: 0.0}\n") }
        File(args[1] + ".sense.tsv").writeText(out.toString())
        println(String.format("sense-only rank(top=1): %d sentences, %.4f ms/sentence (mean, warmed, one thread)", rows.size, ms))
        println("sense.bin bytes " + HudhudModelTest.asset().length() + " sha256 " +
            MessageDigest.getInstance("SHA-256").digest(HudhudModelTest.asset().readBytes()).joinToString("") { "%02x".format(it) })
        val sb = StringBuilder()
        HudhudBaseline.pass(false, false) { set, key, shown, right -> sb.append("$set\t${key.replace('\t', '|')}\t$shown\t$right\n") }
        File(args[1] + ".pipeline.tsv").writeText(sb.toString())
    }
}
