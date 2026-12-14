package com.innovation313.roshankhata.data

/**
 * Seed-instability probe (plan step #28, 14 Dec 2026). MEASURE AND REPORT ONLY: no engine change, nothing written.
 *
 * Learns the sense again from the shipped bank with single seeds (313..318) and reads every row of the repo's measured sets
 * (heldout, owner_set, owner_1000, review_d, review_o) as scripts/shared_harness/HudhudBaseline.kt does (its books, its
 * entity scoring: SIDE = WRONG when the opposite side of the gold side is carried). For every row that gets the WRONG money
 * side under any single seed it prints: the sentence, gold side, what each configuration read, what the rules alone read
 * (Hudhud.byRules), the sense's top labels and the features that tipped the bad label over the label the ensemble reads.
 *
 * Run: scripts/experiments/hudhud_seed_side.sh [seed ...]   (default 313 314 315 316 317 318)
 */
object HudhudSeedSide {
    private val names = listOf("Ali Raza", "Bashir Ahmad", "Tariq Butt", "Naeem Khan", "Saleem Bhai", "Kamran Traders")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Urea", "DAP", "Sugar", "Paracetamol", "Atta", "Ghee")
        .mapIndexed { i, n -> Hudhud.Name(100L + i, n) }
    private val heldNames = listOf(
        Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "علی رضا"), Hudhud.Name(3, "علي رضا"), Hudhud.Name(4, "अली रज़ा"),
        Hudhud.Name(5, "আলী রাজা"), Hudhud.Name(6, "Bashir Ahmad"), Hudhud.Name(7, "Tariq Butt"), Hudhud.Name(8, "Naeem Khan"),
        Hudhud.Name(9, "Saleem Bhai")
    )
    private val heldGoods = listOf(
        Hudhud.Name(101, "Urea"), Hudhud.Name(102, "یوریا"), Hudhud.Name(103, "يوريا"), Hudhud.Name(104, "यूरिया"),
        Hudhud.Name(105, "ইউরিয়া"), Hudhud.Name(106, "DAP"), Hudhud.Name(107, "Sugar")
    )
    private val heldTopics = listOf(
        Hudhud.Topic("faq_backup", "Backup بیک اپ بیک‌اپ बैकअप ব্যাকআপ نسخة احتياطية پشتیبان cadangan", "Take a backup of the book"),
        Hudhud.Topic("faq_invoice", "Invoice انوائس اِنوائس इनवॉइस বিল ইনভয়েস فاتورة فاکتور faktur bill", "Make an invoice"),
        Hudhud.Topic("faq_customer", "Customer گاہک گراهڪ ग्राहक গ্রাহক عميل مشتری pelanggan", "Add a customer")
    )
    private fun heldFilled(lang: String, text: String): String {
        val (name, item) = when (lang) {
            "ur", "sd", "fa" -> "علی رضا" to "یوریا"
            "ar" -> "علي رضا" to "يوريا"
            "hi" -> "अली रज़ा" to "यूरिया"
            "bn" -> "আলী রাজা" to "ইউরিয়া"
            else -> "Ali Raza" to "Urea"
        }
        return text.replace("{NAME}", name).replace("{ITEM}", item)
    }
    private val heldSide = mapOf(
        "entry_gave" to HudhudEntities.Side.OUT, "entry_got" to HudhudEntities.Side.IN, "collected" to HudhudEntities.Side.IN,
        "to_get" to HudhudEntities.Side.RECEIVE, "who_owes_most" to HudhudEntities.Side.RECEIVE,
        "not_paid" to HudhudEntities.Side.RECEIVE, "to_give" to HudhudEntities.Side.PAY,
    )
    private fun lines(resource: String): List<String> =
        HudhudSeedSide::class.java.getResourceAsStream(resource)?.bufferedReader(Charsets.UTF_8)?.readLines().orEmpty()
            .filter { it.isNotBlank() && !it.startsWith("#") }

    private val ownerTopics by lazy { HudhudRealPages.topics(listOf("values-b+ur+Latn", "values", "values-ur")) }
    private val pagesByLang = HashMap<String, List<Hudhud.Topic>>()
    private fun pagesFor(lang: String) = pagesByLang.getOrPut(lang) { HudhudRealPages.forApp(lang) }

    /** One sentence to read: set, where it is in the file (1-based line of the resource, comments counted), text, gold. */
    class Row(
        val set: String, val file: String, val line: Int, val id: String, val lang: String?, val said: String, val prev: String?,
        val gold: Set<HudhudEntities.Side>, val goldText: String,
        val names: List<Hudhud.Name>, val goods: List<Hudhud.Name>, val topics: () -> List<Hudhud.Topic>,
    )

    private fun sidesOf(readings: List<String>): Set<HudhudEntities.Side> {
        val s = readings.mapNotNull { HudhudEntities.sideOfShown(it) }.toSet()
        return if (s.any { it.opposite in s }) emptySet() else s
    }

    /** Every row of the five sets that has a gold side; line numbers are the resource file's own. */
    private fun rows(): List<Row> {
        val out = ArrayList<Row>()
        fun numbered(res: String) = (HudhudSeedSide::class.java.getResourceAsStream(res)?.bufferedReader(Charsets.UTF_8)?.readLines().orEmpty())
            .mapIndexedNotNull { i, l -> if (l.isBlank() || l.startsWith("#")) null else (i + 1) to l }
        for ((ln, l) in numbered("/hudhud/heldout.tsv")) {
            val (lang, label, text) = l.split('\t', limit = 3)
            val side = heldSide[label] ?: continue
            out += Row("heldout", "heldout.tsv", ln, "$lang/$label", lang, heldFilled(lang, text), null, setOf(side), label, heldNames, heldGoods) { heldTopics }
        }
        for (set in listOf("owner_set", "owner_1000")) for ((ln, l) in numbered("/hudhud/$set.tsv")) {
            val r = l.split('\t'); val ok = r.last().split('|'); val g = sidesOf(ok)
            if (g.isEmpty()) continue
            out += Row(set, "$set.tsv", ln, r[0], null, r[1], null, g, ok.joinToString("|"), names, goods) { ownerTopics }
        }
        for (set in listOf("review_d", "review_o")) for ((ln, l) in numbered("/hudhud/$set.tsv")) {
            val r = l.split('\t')
            if (r[1] != "OK") continue
            val g = sidesOf(listOf(r[4])); if (g.isEmpty()) continue
            out += Row(set, "$set.tsv", ln, r[0], r[0], r[2], r.getOrNull(3)?.takeIf { it.isNotBlank() }, g, r[4], names, goods) { pagesFor(r[0]) }
        }
        return out
    }

    private class Reading(val shown: String, val side: String, val wrong: Boolean, val guessed: Boolean)

    private fun read(r: Row): Reading {
        val topics = r.topics()
        val before = r.prev?.let { Hudhud.understand(it, r.names, topics, r.lang, r.goods, null) }
        val got = Hudhud.understand(r.said, r.names, topics, r.lang, r.goods, before)
        val c = HudhudEntities.of(got)
        val shown = if (r.set == "heldout") (when (got) { is Hudhud.Ask.NeedName -> "needs_name"; else -> Hudhud.labelOf(got) ?: "(none)" }) else HudhudShown.of(got)
        val wrong = !c.sideAsked && r.gold.any { it.opposite in c.sides }
        return Reading(shown, if (c.sideAsked) "ASKED" else c.sides.joinToString("+").ifEmpty { "-" }, wrong, got is Hudhud.Ask.Guessed)
    }

    // ---- why: the sense's labels for a sentence and the features that tipped one label over another
    private fun normTokens(list: List<Hudhud.Name>) = list.flatMap { VoiceQuestion.normalise(it.name).split(' ') }.filter { it.isNotEmpty() }.toSet()

    private fun featureSets(r: Row): List<Set<String>> {
        val heard = Hudhud.senseHeardForTest(r.said, r.names, r.goods)
        val said = VoiceQuestion.normalise(heard).split(' ').filter { it.isNotEmpty() }
        val nameTok = normTokens(r.names); val goodTok = normTokens(r.goods)
        val swapped = said.map { w -> if (w in nameTok) HudhudSense.NAME else if (w in goodTok) HudhudSense.ITEM else w }
        val a = HudhudSense.features(said.joinToString(" "))
        return if (swapped == said) listOf(a) else listOf(a, HudhudSense.features(swapped.joinToString(" ")))
    }

    private fun label(m: HudhudSense.Model, name: String) = m.labels.indexOf(name)

    /** Per feature: (kindWeight*idf/norm) * (w[bad] - w[good]) * scale, summed as the sense does; the better of the two readings. */
    private fun tipped(m: HudhudSense.Model, r: Row, bad: String, good: String): List<Pair<String, Double>> {
        val b = label(m, bad); val g = label(m, good)
        if (b < 0 || g < 0) return emptyList()
        var best: List<Pair<String, Double>>? = null; var bestSum = Double.NEGATIVE_INFINITY
        for (fs in featureSets(r)) {
            val ids = ArrayList<Int>(); val names = ArrayList<String>(); val raw = ArrayList<Double>()
            for (f in fs) { val i = m.vocabulary[f] ?: continue; ids += i; names += f; raw += kind(f) * m.idf[i] }
            if (ids.isEmpty()) continue
            val norm = Math.sqrt(raw.sumOf { it * it })
            val list = ids.indices.map { k ->
                val f = ids[k]; var wb = 0.0; var wg = 0.0
                for (j in m.start[f] until m.start[f + 1]) {
                    val l = m.pairLabel[j].toInt()
                    if (l == b) wb += m.pairWeight[j] * m.scale; if (l == g) wg += m.pairWeight[j] * m.scale
                }
                names[k] to (raw[k] / norm) * (wb - wg)
            }
            val s = list.sumOf { it.second }
            if (s > bestSum) { bestSum = s; best = list }
        }
        return best.orEmpty().sortedByDescending { Math.abs(it.second) }
    }
    private fun kind(f: String) = when (f[0]) { 'c' -> HudhudSense.W_CONCEPT; 'w' -> HudhudSense.W_WORD; 'b' -> HudhudSense.W_PAIR; 's' -> HudhudSense.W_SOUND; else -> HudhudSense.W_PIECE }

    private fun top(r: Row, n: Int = 3) = HudhudSense.rank(Hudhud.senseHeardForTest(r.said, r.names, r.goods),
        isName = { w -> w in normTokens(r.names) }, isItem = { w -> w in normTokens(r.goods) }, top = n)
        .joinToString(", ") { "${it.label} ${"%.2f".format(it.score)}" }

    /** --why <set> <line> <seed> <badLabel> <goodLabel>: the features that tip bad over good for one row, single seed and ensemble. */
    private fun why(a: List<String>) {
        val r = rows().first { it.set == a[0] && it.line == a[1].toInt() }
        val seed = a[2].toLong(); val shipped = HudhudModelTest.shippedModel()!!
        val single = HudhudSense.train(HudhudModelTest.bank(), seed)
        println("${r.set}:${r.line} said: ${r.said}")
        for ((name, m) in listOf("seed$seed" to single, "ensemble15" to shipped)) {
            HudhudSense.use(m)
            println("$name top: ${top(r, 5)}")
            val t = tipped(m, r, a[3], a[4])
            println("$name '${a[3]}' minus '${a[4]}' (sum ${"%.3f".format(t.sumOf { it.second })}): " + t.take(10).joinToString("; ") { "${it.first} ${"%+.3f".format(it.second)}" })
        }
        HudhudSense.use(shipped)
    }

    @JvmStatic
    fun main(args: Array<String>) {
        if (args.firstOrNull() == "--why") { why(args.drop(1)); return }
        // --only=set:line,set:line reads only those rows (fast); the other arguments are seeds.
        val only = args.firstOrNull { it.startsWith("--only=") }?.removePrefix("--only=")?.split(',')?.toSet()
        val seedArgs = args.filter { !it.startsWith("--") }
        val seeds = if (seedArgs.isEmpty()) listOf(313L, 314L, 315L, 316L, 317L, 318L) else seedArgs.map { it.toLong() }
        val shipped = HudhudModelTest.shippedModel() ?: error("sense.bin is missing")
        val bank = HudhudModelTest.bank()
        val all = rows().filter { only == null || "${it.set}:${it.line}" in only }
        println("rows with a gold side: ${all.size} (" + all.groupBy { it.set }.entries.joinToString(", ") { "${it.key} ${it.value.size}" } + ")")
        val models = LinkedHashMap<String, HudhudSense.Model>()
        models["ensemble15"] = shipped
        // --ens=first:count (repeatable): another ensemble of [count] seeds from [first], pruned as the shipped one is (shows whether the
        // 15-seed ensemble's zero is the ensemble's property or the luck of seeds 313..327). With --ens given and no seed arguments, no single seed is trained.
        val ens = args.filter { it.startsWith("--ens=") }.map { it.removePrefix("--ens=").split(':').let { p -> p[0].toLong() to p[1].toInt() } }
        if (!(ens.isNotEmpty() && seedArgs.isEmpty())) for (s in seeds) { System.err.println("training seed $s"); models["seed$s"] = HudhudSense.train(bank, s) }
        for ((first, count) in ens) { System.err.println("training ensemble $first x $count"); models["ens${first}x$count"] = HudhudSense.trainEnsemble(bank, (first until first + count).toList(), HudhudSense.SHIPPED_PRUNE) }
        val readings = LinkedHashMap<String, Array<Reading?>>()
        try {
            for ((name, m) in models) {
                System.err.println("reading with $name")
                HudhudSense.use(m)
                readings[name] = Array(all.size) { i -> read(all[i]) }
            }
            println()
            println("== wrong money side per configuration (count of rows; the baseline's WRONG side, over the five sets)")
            for ((name, rs) in readings) println("$name\t${rs.count { it!!.wrong }}\t" + all.indices.filter { rs[it]!!.wrong }.groupingBy { all[it].set }.eachCount())
            println()
            // Census: how many rows' money side rests on the learnt sense alone (no word of the sentence says a side to the rules:
            // VoiceQuestion.sideSaid / payableSaid both false), and what the ensemble reads there.
            println("== census (ensemble15; rows with a gold side): rule-said = VoiceQuestion.sideSaid or payableSaid")
            val cen = java.util.TreeMap<String, Int>()
            for (i in all.indices) {
                val x = readings.getValue("ensemble15")[i]!!
                val said = VoiceQuestion.sideSaid(all[i].said) || VoiceQuestion.payableSaid(all[i].said)
                val out = if (x.wrong) "WRONG" else if (x.side == "ASKED") "asked" else if (x.side == "-") "no side read" else "side right"
                val fam = if (all[i].gold.any { it.family == HudhudEntities.Family.BALANCE }) "balance(owed) " else "flow(entry)   "
                val k = fam + (if (said) "rule-said    " else "sense-only   ") + out
                cen[k] = (cen[k] ?: 0) + 1
            }
            cen.forEach { (k, v) -> println("  $k\t$v") }
            println("  wrong-side rows (any config): rule-said? " + all.indices.filter { i -> readings.values.any { it[i]!!.wrong } }
                .joinToString("; ") { i -> "${all[i].set}:${all[i].line}=" + (VoiceQuestion.sideSaid(all[i].said) || VoiceQuestion.payableSaid(all[i].said)) })
            println()
            val bad = all.indices.filter { i -> readings.values.any { it[i]!!.wrong } }
            println("== ${bad.size} rows wrong under at least one configuration")
            for (i in bad) {
                val r = all[i]
                println()
                println("ROW ${r.set} ${r.file}:${r.line} id=${r.id} lang=${r.lang ?: "-"}")
                println("  said : ${r.said}" + (r.prev?.let { "   [previous turn: $it]" } ?: ""))
                println("  gold : ${r.goldText}  (side ${r.gold.joinToString("+")})")
                HudhudSense.use(shipped)
                val ruled = runCatching { HudhudShown.of(Hudhud.byRules(r.said, r.names, r.topics(), r.lang, r.goods, null)) }.getOrElse { "ERR" }
                println("  rules alone (byRules): $ruled")
                for ((name, rs) in readings) { val x = rs[i]!!; println("  ${name.padEnd(11)}: read=${x.shown}  side=${x.side}${if (x.guessed) " (Guessed: card says taken as)" else ""}${if (x.wrong) "   <== WRONG SIDE" else ""}") }
                for ((name, rs) in readings) {
                    if (!rs[i]!!.wrong) continue
                    HudhudSense.use(models.getValue(name))
                    println("  sense top under $name: ${top(r)}")
                }
                HudhudSense.use(shipped)
                println("  sense top under ensemble15: ${top(r)}")
                // features that tipped: first wrong config's top sense label vs the ensemble's top label
                val firstBad = readings.entries.first { it.value[i]!!.wrong }.key
                HudhudSense.use(models.getValue(firstBad))
                val badLabel = HudhudSense.rank(Hudhud.senseHeardForTest(r.said, r.names, r.goods), isName = { w -> w in normTokens(r.names) }, isItem = { w -> w in normTokens(r.goods) }, top = 1).firstOrNull()?.label
                HudhudSense.use(shipped)
                val goodLabel = HudhudSense.rank(Hudhud.senseHeardForTest(r.said, r.names, r.goods), isName = { w -> w in normTokens(r.names) }, isItem = { w -> w in normTokens(r.goods) }, top = 1).firstOrNull()?.label
                if (badLabel != null && goodLabel != null && badLabel != goodLabel) {
                    val m = models.getValue(firstBad)
                    val t = tipped(m, r, badLabel, goodLabel)
                    println("  features under $firstBad, '$badLabel' minus '$goodLabel' (sum ${"%.3f".format(t.sumOf { it.second })}): " +
                        t.take(8).joinToString("; ") { "${it.first} ${"%+.3f".format(it.second)}" })
                    val e = tipped(shipped, r, badLabel, goodLabel)
                    println("  same under ensemble15 (sum ${"%.3f".format(e.sumOf { it.second })}): " + e.take(5).joinToString("; ") { "${it.first} ${"%+.3f".format(it.second)}" })
                }
            }
        } finally { HudhudSense.use(shipped) }
    }
}
