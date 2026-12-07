package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * BC-795 (7 Dec 2026, the review of 85cd8d2): two questions in one sentence ("Asghar Ali ka balance aur aaj ki sale") put both
 * halves' rows on one card and cut them to five (`halves.flatMap { it.rows }.take(TOP)`), so with seven customers of that name the
 * choice offered five and the other two could not be reached — BC-754's class in the card that joins two answers. Two halves:
 *  - the reading: such a sentence, in Roman Urdu, Urdu and Hindi letters, either half first, is Both with EVERY same-name customer in
 *    its person half (Hudhud.understand, read only);
 *  - the joining rule ([AnswerCard.joinRows]): a choice among the men a name named ([AnswerCard.choice]) keeps every row, only the
 *    other halves' rows (a ranking, a list) share the card's limit. The whole card through the book is HudhudBothManyNamedTest
 *    (desktop, Room). Invented names and places.
 */
class HudhudBothChoiceTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val places = listOf("Kallay", "Totte", "Dhoonga", "Pheeru", "Jhimbo", "Saddo", "Bharang")

    private val names = places.mapIndexed { i, p -> Hudhud.Name(i + 1L, "Asghar Ali $p") } +
        listOf(Hudhud.Name(501, "Bilal Khan"), Hudhud.Name(504, "Rashid Mehmood"))

    private fun read(s: String): Ask = Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    /** The ids of the half that names people. */
    private fun named(a: Ask): List<Long>? = when (a) {
        is Ask.Parties -> a.ids
        is Ask.Person -> a.ids
        else -> null
    }

    @Test fun `a balance or a number of seven same-name customers beside the day's sale keeps all seven, in every script`() {
        val sentences = listOf(
            "Asghar Ali ka balance aur aaj ki sale", "Asghar ka balance aur aaj ki sale", "aaj ki sale aur Asghar Ali ka balance",
            "Asghar Ali ka number aur aaj ki sale", "Asghar Ali ka balance aur is mahine ki sale",
            // Urdu letters ("کا بیلنس": "کا کھاتہ" is BC-757's open fault), and Hindi.
            "اصغر علی کا بیلنس اور آج کی سیل", "آج کی سیل اور اصغر علی کا بیلنس",
            "असगर अली का बैलेंस और आज की सेल", "आज की सेल और असगर अली का बैलेंस", "आज की बिक्री और असगर अली का खाता"
        )
        for (s in sentences) {
            val a = read(s)
            assertTrue("[$s] is two questions: $a", a is Ask.Both)
            val both = a as Ask.Both
            val ids = named(both.first) ?: named(both.second)
            assertTrue("[$s] has a half that names the men: $a", ids != null)
            assertEquals("[$s] every Asghar Ali", (1L..7L).toSet(), ids!!.toSet())
        }
    }

    private fun row(id: Long) = AnswerCard.Row(id, "p$id", "", null)

    private fun pickOf(n: Int) = AnswerCard(AnswerCard.Mood.CALM, label = "Which one?", rows = (1L..n.toLong()).map(::row), quiet = true, choice = true)

    private fun ranking(n: Int, from: Long = 100L) = AnswerCard(AnswerCard.Mood.CALM, label = "Top", rows = (from until from + n).map(::row))

    private val sale = AnswerCard(AnswerCard.Mood.CALM, label = "Today's sale", figure = "Rs 1,200")

    @Test fun `a choice of names is never cut, whichever half it is`() {
        assertEquals((1L..7L).toList(), AnswerCard.joinRows(listOf(pickOf(7), sale), 5).map { it.partyId })
        assertEquals((1L..7L).toList(), AnswerCard.joinRows(listOf(sale, pickOf(7)), 5).map { it.partyId })
        assertEquals(32, AnswerCard.joinRows(listOf(pickOf(30), pickOf(2)), 5).size)
    }

    @Test fun `only rows that are no choice share the card's limit, in order`() {
        assertEquals(listOf(100L, 101L, 102L, 103L, 200L), AnswerCard.joinRows(listOf(ranking(4), ranking(4, 200L)), 5).map { it.partyId })
        // A choice beside a ranking: every man of the choice, the ranking to the limit.
        assertEquals((1L..7L).toList() + (100L..104L).toList(), AnswerCard.joinRows(listOf(pickOf(7), ranking(8)), 5).map { it.partyId })
        assertEquals((100L..104L).toList() + (1L..7L).toList(), AnswerCard.joinRows(listOf(ranking(8), pickOf(7)), 5).map { it.partyId })
        assertTrue(AnswerCard.joinRows(listOf(sale, sale), 5).isEmpty())
    }

    // ---- the readers' code (the whole card needs Room: HudhudBothManyNamedTest, CI) ----

    private val dir: File = listOf("src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data",
        "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data").map(::File).first { it.isDirectory }

    /** The text of the call or block that opens at [open] ("(" or "{"), to its match. */
    private fun block(text: String, open: Int): String {
        val o = text[open]
        val c = if (o == '(') ')' else '}'
        var depth = 0
        for (i in open until text.length) {
            if (text[i] == o) depth++ else if (text[i] == c) { depth--; if (depth == 0) return text.substring(open, i + 1) }
        }
        return text.substring(open)
    }

    @Test fun `the two-question card joins its halves by the one rule and cuts nothing else`() {
        val book = File(dir, "AnswerBook.kt").readText()
        val start = book.indexOf("private suspend fun both(")
        assertTrue(start >= 0)
        val body = block(book, book.indexOf('{', start))
        assertTrue("both() joins rows by AnswerCard.joinRows", body.contains("AnswerCard.joinRows(halves, TOP)"))
        assertTrue("both() cuts no rows itself: $body", !Regex("rows[^\\n]*\\.take\\(").containsMatchIn(body))
    }

    @Test fun `every card that offers a choice of the people or goods named says it is a choice`() {
        var seen = 0
        for (f in dir.listFiles()!!.filter { it.name.startsWith("Answer") && it.name.endsWith(".kt") }) {
            val text = f.readText()
            for (m in Regex("W\\.hudhud_pick_party|W\\.voice_which_party").findAll(text)) {
                // The AnswerCard( call this label belongs to.
                val open = text.lastIndexOf("AnswerCard(", m.range.first)
                if (open < 0 || text.substring(open, m.range.first).count { it == '\n' } > 3) continue
                val call = block(text, open + "AnswerCard".length)
                seen++
                assertTrue("${f.name}: a choice card without choice = true: ${call.take(200)}", Regex("\\bchoice\\s*=\\s*(true|found\\.isNotEmpty\\(\\))").containsMatchIn(call))
            }
        }
        // pick(), the goods choices of took and goods, limit's, more credit's and the entry chooser.
        assertTrue("only $seen choice cards found", seen >= 6)
    }
}
