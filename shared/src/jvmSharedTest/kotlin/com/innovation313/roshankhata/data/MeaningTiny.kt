package com.innovation313.roshankhata.data

/**
 * The made-up model of the meaning tests and the answers Python worked out for it (scripts/hudhud_model/export.py --tiny writes both files).
 * Its weights are random, so its "meanings" are nonsense: the tests hold the sums, never the sense.
 */
internal object MeaningTiny {
    class Case(val now: String, val previous: String, val offered: String, val role: String, val ids: List<Int>, val said: Int,
        val reads: List<Pair<String, Float>>, val act: String, val tone: String, val place: List<Float>)

    fun bytes(): ByteArray = javaClass.getResourceAsStream("/meaning/tiny.bin")!!.use { it.readBytes() }

    fun model(threads: Int = 1): MeaningModel = MeaningModel.load(bytes().inputStream(), threads)

    val cases: List<Case> by lazy {
        javaClass.getResourceAsStream("/meaning/tiny.tsv")!!.use { it.readBytes().toString(Charsets.UTF_8) }
            .split('\n').filter { it.isNotEmpty() && !it.startsWith("# ") }.map { l ->
                val p = l.split('\t')
                val (ids, said) = p[4].split(" /")
                Case(p[0], p[1], p[2], p[3], ids.split(' ').map { it.toInt() }, said.toInt(),
                    p[5].split(" ; ").map { it.substringBeforeLast(' ') to it.substringAfterLast(' ').toFloat() }, p[6], p[7], p[8].split(' ').map { it.toFloat() })
            }
    }

    fun words(m: Meaning) = listOf(m.door, m.about, m.want, m.pick, m.side, if (m.not) "yes" else "no", m.`when`, m.card ?: "-").joinToString(" ")
}
