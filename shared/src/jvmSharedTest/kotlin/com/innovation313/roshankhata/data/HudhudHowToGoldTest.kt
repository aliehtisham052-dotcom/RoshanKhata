package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-1542 (19 Dec 2026): WHICH page a how-to opens, not only its label. The held-out set scores a how-to by its label (help_howto) and the
 * owner's sets accept "Help" alone for some, so "dukan ka logo kaise lagate hain" opening the percent page passed every floor.
 * `howto_pages.tsv` names the right page(s) of each how-to row by its line or id; this test reads each row as the set's own test does
 * (the held-out row with its language's real pages, the owner's with the owner's pages) under the shipped sense and counts the rows that
 * open a right page. The floor is the measured count; it only goes up. Plus invented probes for the shop's profile, logo and the morning
 * greeting, read both by the rules alone and under the shipped sense.
 */
class HudhudHowToGoldTest {

    private val shipped = requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model is needed" }

    private val names = listOf("Ali Raza", "Bashir Ahmad", "Tariq Butt", "Naeem Khan", "Saleem Bhai", "Kamran Traders")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Urea", "DAP", "Sugar", "Paracetamol", "Atta", "Ghee").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }
    private val heldNames = listOf(Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "علی رضا"), Hudhud.Name(3, "علي رضا"), Hudhud.Name(6, "Bashir Ahmad"))
    private val heldGoods = listOf(Hudhud.Name(101, "Urea"), Hudhud.Name(102, "یوریا"), Hudhud.Name(103, "يوريا"), Hudhud.Name(106, "DAP"))
    private val ownerPages by lazy { HudhudRealPages.topics(listOf("values-b+ur+Latn", "values", "values-ur")) }

    private fun res(name: String): List<String> =
        requireNotNull(javaClass.getResourceAsStream("/hudhud/$name")) { "$name is missing" }.bufferedReader(Charsets.UTF_8).readLines()

    private class Gold(val set: String, val row: String, val pages: List<String>)

    private val gold: List<Gold> by lazy {
        res("howto_pages.tsv").filter { it.isNotBlank() && !it.startsWith("#") }.map { l ->
            val c = l.split('\t'); require(c.size == 3) { "howto_pages.tsv: '$l' has ${c.size} columns" }
            Gold(c[0], c[1], c[2].split('|'))
        }
    }

    /** (said, how it is read) of a gold row, as its set's own test reads it. */
    private fun read(g: Gold): Pair<String, Hudhud.Ask> = when (g.set) {
        "heldout" -> {
            val (lang, label, text) = res("heldout.tsv")[g.row.toInt() - 1].split('\t', limit = 3)
            assertEquals("heldout.tsv:${g.row} is no how-to", "help_howto", label)
            text to Hudhud.understand(text, heldNames, HudhudRealPages.heldOut(lang), lang, heldGoods)
        }
        "owner_1000", "owner_set" -> {
            val line = res("${g.set}.tsv").first { it.startsWith(g.row + "\t") }
            val said = line.split('\t')[1]
            said to Hudhud.understand(said, names, ownerPages, null, goods)
        }
        else -> error("howto_pages.tsv: unknown set ${g.set}")
    }

    private fun right(g: Gold, a: Hudhud.Ask): Boolean = HudhudShown.of(a).let { shown -> g.pages.any { shown.startsWith(it) } }

    @Test fun `every gold page is a page the app has`() {
        val keys = HudhudRealPages.rows().map { it.first }.toSet()
        for (g in gold) for (p in g.pages.filter { it.startsWith("Help:") }) assertTrue("${g.set} ${g.row}: $p is not in pages.tsv", p.removePrefix("Help:") in keys)
    }

    @Test fun `the how-to rows open the right page`() {
        HudhudSense.use(shipped)
        val wrong = ArrayList<String>()
        var ok = 0
        for (g in gold) {
            val (_, a) = read(g)
            if (right(g, a)) ok++ else wrong += "${g.set} ${g.row}: ${HudhudShown.of(a)} (right: ${g.pages.joinToString("|")})"
        }
        println("how-to pages right: $ok of ${gold.size}" + wrong.joinToString("") { "\n  $it" })
        assertTrue("how-to pages right: $ok of ${gold.size}, the floor is $FLOOR:\n" + wrong.joinToString("\n"), ok >= FLOOR)
    }

    @Test fun `the shop's profile, logo and the morning greeting open their pages by the rules alone and with the sense`() {
        val pages = HudhudRealPages.forApp("ur-Latn")
        val cases = listOf(
            "ur-Latn" to "apni dukaan ka logo kaise lagaun" to "screen_profile",
            "en" to "how do I put my shop logo on" to "screen_profile",
            "ur-Latn" to "profile mein dastakhat kaise daalun" to "screen_profile",
            "ur-Latn" to "subah ka salaam band kar do" to "screen_greeting",
            "en" to "turn off the morning greeting" to "screen_greeting",
            // Controls: a card's logo is the card's page, a paper's stamp the documents' page.
            "ur-Latn" to "visiting card par logo kaise lagaun" to "screen_card",
            "ur-Latn" to "invoice par muhar kaise lagaun" to "intro_documents"
        )
        try {
            for (sense in listOf(null, shipped)) {
                HudhudSense.use(sense)
                for ((ls, key) in cases) {
                    val (lang, s) = ls
                    val a = Hudhud.understand(s, names, if (lang == "en") HudhudRealPages.forApp("en") else pages, lang, goods)
                    assertEquals("${if (sense == null) "rules only" else "shipped"}: '$s'", "Help:$key", HudhudShown.of(a))
                }
            }
        } finally {
            HudhudSense.use(shipped)
        }
    }

    private companion object {
        /** Measured 19 Dec 2026 (BC-1542). */
        const val FLOOR = 28
    }
}
