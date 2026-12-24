package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.NameSearch
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.util.zip.GZIPInputStream
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * The first stage of understanding (wp32, 23 Dec 2026): WHAT KIND of thing was said, decided on the sentence alone. No book, no name, no
 * product and no figure of the shop is an input, so a customer called "Khush" or "Umeed" cannot change what a sentence is.
 *
 * What is done with it is [HudhudFirstStage]'s (24 Dec 2026): it may only take a reading of the book away.
 *
 * Three things make it different from the word lists before it and from [HudhudSense]:
 *  - **One word, one key, in every script.** A word counts by its letters, by its sound ([NameSearch.fold]) and by its consonants
 *    ([HudhudMind.skeleton]), and so do two words side by side: what was learnt from "yaar aaj dil nahi lag raha" helps "यार आज मन नहीं लग रहा".
 *  - **A word it was never taught is "an unknown word", and nothing else.** Names are mostly such words. "<u> ko <n> diye" is an entry
 *    whoever the man is; the unknown word itself never votes.
 *  - **It may say it does not know.** [HudhudSense] shares its certainty among shop meanings only, so a sentence outside them still gets the
 *    nearest ("ek mashwara do" made the bird jump). Here outside, unfinished and social talk are kinds of their own, and below [Read.sure] the
 *    caller must ask or stay with what it had.
 *
 * What it returns is a kind and a shade of it ([Read.label], "social.low"): never an answer, a name, an amount, a side or a date.
 */
object HudhudUtterance {

    enum class Kind { SOCIAL, ASSISTANT, FIGURE, ADVICE, HOWTO, ENTRY, INCOMPLETE, OUTSIDE }

    /**
     * [kind]: the likeliest; [p]: its calibrated share; [margin]: how far the next kind is behind; [label]: the likeliest shade inside the kind;
     * [labelP]: that shade's share; [known]: the share of the sentence's words it was ever taught (names and figures not counted);
     * [offBook]: the share of all the kinds no book answers together ([OFF_BOOK]): "a feeling or a joke?" may be open when "the shop?" is not.
     */
    data class Read(val kind: Kind, val p: Double, val margin: Double, val label: String, val labelP: Double, val known: Double, val second: Kind,
        val offBook: Double = 0.0, val offKind: Kind = kind, val offLabel: String = label) {
        /** Sure enough to act on: measured on the held-out set (wp32 report, part 4), not chosen by eye. */
        fun sure(at: Double = SURE): Boolean = p >= at
    }

    const val SURE = 0.80

    /** The kinds no book answers: talk, about himself, advice, how to, the world outside. */
    val OFF_BOOK: Set<Kind> = setOf(Kind.SOCIAL, Kind.ASSISTANT, Kind.ADVICE, Kind.HOWTO, Kind.OUTSIDE)

    private const val UNKNOWN = "<u>"
    private const val NUMBER = "<n>"

    // ---------------------------------------------------------------------------------------------- the words of a sentence

    /**
     * The sentence as the stage sees it: a figure is [NUMBER], a run of words it was never taught is one [UNKNOWN] ([taught] says which are).
     * The bank's own placeholders for a name and a product are unknown words too, which is what a name is on the phone.
     */
    internal fun tokens(text: String, taught: (String) -> Boolean): List<String> {
        val out = ArrayList<String>()
        for (w in VoiceQuestion.normalise(text.replace("{NAME}", " qqname ").replace("{ITEM}", " qqitem ")).split(' ')) {
            if (w.isEmpty()) continue
            val t = when {
                w.any { it.isDigit() } -> NUMBER
                w.startsWith("qq") || !taught(w) -> UNKNOWN
                else -> w
            }
            if (t == UNKNOWN && out.lastOrNull() == UNKNOWN) continue
            if (t == NUMBER && out.lastOrNull() == NUMBER) continue
            out += t
        }
        return out
    }

    /** The keys a taught word is known by: its letters, and its sound when that is three letters or more. */
    internal fun wordKeys(w: String): List<String> {
        val f = NameSearch.fold(w)
        return if (f.length >= 3) listOf("w:$w", "f:$f") else listOf("w:$w")
    }

