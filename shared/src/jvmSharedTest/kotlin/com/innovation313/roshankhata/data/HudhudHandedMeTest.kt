package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-3945 and BC-3946 (31 Dec 2026): other English words for "gave", and a message to be written. Invented names and amounts. */
class HudhudHandedMeTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "sense.bin not found" }) }

    private val book = listOf("Kamran", "Tahir", "کامران", "كامران", "कामरान", "ڪامران").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private fun read(s: String, names: List<Hudhud.Name> = book.take(2)): Ask = Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    private fun drafts(a: Ask): List<Pair<Double, Boolean>> = when (a) {
        is Ask.Entry -> if (a.priced) listOf(a.amount to a.isGiven) else emptyList()
        is Ask.Entries -> a.entries.flatMap { drafts(it) }
        is Ask.Guessed -> drafts(a.ask)
        is Ask.Now -> drafts(a.ask)
        is Ask.DidYouMean -> a.options.flatMap { drafts(it) }
        is Ask.Both -> drafts(a.first) + drafts(a.second)
        else -> emptyList()
    }

    private fun holds(given: Boolean, rows: List<String>) {
        val bad = rows.mapNotNull { s -> drafts(read(s)).let { if (it == listOf(1200.0 to given)) null else "[$s] $it ${read(s)}" } } +
            rows.mapNotNull { s -> VoiceEntry.parse(s, listOf("Kamran", "Tahir")).let { if (it.isGiven == given && it.amount == 1200.0) null else "mic [$s] $it" } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun `money put in the shop's hand is the shop getting`() = holds(false, listOf(
        "Kamran just handed me 1200", "Kamran handed me 1200", "Kamran handed over 1200 to me", "Kamran handed 1200 to me", "Kamran slipped me 1200",
        "Kamran passed me 1200", "Kamran brought me 1200", "Tahir wired us 1200", "Kamran gave me 1200"))

    @Test fun `money the shop put in his hand is the shop giving`() = holds(true, listOf(
        "I handed Kamran 1200", "I just handed 1200 to Kamran", "We wired Tahir 1200", "I passed 1200 to Kamran", "I slipped Kamran 1200", "I gave Kamran 1200"))

    @Test fun `a message to be written is no entry`() {
        val rows = listOf("Write a short polite message to Kamran that he owes 1200", "Kamran ko message likho ke us par 1200 baqaya hai",
            "Tuliskan pesan untuk Kamran bahwa dia punya utang 1200", "کامران کو پیغام لکھو کہ اس پر 1200 بقایا ہے", "कामरान को मैसेज लिखो कि उस पर 1200 बाकी है",
            "اكتب رسالة لتذكير كامران بأن عليه 1200", "ڪامران کي پيغام لکو ته هن تي 1200 بقايا آهي", "به کامران پیام بنویس که 1200 بدهی دارد")
        val bad = rows.filter { s -> listOf(book, book.take(2)).any { drafts(read(s, it)).isNotEmpty() } }
        assertTrue(bad.joinToString("\n") { "[$it] ${read(it, book)}" }, bad.isEmpty())
    }

    @Test fun `words that only look like handing change nothing`() {
        for (s in listOf("Kamran passed away", "how many bags were brought today")) assertTrue(s, drafts(read(s)).isEmpty())
    }
}
