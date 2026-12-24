package com.innovation313.roshankhata.data

/**
 * A sum as people type and say it, put into the spellings the amount reader knows (24 Dec 2026, BC-3543). A part of a sum the reader did not know was
 * dropped without a word and the small rest stood in the form: "paanch so" was Rs 5, "sadhe 3 hazaar" 3,000, "ek sau saath rupay" 100 and "4-5
 * hazaar" 1,000 on the fourth of May. Only words straight beside a number are touched; everything else of the sentence stays as said.
 */
internal object SumWords {
    private fun key(w: String): String = VoiceQuestion.normalise(w)
    /** Each digit in 0-9 and nothing else moved: a figure's own marks ("۱٬۲۰٬۰۰") are weighed by the amount reader, never dropped here. */
    private fun latin(s: String): String = if (s.none { it > '9' && it.isDigit() }) s else buildString(s.length) { for (c in s) append(if (c.isDigit()) ('0' + Character.digit(c, 10)) else c) }
    private fun set(s: String): Set<String> = s.split(' ').filter { it.isNotBlank() }.map { key(it) }.toSet()

    /** Everyday spellings of the scales, by the one the reader has. */
    private val SCALES: Map<String, String> by lazy {
        listOf("sau" to "so sao soo sou hundreds", "hazaar" to "hzar hazr hajar hajaar hazzar hazar hazarr hzaar thousands", "lakh" to "lacs lakhs laakh lack", "crore" to "crores karore karod",
            "سو" to "سوو", "ہزار" to "ہذار ھزار", "हज़ार" to "हज़ार हजार").flatMap { (to, l) -> l.split(' ').map { key(it) to to } }.toMap()
    }
    private val HAS_SCALE by lazy { set("sau hazar hazaar lakh lac crore karor hundred thousand million سو ہزار لاکھ کروڑ سौ सौ हज़ार हजार लाख करोड़ हाज़ार ribu juta ratus هزار صد") }
    private val BIG by lazy { HAS_SCALE + SCALES.keys }

    /** A quarter, a half and three quarters before a figure in digits ("sadhe 3 hazaar": a phone writes the 3 as a digit). */
    private val PART: Map<String, Double> by lazy {
        (listOf("sawa", "sava", "سوا", "सवा").map { it to 0.25 } + listOf("saade", "sade", "saadhe", "sadhe", "saarhe", "sarhe", "ساڑھے", "साढ़े", "साढे").map { it to 0.5 } +
            listOf("paune", "pone", "paunay", "پونے", "पौने").map { it to -0.25 }).associate { (w, v) -> key(w) to v }
    }

    /** Numbers that are everyday words or names too: numbers only behind a scale, before a rupee word, a verb of money or another scale. */
    private val HIDDEN: Map<String, String> by lazy {
        mapOf("saath" to "sixty", "sath" to "sixty", "sattar" to "seventy", "اسی" to "assi", "چون" to "fifty four", "bara" to "twelve", "baara" to "twelve").mapKeys { key(it.key) }
    }
    private val AFTER_SUM by lazy { set("rupay rupaye rupees rupee rs rupya روپے روپیہ रुपये रुपए diye diya di de do liye liya li le jama mile mila aaye aaya bheje bheja wapas دیے دیا دی دئیے دو لیے لیا لی ملے آئے جمع بھیجے") }

    private val SO_THAT by lazy { set("far that much i he she we they") }
    private val FIGURE = Regex("\\d[\\d,]*(?:\\.\\d+)?")
    private val RANGE = Regex("\\d+(?:\\.\\d+)?\\s*[-/\u2013]\\s*\\d+(?:\\.\\d+)?\\s*")
    private val PERCENT = Regex("(\\d+(?:\\.\\d+)?)\\s*(?:%|٪|percent\\b|per cent\\b|fisad\\b|feesad\\b|فیصد|प्रतिशत|फीसदी|पर्सेंट)", RegexOption.IGNORE_CASE)
    private val AND_HALF = Regex("(\\d+) and a half (?=thousand|hundred|lakh|lac|million|crore)", RegexOption.IGNORE_CASE)

