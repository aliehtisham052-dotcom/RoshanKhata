package com.innovation313.roshankhata.data

import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * The small trained reader of meanings on the device itself (2 Jan 2027): one file, plain Kotlin, no library and nothing sent out. The same
 * code and the same figures on the phone and the computer. The file is written by scripts/hudhud_model/export.py, whose own reader does
 * these sums in the same order; MeaningModelTest holds the two together on a made-up model of a few KB.
 *
 * Weights stay the bytes they are in the file (one scale a row); what flows through is turned to bytes a word-piece at a time, multiplied in
 * whole numbers, and only then made a float again. So every answer is the same with one thread or four.
 *
 * [read] works in the model's own buffers, one sentence at a time (locked). Never call it from the main thread.
 */
class MeaningModel private constructor(src: Source, private val most: Int) {

    private val hidden = src.int(1, 4096)
    private val heads = src.int(1, 64)
    private val wide = src.int(1, 16384)
    private val layerCount = src.int(1, 48)
    private val positions = src.int(LONGEST, 4096)

    private val fields = List(7) { src.words() }
    private val acts = src.words()
    private val tones = src.words()
    private val roles = src.words().chunked(2).associate { it[0] to it[1] }

    /** The answers that can be: six bytes each, a place in each of the first six [fields]. */
    private val table: ByteArray

    private val pieces: WordTable
    private val scores: FloatArray
    private val unknown: Double
    private val letters: WordTable
    private val becomes: List<String>

    private val embed: Rows
    private val place: FloatArray
    private val first: Norm
    private val layers: List<Layer>
    private val outs: List<Plain>
    private val ask: Plain

    private val cardIds: List<String>
    private val cardDoors: ByteArray
    private val cardPlaces: FloatArray

    /** The words the model's own lessons are written in, and the commonest of them: what [NameCover] leaves as it is said. */
    internal val known: List<String>
    internal val asked: List<String>

    init {
        check(hidden % heads == 0) { "heads" }
        check(fields == listOf(Meaning.DOORS, Meaning.ABOUTS, Meaning.WANTS, Meaning.PICKS, Meaning.SIDES, listOf("no", "yes"), Meaning.WHENS)) {
            "The model's words are not this app's"
        }
        table = src.bytes(6 * src.int(1, 1 shl 16))
        for (i in table.indices) check(table[i] in fields[i % 6].indices) { "table" }
        pieces = src.table()
        scores = src.floats(pieces.size)
        unknown = src.floats(1)[0].toDouble()
        letters = src.table()
        becomes = src.words()
        embed = src.rows(pieces.size, hidden, plain = true)
        place = src.floats(positions * hidden)
        first = src.norm(hidden)
        layers = List(layerCount) {
            Layer(src.rows(hidden, hidden), src.rows(hidden, hidden), src.rows(hidden, hidden), src.rows(hidden, hidden), src.norm(hidden),
                src.rows(wide, hidden), src.rows(hidden, wide), src.norm(hidden))
        }
        outs = (fields + listOf(acts, tones)).map { Plain(src.floats(it.size * hidden), src.floats(it.size)) }
        ask = Plain(src.floats(hidden * hidden), src.floats(hidden))
        cardIds = src.words()
        cardDoors = src.bytes(cardIds.size)
        for (d in cardDoors) check(d in fields[0].indices) { "card" }
        cardPlaces = src.floats(cardIds.size * hidden)
        known = src.words()
        asked = src.words()
    }

    // ---------- the sentence ----------

    /**
     * What [now] means, said after [previous] (his own sentence before it) and [offered] (the app's answer to that), about a [role]
     * ("customer", "supplier", "staff" or nothing). With nothing before it a sentence starts a talk, so its act is "new": the lessons
     * never taught the act of a sentence standing alone.
     */
    @Synchronized
    fun read(now: String, previous: String = "", offered: String = "", role: String = ""): Meaning.Reading {
        val (ids, said) = ids(now, previous, offered, role)
        return answer(encode(ids, said), previous.isNotEmpty() || offered.isNotEmpty())
    }

