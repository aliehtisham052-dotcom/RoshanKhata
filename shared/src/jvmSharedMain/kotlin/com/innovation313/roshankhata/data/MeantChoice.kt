package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W

/**
 * Whether what the model read is answered at once or offered as rows to tap (2 Jan 2027). Pure but for the words of the rows.
 *
 * - The first reading stands alone when its share is at least [SURE].
 * - Two likeliest that differ only in which way the money runs are always offered: a wrong side is the worst mistake there is.
 * - An entry to write opens its form and nothing else; never one of several rows.
 * - Readings that come to the same answer (who, which, a list; one line of words) are one row ([near], [MeantWords.same]).
 *
 * A sentence that writes, deletes or commands stays with the rules ([Hudhud.understand]) before any of this is asked.
 */
object MeantChoice {

    /** The share of certainty above which the first reading is answered with no question. To be tuned on the held-out talks. */
    const val SURE = 0.80f
    /** A reading below this share is no row. */
    const val LEAST = 0.05f
    const val ROWS = 3

    sealed class Choice {
        data class Straight(val meaning: Meaning) : Choice()
        /** Two or three different answers, the likeliest first. */
        data class Offer(val meanings: List<Meaning>) : Choice()
        object Nothing : Choice()
    }

    private val LISTED = setOf("who", "which", "list")

    /** One answer said two ways: who, which and a list are one; "how much" and "is there any" are one. */
    fun near(a: Meaning, b: Meaning): Boolean {
        fun flat(m: Meaning) = m.copy(want = if (m.want in LISTED) "who" else if (m.want == "yesno") "amount" else m.want)
        return flat(a) == flat(b)
    }

    /** The same question of the other side of the money. A side not said is as doubtful as the wrong one. */
    fun sideOnly(a: Meaning, b: Meaning): Boolean = a.side != b.side && near(a.copy(side = "none"), b.copy(side = "none"))

    /**
     * [learned]: what the shop's own tap taught for such a sentence ([MeantLearned]): first, with the days this sentence says ("last month"
     * sounds much like "this month"). Where the model now reads the other side of the money, or the opposite, a like sentence is not
     * proof enough ("lena" and "dena" are one letter apart): both are offered, the learnt one first.
     */
    fun of(reads: List<Meaning.Read>, learned: Meaning? = null, sure: Float = SURE): Choice {
        val first = reads.firstOrNull() ?: return Choice.Nothing
        if (learned != null && learned.door != "do" && first.meaning.door != "do") {
            val taught = if (learned.door == "book" && first.meaning.door == "book") learned.copy(`when` = first.meaning.`when`) else learned
            val opposite = reads.take(2).map { it.meaning }.firstOrNull { near(it.copy(side = "none", not = false), taught.copy(side = "none", not = false)) && (it.side != taught.side || it.not != taught.not) }
            return if (opposite == null) Choice.Straight(taught) else Choice.Offer(listOf(taught, opposite))
        }
        if (first.meaning.door == "do") return Choice.Straight(first.meaning)
        val rest = reads.drop(1).filter { it.meaning.door != "do" }
        // Which of two like readings has the greater share is no doubt: their shares are one answer's.
        val share = first.p + rest.filter { near(it.meaning, first.meaning) }.map { it.p }.sum()
        val next = rest.firstOrNull { !near(it.meaning, first.meaning) }
        val sideDoubt = next != null && sideOnly(first.meaning, next.meaning) && next.p >= LEAST
        if (share >= sure && !sideDoubt) return Choice.Straight(first.meaning)
        val rows = ArrayList<Meaning>()
        for (r in listOf(first) + rest.filter { it.p >= LEAST }) if (rows.none { near(it, r.meaning) }) rows += r.meaning
        return if (rows.size == 1) Choice.Straight(rows.first()) else Choice.Offer(rows.take(ROWS))
    }

    /**
     * The card of [Choice.Offer], [title] its question: each meaning a row in its own words, rows that read alike once. A reading the one asking may not open is no row
     * ([AnswerBook.allowed]). One row left is no choice: null, and the caller answers it ([only]).
     */
    fun card(c: AnswerEnv, meanings: List<Meaning>, slots: MeantSlots, names: MeantWords.Names, title: String = W.hudhud_card_pick): AnswerCard? {
        val labels = rows(c, meanings, slots, names)
        if (labels.size < 2) return null
        return AnswerCard(AnswerCard.Mood.CALM, label = c.getString(title), options = labels.keys.toList(), optionLabels = labels, optionCard = true, quiet = true)
    }

    fun rows(c: AnswerEnv, meanings: List<Meaning>, slots: MeantSlots, names: MeantWords.Names): LinkedHashMap<Hudhud.Ask, String> {
        val labels = LinkedHashMap<Hudhud.Ask, String>()
        for (m in meanings) {
            val ask = Hudhud.Ask.Meant(m, slots)
            val line = MeantWords.line(c, ask, names) ?: continue
            if (labels.values.any { MeantWords.same(it, line) } || !AnswerBook.allowed(c, ask)) continue
            labels[ask] = line
            if (labels.size == ROWS) break
        }
        return labels
    }

    /** A card whose rows wait for a tap: the options, and the way out the platforms draw last ("none of these"). */
    fun waits(card: AnswerCard): Boolean = card.optionCard && card.options.isNotEmpty()
}
