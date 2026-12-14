package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The seventh independent review of 14 Dec 2026 (BC-991 to BC-999), on the policy of BC-950: a sentence with both the shop's doer and
 * another man's is never drafted as one entry, and where the words cannot be read safely nothing is drafted (a safe miss beats a wrong
 * draft). The review found doers the policy did not see (typed spellings, the shop's own people, a third man, a doer with no "ne") and
 * "ke liye" read as the verb "liye". Invented names and amounts.
 */
class HudhudSeventhReviewTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "sense.bin not found" }) }

    private val book = listOf("Kamran", "Tahir", "Naeem Khan", "Saleem Butt").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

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

    /** Exactly this one entry. */
    private fun reads(rows: List<Pair<String, Triple<Double, Boolean, List<Long>>>>) {
        val bad = rows.mapNotNull { (s, want) -> drafts(read(s)).let { if (it == listOf(want)) null else "[$s] want $want, got $it ${read(s)}" } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    /** No money drafted at all. */
    private fun nothing(rows: List<String>) {
        val bad = rows.mapNotNull { s -> drafts(read(s)).takeIf { it.isNotEmpty() }?.let { "[$s] wanted no draft, got $it" } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    // BC-991 (C7-1)

    @Test fun `a third man who gave the asker money is not the shop's money`() = nothing(listOf(
        "Kamran ne 500 mange lekin Aslam ne usko 300 diye", "Kamran ne 500 mange magar Aslam ne use 300 de diye",
        "Kamran ne 500 mange lekin bank ne usko 300 diye", "Kamran ne 500 mange lekin munshi ne usko 300 diye",
        "Kamran ne 500 maange lekin Aslam ne unko 300 diye", "Kamran ne 500 mange lekin Aslam ne him 300 diye",
        "Kamran ne 500 mange aur Aslam ne use 300 de diye", "Kamran ne 500 mange, bank ne usko 300 diye",
        "Kamran ko 500 chahiye the, Aslam ne usko 300 diye", "Kamran ne 500 mange, mere bete ne usko 300 diye",
        "کامران نے 500 مانگے لیکن اسلم نے اسے 300 دیے", "कामरान ने 500 मांगे लेकिन असलम ने उसे 300 दिए"
    ))

    @Test fun `the asker is still kept when the shop or he himself moved the money`() = reads(listOf(
        "Kamran ne 500 mange, maine usko 300 diye" to gave(300.0, 1), "Kamran ne 500 mange, usne mujhe 300 diye" to got(300.0, 1),
        "Kamran ne 500 mange lekin Kamran ne 300 diye" to got(300.0, 1)
    ))

    // BC-992 (P-1, P-2)

    @Test fun `typed spellings of the doer's mark and of the shop's doer read one doer rightly`() = reads(listOf(
        "Tahir ny 500 diye" to got(500.0, 2), "Tahir ny 500 liye" to gave(500.0, 2), "Kamran ny mujhe 500 diye" to got(500.0, 1),
        "me ne Kamran ko 500 diye" to gave(500.0, 1), "me ne Kamran se 500 liye" to got(500.0, 1),
        "mainy Kamran ko 500 diye" to gave(500.0, 1), "hum ny Kamran se 500 liye" to got(500.0, 1),
        "मेने कामरान को 500 दिए" to gave(500.0, 1)
    ))

    @Test fun `a mark that may be another word drafts nothing`() = nothing(listOf(
        "Kamran n 500 diye", "Kamran nai 500 diye", "Kamran nain 500 diye", "bank n 500 kaat liye maine Kamran ko bataya"
    ))

    @Test fun `both doers are seen in every typed spelling`() {
        val shop = listOf("me ne", "mainy", "menay", "meney", "mayne", "mny", "mn ne", "ma ne", "hmne", "humny", "hamny", "humnay", "apan ne",
            "main ny", "mai nai", "mein nay", "hum ny", "maine ny")
        val ne = listOf("ny", "nai", "nei", "nain", "nee", "ney")
        val rows = shop.map { "Kamran ne maal diya $it 500 diye" } + ne.map { "Kamran $it maal diya maine 500 diye" } +
            listOf("कामरान ने माल दिया मेने 500 दिये", "Kamran ne 1000 mange menay 500 diye")
        val unseen = rows.filterNot { VoiceEntry.bothDoers(it) }
        assertTrue("not seen as two doers: $unseen", unseen.isEmpty())
        nothing(rows)
    }

    @Test fun `no guess of the recogniser drafts when any guess has both doers`() {
        val bad = listOf(
            listOf("Kamran maal diya maine 500 diye", "Kamran ne maal diya maine 500 diye"),
            listOf("Kamran ko 500 diye", "Kamran ne maal diya maine 500 diye"),
            listOf("Kamran ne maal diya menay 500 diye", "Kamran ne maal diya maine 500 diye")
        ).mapNotNull { c ->
            val (_, a) = Hudhud.understand(c, book, emptyList(), null, emptyList(), null, emptyList())
            drafts(a).takeIf { it.isNotEmpty() }?.let { "$c drafted $it" }
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
        // One doer in every guess still drafts.
        val (_, one) = Hudhud.understand(listOf("Kamran ko 500 diye", "Kamran ko 500 diya"), book, emptyList(), null, emptyList(), null, emptyList())
        assertTrue("$one", drafts(one) == listOf(gave(500.0, 1)))
    }

    // BC-993 (P-3, H7-1)

    @Test fun `ke liye is for and never the verb liye`() = nothing(listOf(
        "Kamran ne khad ke liye 500 mange", "Kamran ne shaadi ke liye 500 mange", "Kamran ne 500 mange khad ke liye",
        "Kamran ne Aslam ke liye 500 mange", "Kamran ne apne liye 500 mange", "Kamran ne 2 din ke liye 500 mange",
        "Kamran ko khad ke liye 500 chahiye", "Kamran khad ke liye 500 maang raha hai", "Kamran ke liye 500 rakhe hain",
        "کامران نے کھاد کے لیے 500 مانگے", "कामरान ने खाद के लिए 500 मांगे"
    ))

    @Test fun `money said beside ke liye keeps its own verb`() = reads(listOf(
        "Kamran ko khad ke liye 500 diye" to gave(500.0, 1), "Kamran ne khad ke liye 500 diye" to got(500.0, 1),
        "Kamran ne 2 din ke liye 500 liye" to gave(500.0, 1), "Kamran ne 500 mang ke liye" to gave(500.0, 1),
        "کامران کو کھاد کے لیے 500 دیے" to gave(500.0, 1), "कामरान को खाद के लिए 500 दिए" to gave(500.0, 1)
    ))

    @Test fun `an asking is never one of two entries and a man asked for is not pointed at`() = nothing(listOf(
        "Kamran ne Aslam ke liye 500 mange aur maine use 300 diye", "Kamran ne bete ke liye 500 mange aur maine use 300 diye",
        "Kamran ne 500 mange Aslam ke liye, maine use 300 diye", "Kamran ne Tahir ke liye 500 mange, maine usko 300 diye"
    ))

    // BC-994 (P-4)

    @Test fun `the shop's own people are the shop`() = reads(listOf(
        "mere bete ne Kamran ko 500 diye" to gave(500.0, 1), "mere bete ne Kamran se 500 liye" to got(500.0, 1),
        "mere bhai ne Kamran ko 500 diye" to gave(500.0, 1), "munshi ne Kamran se 500 wasool kiye" to got(500.0, 1),
        "munshi ne Kamran ko 500 diye" to gave(500.0, 1), "mere mulazim ne Kamran se 500 liye" to got(500.0, 1),
        "larke ne Kamran ko 500 de diye" to gave(500.0, 1), "abbu ne Kamran se 500 liye" to got(500.0, 1),
        "mere partner ne Kamran ko 500 diye" to gave(500.0, 1), "naukar ne Kamran ko 500 diye" to gave(500.0, 1),
        "میرے بیٹے نے کامران کو 500 دیے" to gave(500.0, 1), "मेरे बेटे ने कामरान को 500 दिए" to gave(500.0, 1),
        "منشی نے کامران سے 500 لیے" to got(500.0, 1),
        // The man as the doer, the shop's people as the ones handed it: still his payment.
        "Kamran ne mere bete ko 500 diye" to got(500.0, 1), "Kamran ne munshi ko 500 diye" to got(500.0, 1),
        "Kamran ne raat ko 500 diye" to got(500.0, 1), "Kamran sahab ne 500 diye" to got(500.0, 1)
    ))

    @Test fun `an outsider's money to or from a man of the book is not drafted`() = nothing(listOf(
        "Aslam ne Kamran ko 500 diye", "bank ne Kamran ko 500 diye", "Kamran ne Aslam ko 500 diye", "bhai ne Kamran ko 500 udhaar diye",
        "bete ne Kamran se 500 pakde", "Kamran ke munshi ne Tahir ko 500 diye", "Kamran ne maal diya mere bete ne 500 diye",
        "Kamran ne maal diya munshi ne 500 diye"
    ))

    // BC-995 (P-5)

    @Test fun `a doer said without ne is still a second doer`() {
        val rows = listOf(
            "maine maal diya Kamran 500 de gaya", "maine maal diya Kamran 500 pakra gaya", "maine maal diya Kamran 500 thama gaya",
            "maine maal diya Kamran 500 jama kara gaya", "maine maal diya Kamran 500 chhor gaya", "maine maal diya Kamran 500 de kar gaya",
            "maine Kamran ko maal diya 500 aa gaye", "maine Kamran ko maal diya 500 mil gaye", "maine saman diya Kamran 500 dy gya",
            "Kamran ne maal diya main 500 de aaya", "Kamran ne maal liya main 500 le aaya", "Kamran ne 1000 mange main 500 diye",
            "Kamran ne maal diya mai 500 diye", "Kamran ne 500 bheje Tahir ke haath main le liye", "Kamran maal de gaya maine 500 diye"
        )
        val unseen = rows.filterNot { VoiceEntry.bothDoers(it) }
        assertTrue("not seen as two doers: $unseen", unseen.isEmpty())
        nothing(rows + "Kamran ne 500 diye aur mai 2 bori di")
    }

    @Test fun `main as in is no doer`() = reads(listOf(
        "Kamran ne khate main 500 jama karaye" to got(500.0, 1), "Kamran ne easypaisa se 500 bheje" to got(500.0, 1)
    ))

    // BC-996 (M7-3)

    @Test fun `English but is not the book's Butt`() = reads(listOf(
        "Kamran paid 500 but late" to got(500.0, 1), "Kamran gave 500 but still owes 200" to got(500.0, 1),
        "Kamran asked for 500, but he paid me 300" to got(300.0, 1),
        "Saleem Butt ne 500 diye" to got(500.0, 4), "Butt sahab ne 500 diye" to got(500.0, 4), "but sahab ne 500 diye" to got(500.0, 4),
        "Saleem but ko 500 diye" to gave(500.0, 4)
    ))

    // BC-997 (P-6)

    @Test fun `typed verbs keep their side`() = reads(listOf(
        "Kamran 500 dy gya" to got(500.0, 1), "Kamran 500 ly gya" to gave(500.0, 1), "Kamran ne 500 liay" to gave(500.0, 1),
        "Kamran ne 500 lye" to gave(500.0, 1), "Kamran ny 500 dy diye" to got(500.0, 1), "Kamran ne 500 dia" to got(500.0, 1)
    ))

    // BC-998 (P-8)

    @Test fun `an Indonesian debt note with a word that turns saya round drafts nothing`() {
        nothing(listOf(
            "catat Kamran minta saya bayar utang 500", "catat Kamran suruh saya bayar utang 500", "catat Kamran bilang saya bayar utang 500",
            "catat jangan saya bayar utang Kamran 500", "catat utang Kamran ke saya bayar 500", "catat kalau saya bayar utang 500 ke Kamran",
            "catat saya mau bayar utang 500 ke Kamran", "catat saya belum bayar utang 500 ke Kamran"
        ))
        reads(listOf("catat saya bayar utang 500 ke Kamran" to gave(500.0, 1), "catat kami bayar utang Kamran 500" to gave(500.0, 1)))
    }

    // BC-999 (safe win-back)

    @Test fun `a second doer who only acknowledges keeps the first one's entry`() = reads(listOf(
        "Kamran ne 500 diye maine rakh liye" to got(500.0, 1), "Kamran ne 500 diye maine gin liye" to got(500.0, 1),
        "Kamran ne 500 diye maine raseed de di" to got(500.0, 1), "Kamran ne 500 diye maine raseed kaat di" to got(500.0, 1),
        "Kamran ne 500 diye maine kaha theek hai" to got(500.0, 1), "Kamran ne mujhe 500 diye maine rakh liye" to got(500.0, 1),
        "Kamran ne 500 liye maine dekh liye" to gave(500.0, 1)
    ))

    @Test fun `anything but an acknowledging stays withheld`() = nothing(listOf(
        "Kamran ne 500 diye the maine wapas kar diye", "Kamran ne 500 diye maine 300 wapas diye", "Kamran ne 500 mange maine de diye",
        "Kamran ne 500 diye maine lauta diye", "Kamran ne 500 nahi diye maine dekh liye", "Kamran ne 500 dene hain maine likh liya",
        "Kamran ne 500 mange maine rakh liye", "Kamran ne maal diya maine 500 diye"
    ))
}
