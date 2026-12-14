package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The fifth independent review of 14 Dec 2026 (BC-949): the shop and another man both said as doers. Four rounds of rules that looked
 * at a word anywhere (BC-940, BC-942, BC-947, BC-948) each flipped a right reading; now the money figure's own clause decides
 * ([VoiceEntry.mixedDoersUnclear]), and what it cannot tell drafts nothing. Invented names and amounts.
 */
class HudhudFifthReviewTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "sense.bin not found" }) }

    private val book = listOf("Kamran", "Tahir", "Naeem Khan").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private fun drafts(a: Ask): List<Triple<Double, Boolean, List<Long>>> = when (a) {
        is Ask.Entry -> if (a.priced) listOf(Triple(a.amount, a.isGiven, a.ids)) else emptyList()
        is Ask.Entries -> a.entries.flatMap { drafts(it) }
        is Ask.Guessed -> drafts(a.ask)
        is Ask.Now -> drafts(a.ask)
        is Ask.DidYouMean -> a.options.flatMap { drafts(it) }
        is Ask.Both -> drafts(a.first) + drafts(a.second)
        else -> emptyList()
    }

    private fun got(n: Double, id: Long) = Triple(n, false, listOf(id))
    private fun gave(n: Double, id: Long) = Triple(n, true, listOf(id))

    private fun holds(rows: List<Pair<String, Triple<Double, Boolean, List<Long>>>>) {
        // A sentence with both the shop's and another man's doer is never drafted as one entry (the sixth review, BC-950): nothing, or
        // exactly the right entry; a sentence with one doer must draft exactly [want].
        val bad = rows.mapNotNull { (s, want) -> drafts(read(s)).let {
            if (it == listOf(want) || (it.isEmpty() && VoiceEntry.bothDoers(s))) null else "[$s] want $want, got $it ${read(s)}" } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    /** Never the wrong side or the wrong man: nothing drafted, or exactly [want]. */
    private fun neverWrong(rows: List<Pair<String, Triple<Double, Boolean, List<Long>>>>) {
        val bad = rows.mapNotNull { (s, want) -> drafts(read(s)).let { if (it.isEmpty() || it == listOf(want)) null else "[$s] want $want or nothing, got $it" } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun `the shop's count or time figure before his payment leaves it his`() = holds(listOf(
        "maine 2 bori di Kamran ne 500 diye" to got(500.0, 1), "maine 2 bori di thi Kamran ne 500 de diye" to got(500.0, 1),
        "maine 20 kilo cheeni di Kamran ne 500 diye" to got(500.0, 1), "maine 15 din ka udhaar diya tha Kamran ne 500 de diye" to got(500.0, 1),
        "maine 2 bori li Kamran ne 500 liye" to gave(500.0, 1), "मैंने 2 बोरी दी कामरान ने 500 दिए" to got(500.0, 1)
    ))

    @Test fun `a price label is no money figure`() = holds(listOf(
        "maine 500 ka bill diya Kamran ne de diye" to got(500.0, 1), "maine 500 ki raseed di Kamran ne paise diye" to got(500.0, 1)
    ))

    @Test fun `the shop's word inside a jo or jab clause is not the payment's doer`() = holds(listOf(
        "Kamran ne jo maine mange the 500 de diye" to got(500.0, 1), "Kamran ne jab maine phone kiya 500 bhej diye" to got(500.0, 1),
        "Kamran ne jo maal maine diya tha uske 500 diye" to got(500.0, 1)
    ))

    @Test fun `his paying verb keeps it his whatever the shop did after`() = holds(listOf(
        "Kamran ne 500 ada kiye maine di raseed" to got(500.0, 1), "Kamran ne 500 chukaye maine diye the" to got(500.0, 1),
        "Kamran ne 500 bheje maine wasool kiye" to got(500.0, 1), "Kamran ne 500 wapas kiye jo maine diye the" to got(500.0, 1)
    ))

    @Test fun `the shop's paying verb after his goods is the shop giving`() = holds(listOf(
        "Kamran ne maal diya maine 500 ada kiye" to gave(500.0, 1), "Kamran ne 2 bori di maine 500 diye" to gave(500.0, 1),
        "Kamran ne 2 bori li maine 500 liye" to got(500.0, 1), "Kamran ne 3 baje maal diya maine 500 diye" to gave(500.0, 1),
        "Kamran ne maal diya mainay 500 diye" to gave(500.0, 1), "Kamran ne kaha 500 de do maine de diye" to gave(500.0, 1),
        "Kamran ne 500 liye maine de diye" to gave(500.0, 1)
    ))

    @Test fun `asked, then the shop gave, never his getting`() = neverWrong(listOf(
        "Kamran ne 1000 mange maine 500 diye" to gave(500.0, 1), "Tahir ne 500 maange to maine de diye" to gave(500.0, 2),
        "maine Kamran se 500 maange to usne 500 diye" to got(500.0, 1)
    ))

    @Test fun `another man named in the other half is never the asker`() {
        for (s in listOf("Kamran ne 1000 mange aur Aslam ne 300 diye", "Kamran ne 1000 mange aur Aslam ko 300 diye",
                "Kamran ne 1000 mange aur Aslam se 300 liye", "Kamran ne 500 mange lekin maine Aslam ko 300 diye",
                "Kamran ne 500 mange aur maine De ko 300 diye", "Kamran asked for 500 and I gave De 300")) {
            val d = drafts(read(s))
            assertTrue("[$s] $d", d.none { 1L in it.third })
        }
    }

    @Test fun `glued doers, three figures with an asking, and his words reported draft nothing`() {
        for (s in listOf("Kamran ne maine 500 diye", "Kamran ne 1000 mange, Tahir ne 500 mange, maine 800 diye",
                "Kamran kehta hai maine 500 diye", "Kamran ne kaha tha, maine 500 de diye")) {
            assertTrue("[$s] ${drafts(read(s))}", drafts(read(s)).isEmpty())
        }
    }

    @Test fun `English money itself not received drafts nothing`() {
        for (s in listOf("Kamran sent 500 but I did not receive the goods money", "Kamran sent 500 for the stock but not received",
                "Kamran sent 500 but I did not receive the receipt and the money")) {
            assertTrue("[$s] ${drafts(read(s))}", drafts(read(s)).isEmpty())
        }
    }

    @Test fun `a giving asked first is the shop's to give`() {
        for (s in listOf("mujhe kitna dena hai jab paise milne lagen", "maine kitne paise dene hain jo milne the wo chhor do")) {
            val r = read(s).toString()
            assertTrue("[$s] $r", "TO_GET" !in r)
        }
    }

    @Test fun `an Indonesian debt note drafts nothing unless the shop is the payer`() {
        for (s in listOf("catat Naeem Khan bayar utang 75000", "catat gue bayar utang ke Naeem Khan 75000", "catat Naeem Khan mau bayar utang 75000")) {
            assertTrue("[$s] ${drafts(read(s))}", drafts(read(s)).isEmpty())
        }
        holds(listOf("catat saya bayar utang 75000 ke Naeem Khan" to gave(75000.0, 3)))
    }

    @Test fun `both doers in one clause are never drafted as one entry`() {
        for (s in listOf("Kamran ne jab maal diya maine 500 diye", "maine jab maal diya Kamran ne 500 diye", "Kamran ne maal diya maine 1,500 diye",
                "Kamran ne maal diya maine 3 hazar 200 diye", "Kamran ne 500 online mange maine bhej diye", "Kamran ne 500 de kar maal liya maine diya",
                "jo maine 500 diye the Kamran ne de diye")) {
            assertTrue("[$s] ${drafts(read(s))}", drafts(read(s)).isEmpty())
        }
    }

    @Test fun `two clauses each with one doer stay two entries`() {
        val d = drafts(read("Kamran ne 500 diye aur maine 300 wapas diye"))
        assertTrue(d.toString(), d == listOf(got(500.0, 1), gave(300.0, 1)))
    }

    @Test fun `the asker is kept only when the moving clause points back to him`() {
        for (s in listOf("Kamran ne 500 mange aur maine Aslam ke khate mein 300 diye", "Kamran asked for 500 and I sent Aslam 300",
                "कामरान ने 500 मांगे और मैंने असलम के 300 दिए")) {
            val d = drafts(read(s))
            assertTrue("[$s] $d", d.none { 1L in it.third })
        }
        holds(listOf("Kamran ne 500 mange aur maine usko 300 diye" to gave(300.0, 1)))
    }
}
