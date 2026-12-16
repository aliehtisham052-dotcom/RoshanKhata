package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Engine batch H of 16 Dec 2026. Every sentence is read by the RULES alone ([Hudhud.byRules] or [HudhudSense.use] null) and under the
 * shipped sense, and must hold both ways (lesson 163; BC-1397: 21 shared tests held only because the shipped sense read their sentences
 * right, and window 4's re-learnt sense read them otherwise). The classes:
 * - BC-1397 (money): shapes whose side only the sense's label gave are read by the rules ([Hudhud.shapeSide]): a man's return after his
 *   "ki", his money gone with "ke", a return with a receiver or a doer, the shop's "de aaya" / "le aaya", money sent by a doer, paid into
 *   his khata; "X ke 500 mil gaye" drafts nothing.
 * - BC-1401 (money): two orders joined by "and" keep both amounts, asked once.
 * - BC-1402: Sindhi and Indonesian "which customers pay late" are who has not paid.
 * - BC-1400: how many times something happened on a day finds no help page.
 * - BC-1403: what a feature is, or where, is its page, never its figures.
 * - BC-1349 (money, umbrella): the rules' biggest masked money shapes read their own meaning — who took a product (its buyers, not its
 *   price), what a man said about when he pays (his promise, not his balance), who is to pay over a span (likely payers, not the shop's
 *   payables).
 * - BC-934: safe misses narrowed — a two-way noun or a transfer that happened is asked, never left with no draft.
 * Invented sentences and names only. The sd and id rows want a native read.
 */
class HudhudBatchHTest {

    private val shipped = requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model is needed" }

    private val book = listOf("Javed", "Sultan", "Nazir", "Faisal").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Urea", "DAP").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }

    private fun unwrap(a: Ask): Ask = when (a) {
        is Ask.Guessed -> unwrap(a.ask)
        is Ask.Now -> unwrap(a.ask)
        else -> a
    }

    private fun read(lang: String, s: String): Ask =
        unwrap(Hudhud.understand(s, book, HudhudRealPages.forApp(lang), lang, goods, null, emptyList()))

    private fun bothWays(check: (String) -> Unit) {
        try {
            HudhudSense.use(null); check("rules only")
            HudhudSense.use(shipped); check("shipped sense")
        } finally {
            HudhudSense.use(shipped)
        }
    }

    private fun entry(a: Ask, amount: Double, given: Boolean, id: Long) = a is Ask.Entry && a.amount == amount && a.isGiven == given && a.ids == listOf(id)

    // ------------------------------------------------------------------------------------------------ BC-1397 (money)

    @Test fun `shapes whose side only the sense gave are read by the rules`() {
        val cases = listOf(
            Triple("ur-Latn", "Javed ki 650 ki wapsi", false), Triple("ur", "جاوید کی 650 کی واپسی ہوئی", false),
            Triple("hi", "जावेद की 650 की वसूली", false), Triple("ur-Latn", "Javed ke 650 gaye", true),
            Triple("ur-Latn", "Javed ko 650 wapsi kiye", true), Triple("ur-Latn", "Javed ne 650 ki wapsi ki", false),
            Triple("ur-Latn", "Javed ko 650 de aaya", true), Triple("ur", "جاوید کو 650 دے آیا", true),
            Triple("ur-Latn", "Javed se 650 le aaya", false), Triple("ur-Latn", "Javed ke ghar se 650 le aaya", false),
            Triple("ur-Latn", "Javed ne Sultan ke haath 650 bheje", false), Triple("ur", "سلطان کے ہاتھ جاوید نے 650 بھیجے", false),
            Triple("ur-Latn", "usne Javed ke khate mein 650 jama kiye", false),
            Triple("en", "Javed sent 650 but I did not get the goods he paid for", false))
        for ((l, s, given) in cases) bothWays { mode -> val a = read(l, s); assertTrue("$mode [$l] $s -> $a", entry(a, 650.0, given, 1L)) }
    }