    /** The word-pieces of a reading and how many of them are the words said now: only those are the answer, read in the light of the rest. */
    internal fun ids(now: String, previous: String = "", offered: String = "", role: String = ""): Pair<IntArray, Int> {
        val out = Ints()
        out.add(START)
        out.add(tokens("query: $now"), 48); out.add(END)
        val said = out.size
        roles[role]?.let { out.add(tokens(it), 4); out.add(END) }
        if (previous.isNotEmpty()) { out.add(tokens(previous), 22); out.add(END) }
        if (offered.isNotEmpty()) { out.add(tokens(offered), 24); out.add(END) }
        return out.array() to said
    }

    /** One spelling for letters that can be written many ways, as the model was taught: a letter with its marks, when short, is looked up whole. */
    internal fun clean(text: String): String {
        val out = StringBuilder(text.length + 8)
        fun put(s: String) { for (c in s) if (c != ' ' || out.isEmpty() || out[out.length - 1] != ' ') out.append(c) }
        var i = 0
        while (i < text.length) {
            var last = text.codePointAt(i)
            var end = i + Character.charCount(last)
            var bytes = utf8(last)
            while (end < text.length) { // its marks
                val c = text.codePointAt(end)
                if (!marks(c) || stands(last)) break
                last = c; bytes += utf8(c); end += Character.charCount(c)
            }
            var hit = -1
            if (bytes < 6) {
                var j = i
                while (j < end && hit < 0) { j += Character.charCount(text.codePointAt(j)); hit = letters.find(text, i, j) }
            }
            if (hit >= 0) put(becomes[hit]) else {
                var j = i
                while (j < end) {
                    val k = j + Character.charCount(text.codePointAt(j))
                    val h = letters.find(text, j, k)
                    put(if (h >= 0) becomes[h] else text.substring(j, k))
                    j = k
                }
            }
            i = end
        }
        return out.toString()
    }

    /** The word-pieces of a text: of all the ways to cut each word, the likeliest (XLM-R's unigram reading). */
    internal fun tokens(text: String): IntArray {
        var t = clean(text).replace(' ', BAR)
        if (t.isEmpty()) return IntArray(0)
        if (t[0] != BAR) t = BAR + t
        val out = Ints()
        var from = 0
        while (from < t.length) {
            var to = t.indexOf(BAR, from + 1)
            if (to < 0) to = t.length
            cut(t, from, to, out)
            from = to
        }
        return out.array()
    }

    private fun cut(t: String, from: Int, to: Int, out: Ints) {
        val n = to - from
        val best = DoubleArray(n + 1)
        val back = IntArray(n + 1) { -1 }
        val piece = IntArray(n + 1)
        back[0] = 0
        var i = 0
        while (i < n) {
            val one = i + Character.charCount(t.codePointAt(from + i))
            var alone = false
            for (j in i + 1..minOf(n, i + pieces.longest)) {
                val p = pieces.find(t, from + i, from + j)
                if (p < 0) continue
                if (j == one) alone = true
                val v = best[i] + scores[p]
                if (back[j] < 0 || v > best[j]) { best[j] = v; back[j] = i; piece[j] = p }
            }
            if (!alone) {
                val v = best[i] + unknown
                if (back[one] < 0 || v > best[one]) { best[one] = v; back[one] = i; piece[one] = UNKNOWN }
            }
            i = one
        }
        val way = Ints()
        var j = n
        while (j > 0) { way.add(piece[j]); j = back[j] }
        var before = -1
        for (k in way.size - 1 downTo 0) { // unknown letters side by side are one unknown
            val p = way.at(k)
            if (p != UNKNOWN || before != UNKNOWN) out.add(p)
            before = p
        }
    }

    // ---------- the twelve layers ----------

    private var room = 0
    private var state = FloatArray(0)
    private var query = FloatArray(0)
    private var key = FloatArray(0)
    private var value = FloatArray(0)
    private var mixed = FloatArray(0)
    private var broad = FloatArray(0)
    private var turned = FloatArray(0)
    private val crew = Crew(most)

