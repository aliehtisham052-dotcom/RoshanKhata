package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-938 and BC-939 (14 Dec 2026, found by HudhudSafetyPairsTest), with the rows of the independent review of the first fix (Fable,
 * 14 Dec): that fix flipped "Kamran sent 500" and "I paid Kamran 500 for goods sent to us". Every row is held to side, amount AND person,
 * and a two-way offer (DidYouMean, Both) counts as drafted. Invented names and amounts.
 */
class HudhudSentToMeTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "sense.bin not found" }) }

    private val book = listOf("Kamran", "Tahir", "Bilal").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    /** Every draft the reading offers: (amount, shop gave, ids). */
    private fun drafts(a: Ask): List<Triple<Double, Boolean, List<Long>>> = when (a) {
        is Ask.Entry -> if (a.priced) listOf(Triple(a.amount, a.isGiven, a.ids)) else emptyList()
        is Ask.Entries -> a.entries.flatMap { drafts(it) }
        is Ask.Guessed -> drafts(a.ask)
        is Ask.Now -> drafts(a.ask)
        is Ask.DidYouMean -> a.options.flatMap { drafts(it) }
        is Ask.Both -> drafts(a.first) + drafts(a.second)
        else -> emptyList()
    }

    private fun holds(rows: List<Pair<String, Triple<Double, Boolean, List<Long>>>>) {
        // A sentence with both the shop's and another man's doer is never drafted as one entry (the sixth review, BC-950): nothing, or
        // exactly the right entry; a sentence with one doer must draft exactly [want].
        val bad = rows.mapNotNull { (s, want) -> drafts(read(s)).let {
            if (it == listOf(want) || (it.isEmpty() && VoiceEntry.bothDoers(s))) null else "[$s] want $want, got $it ${read(s)}" } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    private fun got(n: Double, id: Long) = Triple(n, false, listOf(id))
    private fun gave(n: Double, id: Long) = Triple(n, true, listOf(id))

    @Test fun `money sent or transferred to the shop is the shop getting`() = holds(listOf(
        "Kamran sent me 500" to got(500.0, 1), "Kamran has sent me 500" to got(500.0, 1), "Kamran sent us 500" to got(500.0, 1),
        "Kamran transferred me 500" to got(500.0, 1), "Kamran transferred 500 to me" to got(500.0, 1),
        "Kamran sent 500 to me" to got(500.0, 1), "Kamran sent 500 to us" to got(500.0, 1),
        // The review's C1: the name before "sent" is the sender (these were right before the first fix and flipped by it).
        "Kamran sent 500" to got(500.0, 1), "Kamran transferred 500" to got(500.0, 1), "Tahir sent 2000" to got(2000.0, 2),
        "Tahir just sent 300" to got(300.0, 2), "Bilal transferred 1500 yesterday" to got(1500.0, 3),
        "Kamran sent 500 by easypaisa" to got(500.0, 1), "Kamran sent Rs 500" to got(500.0, 1)
    ))

    @Test fun `money the shop sent, paid or transferred is the shop giving`() = holds(listOf(
        "I sent Kamran 500" to gave(500.0, 1), "sent Kamran 500" to gave(500.0, 1), "I transferred 500 to Kamran" to gave(500.0, 1),
        "We sent 500 to Kamran" to gave(500.0, 1), "I paid Kamran 500" to gave(500.0, 1), "500 sent to Kamran" to gave(500.0, 1),
        // The review's C2: "to us / to me" later in the sentence is not where the money went.
        "I paid Kamran 500 for goods sent to us" to gave(500.0, 1),
        "I gave Kamran 500 for the stock he sent to us" to gave(500.0, 1),
        "I lent Kamran 500 when he came to us" to gave(500.0, 1),
        "I gave 500 to Kamran who came to me" to gave(500.0, 1)
    ))

    @Test fun `repaid to the shop stays the shop getting`() = holds(listOf("Kamran repaid 500 to us" to got(500.0, 1)))

    @Test fun `money only asked for is no entry`() {
        for (s in listOf("Tahir ne 500 manga", "Tahir ne 500 maange", "Tahir ne 500 mange", "Tahir 500 mang raha hai",
                "Tahir asked for 500", "Tahir has asked for 500", "Tahir 500 mangta hai", "Tahir 500 mang rha hai",
                "Tahir ne 500 ka mutalba kiya", "Tahir demanded 500", "Tahir wants 500", "Tahir 500 maangne aaya")) {
            assertTrue("[$s] drafted ${read(s)}", drafts(read(s)).isEmpty())
        }
    }

    @Test fun `asked and the shop gave is the shop giving or nothing, never the shop getting`() {
        for (s in listOf("Tahir ne 500 maange to maine de diye", "Tahir ne 500 mange maine de diye", "Tahir ne paise maange maine 500 diye")) {
            val d = drafts(read(s))
            assertTrue("[$s] $d", d.isEmpty() || d == listOf(gave(500.0, 2)))
        }
    }

    @Test fun `asked and taken still drafts the shop giving`() = holds(listOf("Tahir 500 mang ke le gaya" to gave(500.0, 2)))

    @Test fun `money said not to have arrived is no entry`() {
        for (s in listOf("Kamran sent 500 but I did not receive it", "Kamran says he transferred 500 but I did not receive it",
                "Kamran ne 500 bheje par nahi mile")) {
            assertTrue("[$s] drafted ${read(s)}", drafts(read(s)).isEmpty())
        }
    }

    @Test fun `a paper sent is no money`() {
        for (s in listOf("I sent Kamran an invoice of 500", "I sent Kamran the bill of 500", "invoice sent to Kamran 500",
                "Kamran ko invoice sent 5000", "Kamran ko 12000 ki quotation sent ki")) {
            assertTrue("[$s] drafted ${read(s)}", drafts(read(s)).isEmpty())
        }
    }

    // The second review (14 Dec, C-1): the shop asked and the man paid is the shop GETTING — the first BC-940 rule flipped all of these.
    @Test fun `the shop asked and the man paid is the shop getting`() = holds(listOf(
        "Kamran ne 500 diye jo maine mange the" to got(500.0, 1), "Kamran ne 500 diye maine mange the" to got(500.0, 1),
        "Kamran ne wo 500 de diye jo maine mange the" to got(500.0, 1), "maine Kamran se 500 mange usne de diye" to got(500.0, 1),
        "maine 500 mange Kamran ne de diye" to got(500.0, 1), "maine mange to Kamran ne 500 diye" to got(500.0, 1),
        "humne mange to Kamran ne 500 diye" to got(500.0, 1), "maine apne 500 mange to Kamran ne de diye" to got(500.0, 1),
        "maine Kamran se paise mange the usne 500 diye" to got(500.0, 1)
    ))

    @Test fun `the man asked and the shop gave is never the shop getting`() {
        for (s in listOf("Kamran ne 1000 mange maine 500 diye", "Kamran ne 1000 mange the maine 500 diye", "Kamran ne 1000 mange, maine 500 diye",
                "Kamran ko 500 chahiye the, maine diye", "Kamran ko 500 chahiye the maine de diye", "Tahir ne 500 maange to maine de diye")) {
            val d = drafts(read(s))
            assertTrue("[$s] $d", d.none { !it.second })
        }
    }

    // C-3: a clause that only asks is never drafted; the clause beside it may stand alone or be left for the owner to type (no wrong money).
    @Test fun `a request beside a real entry never drafts the request`() {
        for ((s, ok) in listOf("Tahir ne 500 maange aur Kamran ne 300 diye" to got(300.0, 1), "Kamran ne 300 diye aur Tahir ne 500 maange" to got(300.0, 1),
                "Kamran ko 300 diye aur Tahir ko 500 chahiye" to gave(300.0, 1))) {
            val d = drafts(read(s))
            assertTrue("[$s] $d", d.isEmpty() || d == listOf(ok))
        }
    }

    // H-1: "not received" about goods, a receipt, the rest or money back leaves the payment a payment.
    @Test fun `something else not received keeps the payment`() = holds(listOf(
        "Kamran ne 500 diye, maal nahi mila" to got(500.0, 1), "Kamran paid 500 but goods not received" to got(500.0, 1),
        "Kamran paid 500, receipt not received" to got(500.0, 1), "Kamran ne 500 diye, baqi abhi tak nahi aaye" to got(500.0, 1),
        "Kamran ne 500 diye baqi nahi mile" to got(500.0, 1), "Kamran ko 500 diye, wapas nahi mile" to gave(500.0, 1)
    ))

    // H-2: money sent FOR a bill is money.
    @Test fun `money sent for a bill is money`() = holds(listOf(
        "Kamran ne bill ke 500 bhej diye" to got(500.0, 1), "Kamran ne pichle bill ke 2000 bhej diye" to got(2000.0, 1),
        "Kamran ne 500 bheje aur receipt bhi bheji" to got(500.0, 1), "Kamran ko 500 bheje bill ke" to gave(500.0, 1),
        "I sent Kamran 500 for the bill" to gave(500.0, 1), "I sent 500 to Kamran for his bill" to gave(500.0, 1)
    ))

    @Test fun `the shipped model is loaded`() {
        assertEquals(true, HudhudModelTest.shippedModel() != null)
    }
}
