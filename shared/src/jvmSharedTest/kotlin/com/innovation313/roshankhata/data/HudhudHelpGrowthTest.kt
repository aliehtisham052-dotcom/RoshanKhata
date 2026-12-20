package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-1562 (20 Dec 2026), the list-growth test: the help search's word weights come from the whole list of pages, so a page added to
 * the list must not move a reading it has nothing to do with. Every sentence of the five frozen sets is read with the app's own pages
 * and again with one invented page added to them; a reading that changes to anything but the invented page itself is a knife-edge
 * (an unrelated page changed the weights). Two invented pages: one that only grows the list (words nobody says) and one that says
 * "dukan ka logo ..." beside words other pages hold, the example of the register's row. The invented pages are made up for the test.
 *
 * Measured 20 Dec 2026 on 4,652 sentences x 2 pages (9,304 readings): ONE reading moves, owner_1000 K0053 "Dukan band karte waqt kya dekhun"
 * (the heir page -> the clock under the logo page; its gold is the drawer, so it is a miss before and after, no floor moves). The budget
 * is that one row; a new real page that moves any other reading fails here before it is merged. A score margin (offer two pages when they
 * are close) was weighed and left out: it would change readings of the frozen sets to cure one row that is already a miss.
 */
class HudhudHelpGrowthTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf("Ali Raza", "Bashir Ahmad", "Tariq Butt", "Naeem Khan", "Saleem Bhai", "Kamran Traders")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Urea", "DAP", "Sugar", "Paracetamol", "Atta", "Ghee").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }
    private val heldNames = listOf(Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "علی رضا"), Hudhud.Name(3, "علي رضا"), Hudhud.Name(6, "Bashir Ahmad"))
    private val heldGoods = listOf(Hudhud.Name(101, "Urea"), Hudhud.Name(102, "یوریا"), Hudhud.Name(103, "يوريا"), Hudhud.Name(106, "DAP"))
    private val ownerPages by lazy { HudhudRealPages.topics(listOf("values-b+ur+Latn", "values", "values-ur")) }

    private fun res(name: String): List<String> =
        requireNotNull(javaClass.getResourceAsStream("/hudhud/$name")) { "$name is missing" }.bufferedReader(Charsets.UTF_8).readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }

    /** One sentence to read: the set it is from, its line, the language, the sentence, the sentence before it, and how its set reads it. */
    private class Row(val set: String, val id: String, val lang: String?, val said: String, val prev: String?, val held: Boolean)

    private val rows: List<Row> by lazy {
        buildList {
            res("heldout.tsv").forEachIndexed { i, l -> val c = l.split('\t', limit = 3); add(Row("heldout", "${i + 1}", c[0], c[2], null, true)) }
            for (set in listOf("owner_set", "owner_1000")) res("$set.tsv").forEach { l -> val c = l.split('\t'); add(Row(set, c[0], null, c[1], null, false)) }
            for (set in listOf("review_d", "review_o")) res("$set.tsv").forEach { l ->
                val c = l.split('\t'); add(Row(set, c[2], c[0], c[2], c.getOrNull(3)?.takeIf { it.isNotBlank() }, false))
            }
        }
    }

    private fun shown(r: Row, extra: Hudhud.Topic?): String {
        val base = when {
            r.held -> HudhudRealPages.heldOut(r.lang!!)
            r.set.startsWith("owner") -> ownerPages
            else -> HudhudRealPages.forApp(r.lang!!)
        }
        val topics = if (extra == null) base else base + extra
        val lang = if (r.held || !r.set.startsWith("owner")) r.lang else null
        val n = if (r.held) heldNames else names
        val g = if (r.held) heldGoods else goods
        val before = r.prev?.let { Hudhud.understand(it, n, topics, lang, g, null) }
        return HudhudShown.of(Hudhud.understand(r.said, n, topics, lang, g, before))
    }

    private val growsOnly = Hudhud.Topic("invented_growth", "Zorblax quindle wimzy", "Quindle zorblax wimzy fendle grumbo plax narfle.", feature = false)
    private val logoPage = Hudhud.Topic("invented_logo", "Dukan ka logo aur naam badalna", "Dukan ka logo naam bill customer paise hisaab dikhana badalna kaise.", feature = false)

    @Test fun `a page added to the list moves no reading that has nothing to do with it`() {
        val moved = ArrayList<String>()
        var read = 0
        val before = rows.map { shown(it, null) }
        for ((label, page) in listOf("growth only" to growsOnly, "logo page" to logoPage)) {
            rows.forEachIndexed { i, r ->
                read++
                val now = shown(r, page)
                if (now != before[i] && now != "Help:${page.key}") moved += "$label: ${r.set} ${r.id} [${r.lang}] '${r.said}' ${before[i]} -> $now"
            }
        }
        println("help growth: $read readings, ${moved.size} moved" + moved.take(40).joinToString("") { "\n  $it" })
        assertTrue("help growth: ${moved.size} readings moved (budget $BUDGET):\n" + moved.take(40).joinToString("\n"), moved.size <= BUDGET)
    }

    private companion object {
        const val BUDGET = 1
    }
}