    /** The sentence's place: the mean, over the words said now, of what the last layer makes of them. */
    private fun encode(ids: IntArray, said: Int): FloatArray {
        val n = ids.size
        if (n > room) {
            room = n
            state = FloatArray(n * hidden); query = FloatArray(n * hidden); key = FloatArray(n * hidden); value = FloatArray(n * hidden)
            mixed = FloatArray(n * hidden); broad = FloatArray(n * wide); turned = FloatArray(n * wide)
        }
        for (t in 0 until n) {
            val s = embed.scale[ids[t]]
            val w = ids[t] * hidden
            val o = t * hidden
            for (i in 0 until hidden) state[o + i] = embed.weight[w + i] * s + place[o + i]
            norm(first, state, o)
        }
        crew.start(if (n < 6) 1 else if (n < 12) 2 else most)
        for ((l, layer) in layers.withIndex()) {
            // Only the words said now are the answer, so after the last layer the others are not needed.
            val out = if (l == layers.size - 1) said else n
            val own = crew.squeeze(state, n, hidden)
            crew.share { part, parts ->
                layer.query.times(own, out, query, part, parts)
                layer.key.times(own, n, key, part, parts)
                layer.value.times(own, n, value, part, parts)
            }
            crew.share { part, parts -> for (h in part until heads step parts) attend(h, n, out) }
            val seen = crew.squeeze(mixed, out, hidden)
            crew.share { part, parts -> layer.join.times(seen, out, query, part, parts) } // query is free again
            for (t in 0 until out) { add(state, query, t * hidden); norm(layer.afterSeen, state, t * hidden) }
            val now = crew.squeeze(state, out, hidden)
            crew.share { part, parts -> layer.widen.times(now, out, broad, part, parts) }
            for (i in 0 until out * wide) broad[i] = gelu(broad[i])
            val wideNow = crew.squeeze(broad, out, wide)
            crew.share { part, parts -> layer.narrow.times(wideNow, out, query, part, parts) }
            for (t in 0 until out) { add(state, query, t * hidden); norm(layer.afterThought, state, t * hidden) }
        }
        val sum = FloatArray(hidden)
        for (t in 0 until said) { val o = t * hidden; for (i in 0 until hidden) sum[i] += state[o + i] }
        for (i in 0 until hidden) sum[i] /= said.toFloat()
        return sum
    }

    /** One head of attention: how much each of the first [out] pieces looks at each of the [n], and what it takes from them. */
    private fun attend(head: Int, n: Int, out: Int) {
        val d = hidden / heads
        val from = head * d
        val flat = FloatArray(d * n) // the keys on their side, so the inner loop runs over the pieces
        for (t in 0 until n) for (i in 0 until d) flat[i * n + t] = key[t * hidden + from + i]
        val look = FloatArray(n)
        val by = (1.0 / StrictMath.sqrt(d.toDouble())).toFloat()
        for (t in 0 until out) {
            look.fill(0f)
            val o = t * hidden + from
            for (i in 0 until d) plus(look, 0, flat, i * n, query[o + i] * by, n)
            shares(look, n)
            for (i in 0 until d) mixed[o + i] = 0f
            for (s in 0 until n) plus(mixed, o, value, s * hidden + from, look[s], d)
        }
    }

    private fun add(a: FloatArray, b: FloatArray, at: Int) { for (i in at until at + hidden) a[i] += b[i] }

    private fun norm(by: Norm, x: FloatArray, at: Int) {
        var sum = 0.0
        for (i in at until at + hidden) sum += x[i]
        val mean = (sum / hidden).toFloat()
        var sq = 0.0
        for (i in at until at + hidden) { val v = x[i] - mean; sq += (v * v).toDouble() }
        val r = (1.0 / StrictMath.sqrt(sq / hidden + 1e-12)).toFloat()
        val w = by.weight
        val b = by.bias
        for (i in 0 until hidden) x[at + i] = (x[at + i] - mean) * r * w[i] + b[i]
    }

    // ---------- from the place to the answers ----------