    /** The features of [ts] ([tokens]), each with its weight. */
    internal fun features(ts: List<String>): Map<String, Float> {
        val out = LinkedHashMap<String, Float>()
        fun put(k: String, v: Float) { if (v > (out[k] ?: 0f)) out[k] = v }
        if (ts.isEmpty()) return out
        val plain = ts.map { if (it == UNKNOWN || it == NUMBER) "" else it }
        val mind = HudhudMind.read(plain)
        val sound = ts.map { if (it == UNKNOWN || it == NUMBER) it else NameSearch.fold(it).ifEmpty { it } }
        ts.forEachIndexed { i, w ->
            put("w:$w", 1f)
            if (w == UNKNOWN || w == NUMBER) return@forEachIndexed
            put("f:" + sound[i], 1f)
            val k = HudhudMind.skeleton(w)
            if (k.length >= 3) put("s:$k", 0.6f)
            for (c in mind.at(i)) put("c:" + c.name, 0.7f)
            if (w.length >= 4) { val b = "#$w#"; for (j in 0..b.length - 3) put("g:" + b.substring(j, j + 3), 0.25f) }
        }
        // The words side by side by their sound, with the sentence's two ends: how it opens and closes says much of what it is.
        val e = listOf("<s>") + sound + listOf("</s>")
        for (i in 0 until e.size - 1) put("b:" + e[i] + "_" + e[i + 1], 0.9f)
        for (i in 0 until e.size - 2) put("t:" + e[i] + "_" + e[i + 1] + "_" + e[i + 2], 0.6f)
        // One word jumped: "dil <...> udaas".
        for (i in 0 until sound.size - 2) put("j:" + sound[i] + "_" + sound[i + 2], 0.5f)
        // How the last two words end, by sound: "barha-un", "le l-un" (shall I), "kar-te ho", "di-ye".
        for (back in 1..2) sound.getOrNull(sound.size - back)?.let { if (it.length >= 3 && it != UNKNOWN && it != NUMBER) put("e$back:" + it.takeLast(2), 0.5f) }
        put("n:" + when (ts.size) { 1 -> "1"; 2 -> "2"; in 3..4 -> "3"; in 5..7 -> "5"; in 8..12 -> "8"; else -> "13" }, 0.4f)
        return out
    }

    /** A feature's number: 32 bits of a fixed hash (FNV-1a), the same on every computer and in the trainer. */
    internal fun id(feature: String): Int {
        var h = 0x811C9DC5.toInt()
        for (b in feature.toByteArray(Charsets.UTF_8)) { h = h xor (b.toInt() and 0xFF); h *= 0x01000193 }
        return h
    }

    // ---------------------------------------------------------------------------------------------- what was learnt

    /** [ids] sorted; the weights of feature i are `weights[i * labels.size ..]`, whole numbers times [scale]; [heat] is the calibration. */
    internal class Model(
        val labels: List<String>, val taught: IntArray, val ids: IntArray, val weights: ByteArray, val scale: Float, val bias: FloatArray, val heat: Float
    ) {
        val kinds: List<Kind> = labels.map { l -> Kind.valueOf(l.substringBefore('.').uppercase()) }
        fun knows(w: String): Boolean = wordKeys(w).any { java.util.Arrays.binarySearch(taught, id(it)) >= 0 }
    }

    @Volatile private var model: Model? = null
    @Volatile private var loader: (() -> ByteArray?)? = null

    /** The model's bytes (gzip); null or a broken file: the stage is absent and [read] says nothing. */
    fun useModel(bytes: ByteArray?) = synchronized(this) { loader = null; model = bytes?.let { decode(it) } }

    /** The app's file, read once, on the first sentence (never on the main thread: the readers run off it, as [HudhudSense.useModel]'s do). */
    fun useModel(read: () -> ByteArray?) = synchronized(this) { model = null; loader = read }

    private fun ready(): Model? = model ?: synchronized(this) {
        loader?.let { l -> loader = null; model = runCatching(l).getOrNull()?.let { decode(it) } }
        model
    }

    private const val MAGIC = 0x524B4B31 // "RKK1"

