package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The third independent review of 14 Dec 2026 (BC-947): the BC-942 rules flipped a customer's payment when the shop did a second,
 * non-money thing ("maine raseed di"), drafted a refusal as money given ("maine mana kar diya"), drafted money said never to have come,
 * and read "maal milne par 500 dene hain" as the shop's to get. Every row held to side, amount and man; a refusal or money not come is
 * no entry. Invented names and amounts.
 */
class HudhudThirdReviewTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "sense.bin not found" }) }

    private val book = listOf("Kamran", "Tahir", "Bilal").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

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

    private fun none(vararg said: String) {
        val bad = said.mapNotNull { s -> drafts(read(s)).takeIf { it.isNotEmpty() }?.let { "[$s] drafted $it" } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun `the man paid and the shop did something else is the shop getting`() = holds(listOf(
        "Kamran ne 500 diye maine raseed di" to got(500.0, 1), "Kamran ne 500 diye to maine maal diya" to got(500.0, 1),
        "Kamran ne 500 diye maine 2 bori di" to got(500.0, 1), "Kamran ne 500 diye maine khata saaf kar diya" to got(500.0, 1),
        "Kamran ne 500 jama karaye maine entry kar di" to got(500.0, 1), "Kamran ne 500 diye hum ne maal bhej diya" to got(500.0, 1),
        "Kamran ne 500 diye jo maine mange the" to got(500.0, 1), "maine mange to Kamran ne 500 diye" to got(500.0, 1)
    ))

    @Test fun `asked and the shop gave in its own clause is the shop giving, never getting`() = holds(listOf(
        "Kamran ne 1000 mange maine 500 diye" to gave(500.0, 1), "Kamran ne 500 mange to maine 300 diye" to gave(300.0, 1)
    ))

    @Test fun `asked and refused is no entry`() = none(
        "Kamran ne 500 mange, maine mana kar diya", "Kamran ko 500 chahiye the, maine mana kar diya", "Kamran ne 500 mange, maine taal diya",
        "Kamran ne 500 maange, maine kal ka time diya", "Kamran ne 500 mange, maine phone kaat diya", "Kamran asked for 500, gave him nothing",
        "Kamran ne 500 mange maine mana kar diya", "Kamran ne 500 mange maine taal diya"
    )

    @Test fun `asked, with no doer for the later figure, is never the asker paying`() {
        for (s in listOf("Kamran ne 500 mange the kal, aaj 500 diye", "Kamran ne 1000 mange 500 diye")) {
            val d = drafts(read(s))
            assertTrue("[$s] $d", d.none { !it.second })
        }
    }

    @Test fun `money said not to have come is no entry`() = none(
        "Kamran paid 500 but I have not received it", "Kamran gave 500 but I did not receive it", "Kamran paid 500, not received",
        "Kamran sent 500 back but I did not receive it", "Kamran sent the rest 500, not received", "Kamran sent 500 but I did not receive it"
    )

    @Test fun `something else not come keeps the payment`() = holds(listOf(
        "Kamran ne 500 diye, maal nahi mila" to got(500.0, 1), "Kamran paid 500 but goods not received" to got(500.0, 1),
        "Kamran ne 500 diye baqi nahi mile" to got(500.0, 1), "Kamran ko 500 diye, wapas nahi mile" to gave(500.0, 1)
    ))

    @Test fun `a paper sent with its figure in the next clause is no money`() = none(
        "Kamran ko bill bheja, 500 ka", "I sent Kamran an invoice, 500", "I sent Kamran the statement, 500 due"
    )

    @Test fun `money sent for a bill and a receipt sent beside money stay money`() = holds(listOf(
        "Kamran ne bill ke 500 bhej diye" to got(500.0, 1), "Kamran ne 500 bheje aur receipt bhi bheji" to got(500.0, 1),
        "I sent Kamran 500 for the bill" to gave(500.0, 1)
    ))

    // BC-950 (the sixth review): the asker is lent only when the clause that moved money points back to him; else the owner is asked whose.
    @Test fun `the man of the asking half stays with the half that moved money only when it points back to him`() = holds(listOf(
        "Kamran demanded 500 and I paid 500" to Triple(500.0, true, emptyList()), "Kamran ne 1000 mange, maine 500 diye" to Triple(500.0, true, emptyList()),
        "Kamran demanded 500 and I paid him 500" to gave(500.0, 1), "Kamran ne 1000 mange, maine usko 500 diye" to gave(500.0, 1)
    ))

    @Test fun `milne as a time clause beside a giving is the shop's to give`() {
        for (s in listOf("maal milne par mujhe 500 dene hain", "mujhe paise milne par kitne dene hain")) {
            val r = read(s).toString()
            assertTrue("[$s] $r", "TO_GET" !in r)
        }
    }

    @Test fun `the shop's own debt noted in Indonesian is no credit given`() = none(
        "catat utang toko 75000 untuk Naeem Khan", "catat utang 75000 untuk dibayar ke Naeem Khan", "catat cicilan utang 75000 untuk Naeem Khan"
    )
}