    private fun answer(h: FloatArray, inTalk: Boolean): Meaning.Reading {
        val said = outs.map { logs(it.times(h, hidden)) }
        val asked = unit(ask.times(h, hidden))
        val rows = table.size / 6
        val sums = DoubleArray(rows) { r -> var s = 0.0; for (j in 0 until 6) s += said[j][table[r * 6 + j].toInt()]; s }
        val whenSaid = fields[6][top(said[6])]
        val found = LinkedHashMap<String, Pair<Meaning, Double>>()
        for (r in (0 until rows).sortedByDescending { sums[it] }.take(16)) {
            val f = List(6) { fields[it][table[r * 6 + it].toInt()] }
            when (f[0]) {
                // Who, which and list are one answer: the rows. The likeliest of them gives the word.
                "book" -> found.getOrPut("book ${f[1]} ${if (f[2] in ROWS) "rows" else f[2]} ${f[3]} ${f[4]} ${f[5]}") {
                    Meaning(f[0], f[1], f[2], f[3], f[4], f[5] == "yes", whenSaid) to sums[r]
                }
                "do" -> found.getOrPut("do ${f[4]}") { Meaning(f[0], side = f[4]) to sums[r] }
                else -> {
                    val door = table[r * 6]
                    val of = cardIds.indices.filter { cardDoors[it] == door }
                    if (of.isEmpty()) continue
                    val near = logs(FloatArray(of.size) { c -> var s = 0f; for (i in 0 until hidden) s += cardPlaces[of[c] * hidden + i] * asked[i]; s * NEAR })
                    for (c in of.indices.sortedByDescending { near[it] }.take(4))
                        found.getOrPut("${f[0]} ${cardIds[of[c]]}") { Meaning(f[0], card = cardIds[of[c]]) to sums[r] + near[c] }
                }
            }
        }
        val list = found.values.sortedByDescending { it.second }
        val weights = list.map { StrictMath.exp(it.second - list[0].second) }
        val all = weights.sum()
        return Meaning.Reading(list.take(6).mapIndexed { i, m -> Meaning.Read(m.first, (weights[i] / all).toFloat()) },
            if (inTalk) acts[top(said[7])] else "new", tones[top(said[8])], unit(h))
    }

    // ---------- the parts ----------

    private class Norm(val weight: FloatArray, val bias: FloatArray)

    private class Layer(val query: Rows, val key: Rows, val value: Rows, val join: Rows, val afterSeen: Norm, val widen: Rows, val narrow: Rows, val afterThought: Norm)

    private class Plain(val weight: FloatArray, val bias: FloatArray) {
        fun times(x: FloatArray, n: Int) = FloatArray(bias.size) { r -> var s = bias[r]; for (i in 0 until n) s += weight[r * n + i] * x[i]; s }
    }

    /** A matrix in bytes: [weight] is the file's own, a row after a row, each row with its [scale]. */
    private class Rows(val scale: FloatArray, val weight: ByteArray, val bias: FloatArray, val cols: Int) {
        private val sums = IntArray(if (bias.isEmpty()) 0 else scale.size) { r -> var s = 0; for (i in r * cols until (r + 1) * cols) s += weight[i]; s }

        /** The rows that fall to [part] of [parts], for each of the [n] pieces of [x]: out = (x times the row) + bias. */
        fun times(x: Squeezed, n: Int, out: FloatArray, part: Int, parts: Int) {
            val count = scale.size
            val to = count * (part + 1) / parts
            val row = if (BYTES) null else IntArray(cols)
            for (r in count * part / parts until to) {
                val at = r * cols
                if (row != null) for (i in 0 until cols) row[i] = weight[at + i].toInt()
                for (t in 0 until n) {
                    val sum = if (row != null) dot(row, x.whole, t * cols, cols) else dot(weight, at, x.bytes, t * cols, cols)
                    out[t * count + r] = (sum + x.middle[t] * sums[r]) * (x.scale[t] * scale[r]) + bias[r]
                }
            }
        }
    }

    /** What flows through, in bytes, each piece with its own [scale] and [middle] (what stands for a byte of 0). Kept as whole numbers where that is the fast way ([BYTES]). */
    private class Squeezed(size: Int) {
        val bytes = ByteArray(if (BYTES) size else 0)
        val whole = IntArray(if (BYTES) 0 else size)
        val scale = FloatArray(LONGEST)
        val middle = IntArray(LONGEST)
    }

    /** One to four hands for the rows of a matrix. The caller is one of them; the others wait in a pool that lets the app close. */
    private class Crew(private val most: Int) {
        private val pool: ExecutorService? = if (most < 2) null else Executors.newFixedThreadPool(most - 1) { r ->
            Thread(r, "meaning-${count.incrementAndGet()}").apply { isDaemon = true }
        }
        private var now = 1
        private var kept = Squeezed(0)
        private var size = 0

        fun start(hands: Int) { now = minOf(hands, most) }