    /** "4-5 hazaar", "5/6 sau", "1/2 lakh": somewhere between two sums, and no date. Where it stands, or null. */
    fun range(text: String): IntRange? = RANGE.findAll(latin(text)).firstOrNull { m ->
        key(text.substring(m.range.last + 1).trimStart().substringBefore(' ')).let { it in BIG }
    }?.range

    /** [text] without its percents: a rate is no sum ("10% diye"). */
    fun withoutPercent(text: String): String = PERCENT.replace(latin(text), " ")

    /**
     * [text] with each sum written as one plain figure: "12,500 de do" is "12500 de do", "5 hazaar" "5000", "teen sau" "300", "5k" "5000" (R8d-01, 21, 22).
     * The readers of an order look at its words one by one, and a comma or a scale made two of one sum: 12,500 was asked as 12.
     */
    fun plain(text: String): String {
        val raw = spelt(text).split(' ')
        val out = ArrayList<String>(raw.size)
        fun money(v: Double) = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
        var i = 0
        while (i < raw.size) {
            var j = i
            while (j < raw.size && (key(raw[j]).let { it.isNotEmpty() && (it in HAS_SCALE || VoiceEntry.isNumberWord(raw[j])) } || raw[j].first0IsDigit())) { j++; if (raw[j - 1].last() in ",،.۔") break }
            while (j > i && key(raw[j - 1]) in GIVE_DO) j--
            val run = raw.subList(i, j)
            val v = if (run.any { w -> w.any { it == ',' && w.last() != ',' } || key(w) in HAS_SCALE || w.first0IsDigit() && w.last().isLetter() }) VoiceEntry.parse(run.joinToString(" "), emptyList()).amount else null
            if (v != null) { out += money(v); i = j } else { out += raw[i]; i++ }
        }
        return out.joinToString(" ")
    }
    private fun String.first0IsDigit() = isNotEmpty() && this[0].isDigit()
    private val GIVE_DO by lazy { set("do دو दो") }

    fun spelt(text: String): String {
        val raw = AND_HALF.replace(latin(text)) { (it.groupValues[1] + ".5 ") }.split(' ')
        val k = raw.map { key(it) }
        fun figure(i: Int): Double? = raw.getOrNull(i)?.let { r -> FIGURE.matchEntire(r)?.let { r.replace(",", "").toDoubleOrNull() } }
        fun number(i: Int): Boolean = figure(i)?.let { it < 100.0 } == true || i >= 0 && k.getOrElse(i) { "" }.let { it.isNotEmpty() && VoiceEntry.isNumberWord(raw[i]) && it !in BIG }
        fun tail(i: Int): String = raw[i].takeLastWhile { !it.isLetterOrDigit() && Character.getType(it) != Character.NON_SPACING_MARK.toInt() && Character.getType(it) != Character.COMBINING_SPACING_MARK.toInt() }
        val out = ArrayList<String>(raw.size)
        var i = 0
        while (i < raw.size) {
            val part = PART[k[i]]
            val fig = figure(i + 1)
            if (part != null && fig != null && k.getOrNull(i + 2).let { it != null && it in BIG }) {
                val v = fig + part
                out += if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
                i += 2
                continue
            }
            val scale = SCALES[k[i]]
            val next = k.getOrNull(i + 1)
            when {
                scale != null && number(i - 1) && next !in SO_THAT -> out += scale + tail(i)
                // "5 k diye": five thousand; "500 k saman" is "500 ke".
                k[i] == "k" && figure(i - 1)?.let { it < 100.0 } == true && (next == null || next in AFTER_SUM) -> out += "hazaar" + tail(i)
                k[i] in HIDDEN && i > 0 && k[i - 1] in BIG && (next == null || next in AFTER_SUM || next in BIG) -> out += HIDDEN.getValue(k[i]) + tail(i)
                else -> out += raw[i]
            }
            i++
        }
        return out.joinToString(" ")
    }
}
