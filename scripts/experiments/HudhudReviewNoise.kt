package com.innovation313.roshankhata.data

import java.io.File

/**
 * Reshuffle noise of TODAY's own bank (training window 2 prep, D15-14; 15 Dec 2026). MEASURE AND REPORT ONLY: no engine change,
 * the repository is never written (sense.bin is only read; rows go to --out, a build folder).
 *
 * Learns the repository's bank.tsv again, unchanged, by the shipped recipe ([HudhudSense.trainEnsemble], prune
 * [HudhudSense.SHIPPED_PRUNE]) under several 15-seed ensembles, and (unpruned, as [HudhudSense.train] makes one) under single
 * seeds; reads every measured set with each through [HudhudBaseline.pass] (the cycle's own reading); and writes one rows file
 * per model in the cycle's layout (`set, key, right 1/0, reading shown`, sorted), so scripts/hudhud_review_gold.py scores them
 * exactly as it scores a cycle's rows-*.tsv. The ensemble 313 is learnt too and compared byte for byte with sense.bin: equal
 * means the shipped model is today's bank learnt the shipped way (the "base" every other model is compared with).
 *
 *   --out DIR [--ensembles 1000,2000,...] [--seeds 313,314,...]
 * Writes DIR/rows-base-shipped.tsv, DIR/rows-base-ens<first>.tsv, DIR/rows-base-seed<seed>.tsv and DIR/noise-runner.txt.
 */
object HudhudReviewNoise {
    @JvmStatic
    fun main(args: Array<String>) {
        fun arg(n: String) = args.indexOf(n).takeIf { it >= 0 && it + 1 < args.size }?.let { args[it + 1] }
        fun longs(n: String) = arg(n)?.split(',')?.filter { it.isNotBlank() }?.map { it.trim().toLong() }.orEmpty()
        val out = File(arg("--out") ?: error("--out DIR")).also { it.mkdirs() }
        val ensembles = longs("--ensembles")
        val seeds = longs("--seeds")
        val started = System.nanoTime()
        fun took() = "%.0f s".format((System.nanoTime() - started) / 1e9)
        val shipped = HudhudModelTest.shippedModel() ?: error("sense.bin is missing")
        val bank = HudhudModelTest.bank()
        val note = StringBuilder()

        fun measure(tag: String, m: HudhudSense.Model) {
            System.err.println("[${took()}] reading every set with $tag")
            HudhudSense.use(m)
            val rows = ArrayList<String>()
            HudhudBaseline.pass(timing = false, collectConfusion = false) { set, key, shown, right ->
                rows += "$set\t$key\t${if (right) 1 else 0}\t$shown"
            }
            File(out, "rows-base-$tag.tsv").writeText(rows.sorted().joinToString("\n", postfix = "\n"), Charsets.UTF_8)
        }

        try {
            System.err.println("[${took()}] learning ensemble 313 (the shipped recipe) to check it is sense.bin")
            val again = HudhudSense.encode(HudhudSense.trainShipped(bank))
            val shippedBytes = HudhudModelTest.asset().readBytes()
            val same = again.contentEquals(shippedBytes)
            note.append("bank lines\t${bank.size}\nensemble 313 learnt again equals sense.bin byte for byte\t$same\n")
            measure("shipped", shipped)
            for (first in ensembles) {
                System.err.println("[${took()}] learning ensemble $first..${first + 14}")
                measure("ens$first", HudhudSense.trainEnsemble(bank, (first until first + 15L).toList(), HudhudSense.SHIPPED_PRUNE))
            }
            for (s in seeds) {
                System.err.println("[${took()}] learning single seed $s")
                measure("seed$s", HudhudSense.train(bank, s))
            }
        } finally {
            HudhudSense.use(shipped)
        }
        note.append("ensembles\t${ensembles.joinToString(",")}\nseeds\t${seeds.joinToString(",")}\nwhole run\t${took()}\n")
        File(out, "noise-runner.txt").writeText(note.toString(), Charsets.UTF_8)
        print(note)
    }
}