        fun squeeze(x: FloatArray, n: Int, cols: Int): Squeezed {
            if (n * cols > size) { size = n * cols; kept = Squeezed(size) }
            val q = kept
            for (t in 0 until n) {
                val o = t * cols
                var low = 0f
                var high = 0f
                for (i in o until o + cols) { val v = x[i]; if (v < low) low = v; if (v > high) high = v }
                val s = if (high > low) (high - low) / 254f else 1f
                // Half a step up and cut down: the whole number added keeps it above zero, where cutting and rounding down are one.
                val zero = (low / s + 300.5f).toInt() - 300
                q.scale[t] = s
                q.middle[t] = zero + 127
                val up = 300.5f - zero
                if (BYTES) for (i in o until o + cols) q.bytes[i] = ((x[i] / s + up).toInt() - 427).coerceIn(-127, 127).toByte()
                else for (i in o until o + cols) q.whole[i] = ((x[i] / s + up).toInt() - 427).coerceIn(-127, 127)
            }
            return q
        }

        fun share(work: (Int, Int) -> Unit) {
            val hands = now
            if (pool == null || hands < 2) { work(0, 1); return }
            val done = CountDownLatch(hands - 1)
            var failed: Throwable? = null
            for (p in 1 until hands) pool.execute {
                try { work(p, hands) } catch (e: Throwable) { synchronized(done) { failed = e } } finally { done.countDown() }
            }
            try { work(0, hands) } finally { done.await() }
            synchronized(done) { failed }?.let { throw it }
        }

        fun stop() { pool?.shutdown() }

        private companion object { val count = AtomicInteger() }
    }

    /** Lets the helping threads go. The model must not be read after it. */
    @Synchronized
    fun close() = crew.stop()

    // ---------- the file ----------

    /** The file read once, from its start to its end, each byte also going into the seal that is held to the header's at the end. */
    private class Source(private val input: InputStream) {
        private val sha = MessageDigest.getInstance("SHA-256")
        private val small = ByteArray(1 shl 14)
        private var left: Long
        private val seal: ByteArray

        init {
            val head = raw(8 + 4 + 8 + 32)
            if (String(head, 0, 8, Charsets.US_ASCII) != MAGIC) throw IOException("Not a model file")
            val b = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN)
            val v = b.getInt(8)
            if (v != VERSION) throw IOException("Model file of version $v, this app reads $VERSION")
            left = b.getLong(12)
            seal = head.copyOfRange(20, 52)
        }

        private fun raw(n: Int) = ByteArray(n).also { fill(it, n) }

        private fun fill(to: ByteArray, n: Int) {
            var at = 0
            while (at < n) { val k = input.read(to, at, n - at); if (k < 0) throw EOFException("Model file cut short"); at += k }
        }

        private fun take(to: ByteArray, n: Int) {
            left -= n
            if (left < 0) throw IOException("Model file says less than it holds")
            fill(to, n); sha.update(to, 0, n)
        }

        fun bytes(n: Int): ByteArray { if (n > left) throw EOFException("Model file cut short"); return ByteArray(n).also { take(it, n) } }

        fun int(from: Int, to: Int): Int {
            take(small, 4)
            val v = ByteBuffer.wrap(small, 0, 4).order(ByteOrder.LITTLE_ENDIAN).getInt()
            if (v < from || v > to) throw IOException("Model file holds a size that cannot be: $v")
            return v
        }

        fun floats(n: Int): FloatArray {
            if (n * 4L > left) throw EOFException("Model file cut short")
            val out = FloatArray(n)
            var at = 0
            while (at < n) {
                val k = minOf(n - at, small.size / 4)
                take(small, k * 4)
                ByteBuffer.wrap(small, 0, k * 4).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(out, at, k)
                at += k
            }
            return out
        }

        fun words(): List<String> {
            val n = int(0, 1 shl 20)
            val text = String(bytes(int(0, 1 shl 26)), Charsets.UTF_8)
            val out = ArrayList<String>(n)
            var at = 0
            repeat(n) {
                val to = text.indexOf('\u0000', at)
                if (to < 0) throw IOException("Model file's words")
                out.add(text.substring(at, to)); at = to + 1
            }
            return out
        }

        fun table() = WordTable(int(0, 1 shl 20), String(bytes(int(0, 1 shl 26)), Charsets.UTF_8))

        fun rows(rows: Int, cols: Int, plain: Boolean = false): Rows {
            val s = floats(rows)
            val w = bytes(rows * cols)
            return Rows(s, w, if (plain) FloatArray(0) else floats(rows), cols)
        }

        fun norm(n: Int) = Norm(floats(n), floats(n))