    internal fun decode(file: ByteArray): Model? = runCatching {
        DataInputStream(GZIPInputStream(ByteArrayInputStream(file)).buffered()).use { x ->
            if (x.readInt() != MAGIC) return null
            val labels = List(x.readUnsignedShort()) { x.readUTF() }
            val heat = x.readFloat()
            val scale = x.readFloat()
            val bias = FloatArray(labels.size) { x.readFloat() }
            val taught = IntArray(x.readInt()) { x.readInt() }
            val ids = IntArray(x.readInt()) { x.readInt() }
            val w = ByteArray(ids.size * labels.size)
            x.readFully(w)
            Model(labels, taught, ids, w, scale, bias, heat)
        }
    }.getOrNull()

    // ---------------------------------------------------------------------------------------------- reading

    /** What kind of thing [heard] is; null with no model or no word. Pure: no book, no clock, no store. */
    fun read(heard: String): Read? {
        val m = ready() ?: return null
        val ts = tokens(heard) { m.knows(it) }
        if (ts.isEmpty()) return null
        val n = m.labels.size
        val score = DoubleArray(n)
        var norm = 0.0
        for ((f, v) in features(ts)) {
            val at = java.util.Arrays.binarySearch(m.ids, id(f))
            if (at < 0) continue
            norm += v * v
            for (l in 0 until n) score[l] += m.weights[at * n + l] * v.toDouble()
        }
        val len = if (norm > 0) sqrt(norm) else 1.0
        for (l in 0 until n) score[l] = (score[l] * m.scale / len + m.bias[l]) / m.heat
        val top = score.max()
        var total = 0.0
        for (l in 0 until n) { score[l] = exp(score[l] - top); total += score[l] }
        val by = DoubleArray(Kind.entries.size)
        for (l in 0 until n) { score[l] /= total; by[m.kinds[l].ordinal] += score[l] }
        val order = by.indices.sortedByDescending { by[it] }
        val kind = Kind.entries[order[0]]
        fun shadeOf(k: Kind) = (0 until n).filter { m.kinds[it] == k }.maxBy { score[it] }
        val shade = shadeOf(kind)
        val off = OFF_BOOK.maxBy { by[it.ordinal] }
        val said = VoiceQuestion.normalise(heard).split(' ').filter { w -> w.isNotEmpty() && w.none { it.isDigit() } }
        return Read(kind, by[order[0]], by[order[0]] - by[order[1]], m.labels[shade], score[shade],
            if (said.isEmpty()) 1.0 else said.count { m.knows(it) }.toDouble() / said.size, Kind.entries[order[1]],
            OFF_BOOK.sumOf { by[it.ordinal] }, off, m.labels[shadeOf(off)])
    }

    // ---------------------------------------------------------------------------------------------- name second

    /**
     * Whether a word or words of the sentence at [at] until [end] may be opened as somebody of the book, once the kind is known: a rule about the
     * PLACE of the words, so it needs no list of ordinary words and does not grow with the book. [ws]: the words as [VoiceQuestion.normalise]
     * writes them; [whole]: they are a saved name of two words or more, said whole and exactly; [bySound]: only the sound met.
     *  - never in talk, about the assistant, how-to or outside, unless a whole name is said there with a case mark after it;
     *  - a whole name of two words or more: anywhere else;
     *  - one word, or a sound: only in a name's place (before ka/ki/ke/ko/ne/se, or the whole of what was said, or a figure right after it).
     */
    fun mayOpenName(kind: Kind?, ws: List<String>, at: Int, end: Int, whole: Boolean, bySound: Boolean = false): Boolean {
        val next = ws.getOrNull(end)
        val marked = next != null && next in CASE
        val alone = at == 0 && end == ws.size
        return when (kind) {
            Kind.SOCIAL, Kind.ASSISTANT, Kind.HOWTO, Kind.OUTSIDE -> whole && marked
            else -> when {
                whole && !bySound -> true
                marked -> true
                alone -> !bySound
                else -> next != null && next.any { it.isDigit() }
            }
        }
    }

    /** Whether [next] marks the word before it as somebody. */
    fun marks(next: String?): Boolean = next != null && next in CASE

    /** The words that mark what stands before them as somebody, in the scripts that write them apart. */
    private val CASE: Set<String> by lazy {
        ("ka ki ke ko ne nay se s کا کی کے کو نے سے का की के को ने से جو جي جا کي کان را").split(' ').map { VoiceQuestion.normalise(it) }.toSet()
    }
}
