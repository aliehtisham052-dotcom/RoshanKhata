package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-1061 and BC-1063 (14 Dec 2026): the independent review's alias probe as a test. resources/hudhud/alias_review.tsv holds its
 * 231 candidate words (A: the word and the row it was confirmed for) and its ordinary sentences (S); invented names. Before the
 * fix 163 words were kept and 98 of them changed an ordinary sentence — "bank mein kitna hai" became a customer's balance,
 * "kul udhaar kitna hai" his, "khad ka stock" his. Now each word goes through [AliasBook.add] with the real golden gate, and a
 * kept word may change a reading only where the plain reading was still waiting for a man (whose balance, a draft with nobody,
 * a choice among two Saleems), with the money exactly as said.
 */
class HudhudAliasReviewTableTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model (app/src/main/assets/hudhud/sense.bin) is needed" }) }

    private val book = "Danish,Tahir,Kamran,Saleem Raza,Saleem Butt,Rashid Ahmad,Rashid Mehmood,Faisal,Iqbal".split(",")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = "Urea,DAP,Sugar".split(",").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }

    private val lines = requireNotNull(javaClass.getResource("/hudhud/alias_review.tsv")) { "resources/hudhud/alias_review.tsv" }
        .readText(Charsets.UTF_8).lines().filter { it.isNotBlank() && !it.startsWith("#") }
    private val candidates = lines.filter { it.startsWith("A\t") }.map { it.split('\t') }.map { it[1] to (it.getOrNull(2)?.ifBlank { null } ?: "Kamran") }
    private val sentences = lines.filter { it.startsWith("S\t") }.map { it.split('\t')[1] }

    private fun plain(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, goods, null, emptyList())

    private fun add(said: String, target: String): Pair<List<Alias>, AliasBook.Result> =
        AliasBook.add(emptyList(), AliasKind.PARTY, book.first { it.name == target }.id, said, 1_000L, book, goods)

    private fun bare(a: Ask): Ask = when (a) { is Ask.Guessed -> bare(a.ask); is Ask.Now -> bare(a.ask); else -> a }

    /** The men a reading is about, when it is about men; null for anything else. */
    private fun men(a: Ask): Set<Long>? = when (val b = bare(a)) {
        is Ask.Parties -> b.ids.toSet()
        is Ask.Entry -> b.ids.toSet()
        // A question of which man (BC-930's men) or of which side, whose options each hold men (both Saleems in one draft).
        is Ask.DidYouMean -> b.men.toSet() + b.options.flatMap { men(it).orEmpty() }
        else -> null
    }

    /**
     * Whether [plain] was still waiting for a man, so that [got] (read with the word) only said who: "whose?", a draft with nobody
     * in it, a promise of nobody, the whole book shown for a name the reader did not know, or one of the men the plain reading
     * itself offered (two Saleems, BC-930's choice). The money of a draft is never changed.
     */
    private fun onlySaidWho(plain: Ask, got: Ask): Boolean {
        val p = bare(plain); val g = bare(got)
        if (p is Ask.Entry && g is Ask.Entry && (p.amount != g.amount || p.isGiven != g.isGiven)) return false
        return when (p) {
            is Ask.NeedName -> true
            is Ask.Entry -> p.ids.isEmpty()
            is Ask.WhenPays -> p.ids.isEmpty()
            is Ask.Status -> p.of == Hudhud.StatusOf.BOOK && p.cheques == null
            is Ask.Chat -> p.talk == Hudhud.Talk.WHO_ARE_YOU
            is Ask.Entries -> p.entries.all { e -> (e as? Ask.Entry)?.ids?.isEmpty() == true }
            is Ask.DidYouMean, is Ask.Parties -> {
                val offered = men(p) ?: return false
                val chosen = men(g) ?: return false
                offered.size > 1 && chosen.isNotEmpty() && offered.containsAll(chosen) && chosen.size < offered.size
            }
            else -> false
        }
    }

    @Test fun `no word of the review's table replaces a reading that already answered`() {
        val bad = mutableListOf<String>()
        var kept = 0
        for ((said, target) in candidates) {
            val (list, r) = add(said, target)
            if (r !is AliasBook.Result.Added) continue
            kept++
            for (s in sentences.filter { HudhudAlias.said(it, list) }) {
                val p = plain(s)
                val got = Hudhud.understand(s, book, emptyList(), null, goods, null, emptyList(), list)
                if (got != p && !onlySaidWho(p, got)) bad += "'$said' -> $target in \"$s\": ${HudhudGolden.shown(p)} became ${HudhudGolden.shown(got)}"
            }
        }
        assertEquals("kept words that replaced a complete reading:\n" + bad.joinToString("\n"), emptyList<String>(), bad)
        assertTrue("the table was read ($kept kept of ${candidates.size})", candidates.size >= 200 && sentences.size >= 200)
    }

    /** The review's words that were kept and changed a complete reading (C1), and the polluted offers (C3): never kept now. */
    @Test fun `the review's harmful words are refused`() {
        val refused = listOf(
            "bank", "بینک", "बैंक", "usko", "اسکو", "isko", "woh", "easypaisa", "jazzcash", "raast", "transfer", "naqad", "kul udhaar",
            "sab ka", "saara", "poora", "qarz", "nuqsan", "discount", "kal ka", "cash mein", "bank se", "bank wala", "cash wala", "udhaar wala",
            "nahi diye", "ko diye", "peer", "juma", "itwar", "budh", "mangal", "jumerat", "nov", "november", "parson", "parso", "tarsoon",
            "mahina", "hafta", "saal", "pichle mahine", "dopahar", "shaam", "raat", "eid", "dehari", "kiraya", "petrol", "diesel",
            "hazar", "ek hazar", "dedh", "adha", "aadha", "pauna", "sawa", "dhai", "sau", "lakh", "crore", "pachas", "darjan", "kilo", "man",
            "tola", "litre", "packet", "dabba", "katta", "thaila", "do bori", "woh banda", "apna banda", "mera bhai", "wohi wala", "grahak",
            "naya gahak", "purana gahak", "dukaan wala", "kiraye wala", "bijli wala", "khad",
            // refused before by the golden rows, which no longer see a word speak over a complete reading
            "ghar", "bijli", "party", "sahab", "is mahine", "kitna diya", "ka balance", "aaj ki", "kis ne", "aaj ki sale"
        )
        val kept = refused.filter { add(it, "Kamran").second is AliasBook.Result.Added }
        assertEquals("kept, though the review showed each changing a complete reading or meaning something", emptyList<String>(), kept)
        val raza = "Saleem Raza"
        for ((w, t) in listOf("nahi saleem" to raza, "saleem khate likho" to raza, "kamran khate likho" to "Kamran", "tahir bhai" to "Kamran",
                "rashid" to "Kamran", "ahmad" to "Kamran", "urea wala" to "Kamran")) {
            assertTrue("'$w' for $t was kept", add(w, t).second !is AliasBook.Result.Added)
        }
    }

    /** What works today stays: the names a shop really calls its men by are still kept, in three scripts. */
    @Test fun `a shop's own nicknames are still kept`() {
        val raza = "Saleem Raza"
        val keep = listOf(
            "pappu", "guddu", "lala", "chhotu", "billa", "mithu", "bao", "shah ji", "haji sahab", "doctor sahab", "chacha ji", "mota bhai",
            "kala seth", "doodh wala", "sabzi wala", "doctor", "haji", "seth", "munshi", "master", "ustad", "dost", "abbu", "beta",
            "thekedar", "arhti", "ڈاکٹر", "चाचा", "डॉक्टर"
        ).map { it to "Kamran" } + listOf("raza" to raza, "saleem" to raza, "saleem bhai" to raza, "rashid bhai" to "Rashid Ahmad", "butt" to "Saleem Butt")
        val lost = keep.filter { (w, t) -> add(w, t).second !is AliasBook.Result.Added }.map { (w, t) -> "$w -> $t: ${add(w, t).second}" }
        assertEquals("refused, though a shop calls its men so and the word means nothing else", emptyList<String>(), lost)
    }
}
