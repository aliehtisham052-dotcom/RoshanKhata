package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The fourth independent review of 14 Dec 2026 (BC-948): with the third review's rules removed, "Kamran ne maal diya maine 500 diye" read
 * the man's "ne" as the doer of the shop's payment; the asker's man was lent to a half naming somebody else; an Indonesian debt note
 * drafted when the man is in the book; "jinhone dene hain unse kitna milna hai" turned to the shop's to give. Each row is held to side,
 * amount and man; what the words cannot tell drafts nothing. Invented names and amounts.
 */
class HudhudFourthReviewTest {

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

    private fun none(vararg said: String) {
        val bad = said.mapNotNull { s -> drafts(read(s)).takeIf { it.isNotEmpty() }?.let { "[$s] drafted $it" } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun `the doer nearest the figure's own verb decides`() = holds(listOf(
        "Kamran ne maal diya maine 500 diye" to gave(500.0, 1), "Kamran ne maal diya, maine 500 diye" to gave(500.0, 1),
        "Kamran ne maal diya tha maine aaj 500 de diye" to gave(500.0, 1), "Kamran ne maal liya maine 500 liye" to got(500.0, 1),
        "Kamran ne 500 bheje maine wasool kiye" to got(500.0, 1), "Kamran ne spray li aur maine 500 wasool kiye" to got(500.0, 1),
        "Kamran ne 500 diye maine raseed di" to got(500.0, 1), "Kamran ne 500 diye maine 2 bori di" to got(500.0, 1),
        "Kamran ne 500 ada kiye maine bill de diya" to got(500.0, 1)
    ))

    @Test fun `his words reported with the shop's maine draft nothing`() = none(
        "Kamran ne kaha maine 500 de diye", "Kamran ne kaha ke maine 500 diye the", "Kamran ne bola maine 500 bhej diye"
    )

    @Test fun `asked, then the shop gave, is the shop giving`() = holds(listOf(
        "Kamran ne bola paise do maine 500 de diye" to gave(500.0, 1), "Kamran ne 1000 mange aur maine 300 diye" to Triple(300.0, true, emptyList()) /* BC-950: no word points back to him: asked whose */
    ))

    @Test fun `the asker is never lent to a half that names somebody else`() {
        for (s in listOf("Kamran ne 1000 mange aur maine Aslam ko 300 diye", "Kamran ne 500 mange aur maine mazdoor ko 300 diye",
                "Kamran ne 1000 mange aur Aslam ne 300 diye", "Kamran asked for 500 and I paid Aslam 300")) {
            val d = drafts(read(s))
            assertTrue("[$s] $d", d.none { 1L in it.third })
        }
    }

    @Test fun `an Indonesian debt note whose side is not said drafts nothing, the man in the book`() = none(
        "catat pembayaran utang 75000 untuk Naeem Khan", "catat pelunasan utang 75000 untuk Naeem Khan", "catat utang toko 75000 untuk Naeem Khan",
        "catat utang 75000 untuk dibayar ke Naeem Khan", "catat utang 75000 untuk Naeem Khan sudah lunas"
    )

    @Test fun `money still to come with a giving word nearby is the shop's to get`() {
        for (s in listOf("jinhone dene hain unse kitna paisa milna hai", "udhaar dena band hai, mujhe kitne paise milne hain",
                "mujhe market se kitna paisa milna hai dena nahi")) {
            val r = read(s).toString()
            assertTrue("[$s] $r", "TO_GIVE" !in r)
        }
    }

    @Test fun `something else not received, named before or after, keeps the payment`() = holds(listOf(
        "Kamran ne 500 diye lekin maal abhi tak nahi mila" to got(500.0, 1), "Kamran ne 500 diye, usko maal abhi tak nahi mila" to got(500.0, 1),
        "Kamran paid 500, did not receive the goods" to got(500.0, 1), "Kamran paid 500, rest not received" to got(500.0, 1),
        "Kamran ne 500 diye, change nahi mila" to got(500.0, 1)
    ))

    @Test fun `the money itself not received still drafts nothing`() = none(
        "Kamran paid 500 but I have not received it", "Kamran ne 500 bheje par nahi mile", "Kamran sent the rest 500, not received"
    )

    @Test fun `money the shop holds back, said before dabaya hai, is the shop's to give`() {
        val r = read("maine logon ka kitna paisa dabaya hai").toString()
        assertTrue(r, "TO_GIVE" in r)
    }

    @Test fun `the shop's own till in Bengali is not money owed to it`() {
        val r = read("আমার দোকানের কত টাকা বাজারে পড়ে আছে").toString()
        assertTrue(r, "TO_GIVE" !in r)
    }
}
