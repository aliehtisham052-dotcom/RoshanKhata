package com.innovation313.roshankhata.data

/**
 * The reply plan's R8 probe (docs/reply-plan-design-15dec2026.md section 7, built 15 Dec 2026): mood words never change the
 * reading. Every golden sentence ([HudhudGolden.rows], the alias gate's 217) is said again with ten mood wrappers of its own
 * script — hurry, casual, thanks, a laugh, "!!", "in detail", an emoji — and read against the golden book; a wrapped sentence that
 * reads differently from the kept reading is a CHANGE. The plan reads these words beside the engine and never feeds them in, so a
 * change is the ENGINE's (a class for a later engine batch, written in docs/bug-classes.tsv), never patched in the reply layer.
 *
 * [meaning] leaves out the words an entry keeps of its sentence (Entry.nameWords): "haha Kamran Ali ko 500 diye" keeping "haha"
 * among them moves no figure, side or man, and is counted apart from a change of meaning. Used by HudhudReplyMoodWrapTest (a
 * ratchet: never more changes than measured on 15 Dec 2026) and by `main` (the report).
 */
object HudhudMoodWrap {

    /** A wrapper: put before ([front]) or after the sentence. */
    data class Wrap(val words: String, val front: Boolean) {
        fun on(s: String): String = if (front) "$words $s" else "$s $words"
        override fun toString(): String = if (front) "[$words …]" else "[… $words]"
    }

    private fun f(w: String) = Wrap(w, true)
    private fun b(w: String) = Wrap(w, false)

    /** Ten wrappers for each script the golden set is written in. */
    val WRAPS: Map<String, List<Wrap>> = mapOf(
        "latn" to listOf(f("jaldi"), f("yaar"), f("shukriya,"), f("haha"), b("!!"), b("tafseel se"), f("quick,"), f("thanks,"), f("lol"), b("😂")),
        "arab" to listOf(f("جلدی"), f("یار"), f("شکریہ،"), f("ہاہا"), b("!!"), b("تفصیل سے"), f("جلدی سے"), f("مہربانی،"), f("ہاہاہا"), b("😂")),
        "deva" to listOf(f("जल्दी"), f("यार"), f("शुक्रिया,"), f("हाहा"), b("!!"), b("विस्तार से"), f("जल्दी से"), f("धन्यवाद,"), f("हाहाहा"), b("😂")),
        "beng" to listOf(f("তাড়াতাড়ি"), f("দোস্ত"), f("ধন্যবাদ,"), f("হাহা"), b("!!"), b("বিস্তারিত"), f("সংক্ষেপে"), f("অনেক ধন্যবাদ,"), f("হাহাহা"), b("😂"))
    )

    fun script(s: String): String = when {
        s.any { it in 'ऀ'..'ॿ' } -> "deva"
        s.any { it in 'ঀ'..'৿' } -> "beng"
        s.any { it in '؀'..'ۿ' } -> "arab"
        else -> "latn"
    }

    data class Change(val sentence: String, val wrap: Wrap, val kept: String, val got: String) {
        /** The account asked "in detail" ([asked]) is the question's own answer, counted apart: no change of meaning. */
        val meaning: Boolean get() = HudhudMoodWrap.meaning(kept) != HudhudMoodWrap.meaning(got) && !asked
        /**
         * An account's reading with "in detail" said behind it read as that account's details (Batch C, 15 Dec 2026, [HudhudQuiet.Core.detail]):
         * "Kamran Ali ka balance tafseel se" is Person(the same men, DETAILS) where the sentence alone is Parties(them) — what was asked.
         */
        val asked: Boolean get() = wrap in DETAIL_WRAPS && kept.startsWith("Parties(ids=") &&
            got == "Person(ids=" + kept.removePrefix("Parties(ids=").removeSuffix(")") + ", facet=DETAILS)"
    }

    /** The wrappers that ask "in detail". */
    val DETAIL_WRAPS: Set<Wrap> = setOf(b("tafseel se"), b("تفصیل سے"), b("विस्तार से"), b("বিস্তারিত"))

    /** A reading without the words an entry keeps of its sentence. */
    fun meaning(shown: String): String = shown.replace(Regex("nameWords=\\[[^\\]]*\\]"), "nameWords=[]")

    /** Every wrapped golden sentence that reads differently from its kept reading. Needs the shipped sense loaded. */
    fun changes(): List<Change> {
        val out = ArrayList<Change>()
        for ((sentence, kept) in HudhudGolden.rows) {
            for (w in WRAPS.getValue(script(sentence))) {
                val said = w.on(sentence)
                val got = try {
                    HudhudGolden.shown(Hudhud.understand(said, HudhudGolden.names, emptyList(), null, HudhudGolden.goods, null, emptyList()))
                } catch (e: Exception) {
                    "EXC " + e
                }
                if (got != kept) out += Change(sentence, w, kept, got)
            }
        }
        return out
    }

    /** The report: how many of how many changed, by wrapper, and each change of meaning. */
    @JvmStatic
    fun main(args: Array<String>) {
        HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped sense model" })
        val all = changes()
        val total = HudhudGolden.rows.sumOf { WRAPS.getValue(script(it.first)).size }
        val meaning = all.filter { it.meaning }
        val asked = all.count { it.asked }
        println("R8 mood wrap: $total wrapped sentences, ${all.size} read differently, ${meaning.size} of them in meaning, $asked an account asked " +
            "in detail (the rest only an entry's kept words)")
        for ((w, n) in all.groupingBy { it.wrap.toString() }.eachCount().toList().sortedByDescending { it.second }) println("  $w: $n")
        for (c in meaning) println("MEANING\t${c.wrap}\t${c.sentence}\n\tkept ${c.kept}\n\tgot  ${c.got}")
        if (args.contains("--all")) for (c in all.filter { !it.meaning }) println("WORDS\t${c.wrap}\t${c.sentence}\t${c.got}")
    }
}