        fun end() { if (left != 0L || !MessageDigest.isEqual(sha.digest(), seal)) throw IOException("Model file is damaged") }
    }

    /** Words and their places, out of one string: forty thousand pieces as objects of their own would cost more memory than their letters. */
    private class WordTable(val size: Int, text: String) {
        private val letters = text.toCharArray()
        private val starts = IntArray(size + 1)
        private val slots: IntArray
        private val mask: Int
        val longest: Int

        init {
            var n = 0
            for (i in letters.indices) if (letters[i] == '\u0000') { if (n < size) starts[n + 1] = i + 1; n++ }
            if (n != size) throw IOException("Model file's words")
            var cap = 16
            while (cap < size * 2) cap *= 2
            mask = cap - 1
            slots = IntArray(cap) { -1 }
            var most = 0
            for (w in 0 until size) {
                var h = 0
                for (i in starts[w] until starts[w + 1] - 1) h = h * 31 + letters[i].code
                most = maxOf(most, starts[w + 1] - 1 - starts[w])
                var s = spread(h)
                while (slots[s] >= 0) s = (s + 1) and mask
                slots[s] = w
            }
            longest = most
        }

        private fun spread(h: Int) = (h xor (h ushr 15)) * 0x2c1b3c6d ushr 7 and mask

        /** The place of the word [from, to) of [t], or -1. */
        fun find(t: String, from: Int, to: Int): Int {
            var h = 0
            for (i in from until to) h = h * 31 + t[i].code
            var s = spread(h)
            while (true) {
                val w = slots[s]
                if (w < 0) return -1
                val a = starts[w]
                if (starts[w + 1] - 1 - a == to - from) {
                    var i = 0
                    while (i < to - from && letters[a + i] == t[from + i]) i++
                    if (i == to - from) return w
                }
                s = (s + 1) and mask
            }
        }
    }

    private class Ints {
        private var a = IntArray(32)
        var size = 0
            private set
        fun add(v: Int) { if (size == a.size) a = a.copyOf(size * 2); a[size++] = v }
        fun add(v: IntArray, most: Int) { for (i in 0 until minOf(most, v.size)) add(v[i]) }
        fun at(i: Int) = a[i]
        fun array(): IntArray = a.copyOf(size)
    }

    companion object {
        private const val MAGIC = "RKMEAN01"
        private const val VERSION = 1
        private const val START = 0
        private const val END = 2
        private const val UNKNOWN = 3
        private const val BAR = '\u2581'

        /** The longest reading there is: 1+48+1, 4+1, 22+1 and 24+1 pieces. */
        private const val LONGEST = 103
        private const val NEAR = 20f
        private val ROWS = setOf("who", "which", "list")

        /**
         * Which of the two loops multiplies. Android's compiler turns bytes times bytes into one step of sixteen where the phone's chip has
         * such a step ("asimddp", most 64-bit phones since 2018); without it, and in Java, bytes go one at a time, and a row opened into
         * whole numbers first goes four or eight at a time (measured in Java 21: 0.37 against 0.05 ns a weight). The sums are the same.
         */
        private val BYTES = System.getProperty("java.vm.name") == "Dalvik" &&
            try { java.io.File("/proc/cpuinfo").readText().contains("asimddp") } catch (e: IOException) { false }

        /** Reads the whole of [input] and closes it. [threads] 0: as many as the device has to spare, at most four. */
        fun load(input: InputStream, threads: Int = 0): MeaningModel = input.use {
            val hands = if (threads > 0) threads.coerceAtMost(4) else (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
            val src = Source(it)
            val model = try { MeaningModel(src, hands) } catch (e: IllegalStateException) { throw IOException(e.message, e) }
            try { src.end() } catch (e: IOException) { model.close(); throw e }
            model
        }

        /** The same from a buffer (a mapped file): read from its place to its end, without moving it. */
        fun load(buffer: ByteBuffer, threads: Int = 0): MeaningModel {
            val b = buffer.duplicate()
            return load(object : InputStream() {
                override fun read(): Int = if (b.hasRemaining()) b.get().toInt() and 0xff else -1
                override fun read(to: ByteArray, off: Int, len: Int): Int {
                    if (len == 0) return 0
                    if (!b.hasRemaining()) return -1
                    val n = minOf(len, b.remaining())
                    b.get(to, off, n)
                    return n
                }
            }, threads)
        }

        private fun marks(c: Int) = c == 0x200C || c == 0x200D || when (Character.getType(c).toByte()) {
            Character.NON_SPACING_MARK, Character.ENCLOSING_MARK, Character.COMBINING_SPACING_MARK -> true
            else -> false
        }

        /** Signs no mark can sit on. */
        private fun stands(c: Int) = c != 0x200C && c != 0x200D && when (Character.getType(c).toByte()) {
            Character.CONTROL, Character.FORMAT, Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR -> true
            else -> false
        }

        private fun utf8(c: Int) = if (c < 0x80) 1 else if (c < 0x800) 2 else if (c < 0x10000) 3 else 4

        /** Bytes times bytes. The loop is kept this plain on purpose: it is the shape Android's compiler knows. */
        private fun dot(a: ByteArray, aFrom: Int, b: ByteArray, bFrom: Int, n: Int): Int {
            var s = 0
            for (i in 0 until n) s += a[aFrom + i] * b[bFrom + i]
            return s
        }

        private fun dot(a: IntArray, b: IntArray, bFrom: Int, n: Int): Int {
            var s = 0
            for (i in 0 until n) s += a[i] * b[bFrom + i]
            return s
        }

        /** Both loops over the same bytes, for the test. */
        internal fun dots(a: ByteArray, b: ByteArray): Pair<Int, Int> =
            dot(a, 0, b, 0, a.size) to dot(IntArray(a.size) { a[it].toInt() }, IntArray(b.size) { b[it].toInt() }, 0, a.size)

        private fun plus(to: FloatArray, at: Int, from: FloatArray, start: Int, by: Float, n: Int) {
            for (i in 0 until n) to[at + i] += from[start + i] * by
        }

        private fun top(x: FloatArray): Int { var b = 0; for (i in x.indices) if (x[i] > x[b]) b = i; return b }

        private fun unit(x: FloatArray): FloatArray {
            var s = 0.0
            for (v in x) s += v.toDouble() * v
            val r = (1.0 / maxOf(StrictMath.sqrt(s), 1e-12)).toFloat()
            return FloatArray(x.size) { x[it] * r }
        }

        /** Scores as the logarithms of their shares. */
        private fun logs(x: FloatArray): FloatArray {
            val m = x[top(x)].toDouble()
            var s = 0.0
            for (v in x) s += StrictMath.exp(v - m)
            val l = StrictMath.log(s)
            return FloatArray(x.size) { (x[it] - m - l).toFloat() }
        }

        /** Scores made shares, in place. */
        private fun shares(x: FloatArray, n: Int) {
            var m = x[0]
            for (i in 1 until n) if (x[i] > m) m = x[i]
            var s = 0f
            for (i in 0 until n) { val e = exp(x[i] - m); x[i] = e; s += e }
            val r = 1f / s
            for (i in 0 until n) x[i] *= r
        }

        /** e to the [x], for x not above 0: the whole powers of two apart, the rest by seven terms. The same bits on every device. */
        internal fun exp(x: Float): Float {
            if (x < -80f) return 0f
            val k = (x * 1.44269504f - 0.5f).toInt()
            val r = x - k * 0.693145752f - k * 1.42860677e-6f
            val p = 1f + r * (1f + r * (0.5f + r * (0.16666667f + r * (0.041666667f + r * (0.0083333333f + r * 0.0013888889f)))))
            return p * Float.fromBits((k + 127) shl 23)
        }

        private const val GELU_END = 6
        private const val GELU_STEPS = 256
        private val GELU = FloatArray(2 * GELU_END * GELU_STEPS + 2) { i ->
            val x = i.toDouble() / GELU_STEPS - GELU_END
            (x * 0.5 * (1 + erf(x / StrictMath.sqrt(2.0)))).toFloat()
        }

        /** x times the normal law's share below x, from a table, straight lines between its points (off by 0.000002 at most). */
        internal fun gelu(x: Float): Float {
            if (x >= GELU_END) return x
            if (!(x > -GELU_END)) return 0f
            val p = (x + GELU_END) * GELU_STEPS
            val i = p.toInt()
            return GELU[i] + (GELU[i + 1] - GELU[i]) * (p - i)
        }

        private fun erf(x: Double): Double { // Abramowitz and Stegun 7.1.26, to 0.00000015
            val a = if (x < 0) -x else x
            val t = 1 / (1 + 0.3275911 * a)
            val y = 1 - ((((1.061405429 * t - 1.453152027) * t + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * StrictMath.exp(-a * a)
            return if (x < 0) -y else y
        }
    }
}
