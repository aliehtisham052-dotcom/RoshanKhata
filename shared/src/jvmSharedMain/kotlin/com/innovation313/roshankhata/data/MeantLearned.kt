package com.innovation313.roshankhata.data

import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * What a shop's own taps taught (2 Jan 2027): a sentence's place in the model ([Meaning.Reading.vector]) and the meaning he chose for it
 * on the option card. The next sentence close to it ([SAME]) gets that meaning first ([MeantChoice.of]).
 *
 * Learnt only from a clear tap on a row. Never an entry to write, never an amount, a name or the words: a row here is numbers and a
 * [Meaning], which holds no name and no figure. At most [MOST]; the one unused longest goes first. A later tap that says otherwise takes the
 * earlier one's place. Kept on this device alone, in no backup, no copy and no sync ([MeantStore]); "forget what you learnt" clears it.
 */
object MeantLearned {

    const val SAME = 0.85f
    const val MOST = 300
    private const val SIZE = 384

    /** [place]: the vector, made one long and kept in whole steps of 1/127. */
    class Row(val place: ByteArray, val meaning: Meaning, val at: Long)

    private fun placed(v: FloatArray): ByteArray? {
        if (v.size != SIZE || v.any { !it.isFinite() }) return null
        val long = sqrt(v.sumOf { (it * it).toDouble() })
        if (long < 1e-9) return null
        // The largest step is his largest number's, so a flat vector keeps its shape too.
        val top = v.maxOf { kotlin.math.abs(it) }
        return ByteArray(SIZE) { (v[it] / top * 127f).roundToInt().toByte() }
    }

    fun like(a: ByteArray, b: ByteArray): Float {
        if (a.size != b.size) return 0f
        var ab = 0L; var aa = 0L; var bb = 0L
        for (i in a.indices) { ab += a[i] * b[i]; aa += a[i] * a[i]; bb += b[i] * b[i] }
        return if (aa == 0L || bb == 0L) 0f else (ab / (sqrt(aa.toDouble()) * sqrt(bb.toDouble()))).toFloat()
    }

    /** The list with [meaning] learnt for [vector]: every row of a like sentence gives way to it. Unchanged for what is never learnt. */
    fun learn(list: List<Row>, vector: FloatArray, meaning: Meaning, now: Long): List<Row> {
        if (meaning.door == "do" || !known(meaning)) return list
        val place = placed(vector) ?: return list
        val kept = list.filter { like(it.place, place) < SAME }
        return (kept + Row(place, meaning, now)).sortedBy { it.at }.takeLast(MOST)
    }

    /** The meaning learnt for the nearest sentence that is close enough, or null. */
    fun of(list: List<Row>, vector: FloatArray): Meaning? {
        val place = placed(vector) ?: return null
        return list.map { it to like(it.place, place) }.filter { it.second >= SAME }.maxByOrNull { it.second }?.first?.meaning
    }

    /** Whether the model can say it: a row of another build, or a damaged one, is not used. */
    private fun known(m: Meaning): Boolean = m.door in Meaning.DOORS && m.about in Meaning.ABOUTS && m.want in Meaning.WANTS && m.pick in Meaning.PICKS &&
        m.side in Meaning.SIDES && m.`when` in Meaning.WHENS && (m.card == null || m.card.matches(CARD))

    private val CARD = Regex("[A-Za-z0-9_]{1,40}")

    fun encode(list: List<Row>): String = list.joinToString("\n") { r ->
        val m = r.meaning
        listOf(r.at.toString(), m.door, m.about, m.want, m.pick, m.side, if (m.not) "1" else "0", m.`when`, m.card.orEmpty(), B64.encode(r.place)).joinToString("|")
    }

    /** A damaged line is skipped, never an error. */
    fun decode(text: String): List<Row> = text.split('\n').mapNotNull { raw ->
        val p = raw.trim().split('|')
        if (p.size != 10) return@mapNotNull null
        val at = p[0].toLongOrNull() ?: return@mapNotNull null
        val m = Meaning(p[1], p[2], p[3], p[4], p[5], p[6] == "1", p[7], p[8].ifEmpty { null })
        val place = try { B64.decode(p[9]) } catch (e: Exception) { return@mapNotNull null }
        if (place.size != SIZE || m.door == "do" || !known(m)) null else Row(place, m, at)
    }.sortedBy { it.at }.takeLast(MOST)
}

/**
 * One shop's learnt sentences over its [storage] (the alias list's own kind of store, [AliasStorage], in a place of its own): read, changed,
 * written back under [lock]. Every failure is caught: what cannot be read is not learnt, and nothing breaks.
 */
class MeantStore(private val storage: AliasStorage, private val lock: Any = Any()) {
    /** Read once and kept: every sentence asks it. */
    @Volatile private var kept: List<MeantLearned.Row>? = null

    private fun rows(): List<MeantLearned.Row> = kept ?: (try { MeantLearned.decode(storage.read()) } catch (e: Exception) { emptyList() }).also { kept = it }

    fun of(vector: FloatArray): Meaning? = synchronized(lock) { MeantLearned.of(rows(), vector) }

    /** After a tap on a row of the option card. False when nothing was learnt. */
    fun learn(vector: FloatArray, tapped: Hudhud.Ask.Meant, now: Long): Boolean = synchronized(lock) {
        val was = rows()
        val next = MeantLearned.learn(was, vector, tapped.meaning, now)
        if (next === was) return false
        try { storage.write(MeantLearned.encode(next)); kept = next; true } catch (e: Exception) { false }
    }

    /** True once it is cleared on the device, and only then. */
    fun forget(): Boolean = synchronized(lock) { try { storage.write(""); kept = emptyList(); true } catch (e: Exception) { false } }

    val size: Int get() = synchronized(lock) { rows().size }
}