    @Test fun `neighbours of the shapes draft nothing`() {
        for ((l, s) in listOf("ur-Latn" to "Javed ke 650 mil gaye", "ur-Latn" to "Javed ke ghar gaya, 650 de aaya",
            "ur-Latn" to "Javed ke khate mein 650 jama likh do", "ur-Latn" to "supplier ko 650 ki wapsi",
            "ur-Latn" to "Javed ne bill ke 650 bheje", "ur" to "جاوید نے بل کے 650 بھیجے")) bothWays { mode ->
            val a = read(l, s)
            assertTrue("$mode [$l] $s -> $a", a !is Ask.Entry)
        }
    }

    // ------------------------------------------------------------------------------------------------ BC-1401 (money)

    @Test fun `two orders joined by and keep both amounts, asked once`() {
        for ((l, s) in listOf("ur-Latn" to "Sultan ko 450 de do aur 150 le lo", "ur" to "سلطان کو 450 دے دو اور 150 لے لو",
            "hi" to "सुल्तान को 450 दे दो और 150 ले लो")) bothWays { mode ->
            val a = read(l, s)
            assertTrue("$mode [$l] $s -> $a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.SIDE && a.options.size == 2)
            val first = ((a as Ask.DidYouMean).options[0] as Ask.Entries).entries
            assertTrue("$mode [$l] $s -> $a", entry(first[0], 450.0, true, 2L) && entry(first[1], 150.0, false, 2L))
        }
    }

    // BC-1440 (16 Dec 2026, final review): the second order names its own man; his amount is his, never the first man's.
    @Test fun `two orders to two men keep each man's own amount`() {
        for ((l, s) in listOf("ur-Latn" to "Sultan ko 450 de do aur Nazir se 150 le lo", "ur" to "سلطان کو 450 دے دو اور نذیر سے 150 لے لو",
            "hi" to "सुल्तान को 450 दे दो और नज़ीर से 150 ले लो", "ur-Latn" to "Sultan ko 450 de do aur Nazir ko 150 de do")) bothWays { mode ->
            val a = read(l, s)
            assertTrue("$mode [$l] $s -> $a", a !is Ask.DidYouMean || a.options.all { o ->
                o !is Ask.Entries || (o.entries[0] as Ask.Entry).ids == listOf(2L) && (o.entries[1] as Ask.Entry).ids != listOf(2L) })
        }
        // The second clause with no man of its own is still the first man's.
        HudhudSense.use(null)
        try {
            val a = read("ur-Latn", "Sultan ko 450 de do aur 150 le lo") as Ask.DidYouMean
            assertTrue("$a", ((a.options[0] as Ask.Entries).entries[1] as Ask.Entry).ids == listOf(2L))
        } finally { HudhudSense.use(shipped) }
    }

    // BC-1441 (16 Dec 2026, final review): two men of the book and an order: no entry is drafted for a guessed one of them.
    @Test fun `an order naming two men drafts no entry for either`() {
        fun entries(a: Ask): List<Ask.Entry> = when (a) {
            is Ask.Entry -> listOf(a)
            is Ask.Entries -> a.entries.filterIsInstance<Ask.Entry>()
            is Ask.DidYouMean -> a.options.flatMap { entries(unwrap(it)) }
            else -> emptyList()
        }
        for ((l, s) in listOf("ur-Latn" to "Sultan Nazir 500 de do", "ur-Latn" to "Sultan Nazir ko 500 de do", "ur-Latn" to "Javed Faisal se 300 le lo",
            "ur" to "سلطان نذیر 500 دے دو")) bothWays { mode ->
            val a = read(l, s)
            // Withheld, or the man asked (each man a tap): never one of them guessed.
            val asked = a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.PERSON && entries(a).flatMap { it.ids }.distinct().size >= 2
            assertTrue("$mode [$l] $s -> $a", entries(a).isEmpty() || asked)
        }
        // BC-1444: a whole name holding a word of the money's way ("mila") gives no side of its own: asked both ways, as "Sultan 500 de do".
        val bibi = book + Hudhud.Name(9L, "Mila Bibi")
        bothWays { mode ->
            val s = "Mila Bibi 500 de do"
            val a = unwrap(Hudhud.understand(s, bibi, HudhudRealPages.forApp("ur-Latn"), "ur-Latn", goods, null, emptyList()))
            assertTrue("$mode $s -> $a", a is Ask.DidYouMean && entries(a).map { it.isGiven }.toSet() == setOf(true, false) &&
                entries(a).all { it.amount == 500.0 && it.ids == listOf(9L) })
        }
        // One man: unchanged, his amount asked both ways.
        bothWays { mode ->
            val a = read("ur-Latn", "Sultan 500 de do")
            assertTrue("$mode Sultan 500 de do -> $a", entries(a).size == 2 && entries(a).all { it.amount == 500.0 && it.ids == listOf(2L) })
        }
    }

    // ------------------------------------------------------------------------------------------------ BC-1402, BC-1400, BC-1403

    @Test fun `Sindhi and Indonesian late payers are who has not paid`() {
        for ((l, s) in listOf("sd" to "ڪهڙا گراهڪ اڪثر دير سان ڏين ٿا", "in" to "pelanggan siapa yang sering telat bayar")) bothWays { mode ->
            assertEquals("$mode [$l] $s", Ask.Figure(VoiceQuestion.Kind.NOT_PAID), read(l, s))
        }
    }

    @Test fun `how many times on a day finds no page, and what a feature is keeps its page`() {
        for ((l, s) in listOf("sd" to "ڪالهه ڪيترا ڀيرا وصولي ٿي", "ur-Latn" to "kal kitni dafa wasooli hui")) {
            HudhudSense.use(null)
            try { assertTrue("[$l] $s", Hudhud.byRules(s, book, HudhudRealPages.forApp(l), l, goods) !is Ask.Help) } finally { HudhudSense.use(shipped) }
        }
        for ((l, s) in listOf("ur-Latn" to "cashbook kya cheez hai", "en" to "what is the cashbook for")) bothWays { mode ->
            assertEquals("$mode [$l] $s", Ask.Help("intro_cashbook"), read(l, s))
        }
    }

    // ------------------------------------------------------------------------------------------------ BC-1349 (money), BC-934

    @Test fun `the biggest masked money shapes read their own meaning by the rules`() {
        for ((l, s) in listOf("ur-Latn" to "DAP kaun kaun le gaya", "ur-Latn" to "DAP kis kis ko di")) bothWays { mode ->
            assertEquals("$mode [$l] $s", Ask.Goods(listOf(101L), Hudhud.GoodsFacet.BUYERS), read(l, s))
        }
        bothWays { mode -> assertEquals(mode, Ask.Person(listOf(2L), Hudhud.Facet.PROMISE), read("ur-Latn", "Sultan ne kab dene ka kaha tha")) }
        for ((l, s) in listOf("ur-Latn" to "is mahine kaun paise dene wala hai", "ur-Latn" to "is hafte kaun dene wala hai")) bothWays { mode ->
            assertEquals("$mode [$l] $s", Ask.WhenPays(emptyList()), read(l, s))
        }
    }

    @Test fun `a two-way noun or a transfer that happened is asked, its amount kept`() {
        for ((l, s) in listOf("ur-Latn" to "Nazir ki 750 ki payment ho gayi", "ur-Latn" to "Nazir ke 750 transfer ho gaye")) bothWays { mode ->
            val a = read(l, s)
            assertTrue("$mode [$l] $s -> $a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.SIDE && a.options.all { it is Ask.Entry && it.amount == 750.0 })
        }
    }
}
