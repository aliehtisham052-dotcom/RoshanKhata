package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The money shapes left after the seventh review (14 Dec 2026, BC-1001 to BC-1004): a figure said as a difference or held back, the
 * speaker's own "aaya" compounds, the Khata microphone's goods side unchecked, and a third person's money to somebody else. The rule of
 * every test: exactly the right draft, or none (a safe miss), never a wrong side, amount or man — in Hudhud's chat and on the Khata
 * screen's microphone ([VoiceEntry.parse] and [KhataMicDraft.agreed], as KhataActivity.readSpoken asks them). Roman Urdu, Urdu and
 * Hindi, English where the shape exists. Invented names and amounts.
 */
class HudhudRemainingShapesTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "sense.bin not found" }) }

    private val book = listOf("Kamran", "Tahir", "Rafiq", "Saleem Butt").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    /** Every entry a reading would draft, priced or not (an unpriced entry still carries a side and a man). */
    private fun drafts(a: Ask): List<Triple<Double, Boolean, List<Long>>> = when (a) {
        is Ask.Entry -> listOf(Triple(a.amount, a.isGiven, a.ids))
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

    /** The microphone as the Khata screen asks it: parse, the man met surely, then the shared check. */
    private fun mic(s: String): KhataMicDraft.Draft {
        val parsed = VoiceEntry.parse(s, book.map { it.name }, null)
        val met = SpokenParties.met(s, book, VoiceEntry.nameWords(s, book.map { it.name }))
        val id = if (met.sure) met.ids.singleOrNull() else null
        return KhataMicDraft.agreed(s, book, parsed.amount?.takeIf { it > 0.0 }, parsed.isGiven, id, null)
    }

    /** The microphone fills neither an amount nor a side. */
    private fun micEmpty(rows: List<String>) {
        val bad = rows.mapNotNull { s -> mic(s).let { d -> if (d.amount == null && (!d.agreed || d.isGiven == null)) null else "[$s] the microphone filled in $d" } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    // BC-1001: a figure said as a difference or held back is no move of that figure.

    private val difference = listOf(
        "Kamran ne 500 kam diye", "Kamran ne 500 zyada diye", "Kamran ne 500 ziada diye", "Kamran ne 500 extra diye", "Kamran ne 500 rupay kam diye",
        "Kamran ne paanch sau kam diye", "Kamran ne 500 se kam diye", "Kamran ne 500 rok liye", "Kamran ne 500 kaat liye", "Kamran ne 500 kaat ke diye",
        "Kamran ne 500 kaat kar diye", "Kamran ne 500 kaat ke baqi de diye", "Kamran ne 500 daba liye", "Kamran ne 500 katoti ki", "Kamran ne 500 cut kiye",
        "Kamran ne 500 rok ke rakhe hain", "Kamran ne 1000 mein se 500 kam diye", "Kamran ne 500 kam liye", "Kamran 500 kam le gaya", "Kamran 500 kam de gaya",
        "maine Kamran ko 500 kam diye", "maine Kamran ko 500 zyada diye", "maine Kamran se 500 kam liye", "maine Kamran ke 500 rok liye",
        "maine Kamran ke 500 kaat liye", "Kamran ke 500 kaat do", "Kamran ke 500 kaat lo",
        // With a joiner: exemption (a) of the two-doer policy drafted both halves as plain moves.
        "Kamran ne 500 kam diye aur maine 300 aur liye", "Kamran ne 500 rok liye aur maine 300 diye", "Kamran ne 500 kaat liye aur maine 300 diye",
        "کامران نے 500 کم دیے", "کامران نے 500 زیادہ دیے", "کامران نے 500 روک لیے", "کامران نے 500 کاٹ لیے", "کامران نے 500 کاٹ کے دیے",
        "कामरान ने 500 कम दिए", "कामरान ने 500 ज़्यादा दिए", "कामरान ने 500 रोक लिए", "कामरान ने 500 काट लिए", "कामरान ने 500 काट के दिए",
        "कामरान ने 500 कम दिए और मैंने 300 और लिए",
        "Kamran paid 500 less", "Kamran paid 500 short", "Kamran paid 500 extra", "I paid Kamran 500 less", "Kamran deducted 500",
        "Kamran withheld 500", "Kamran kept back 500"
    )

    @Test fun `a figure said as a difference or held back drafts nothing`() = nothing(difference)

    @Test fun `the microphone fills nothing for a difference or money held back`() = micEmpty(difference)

    @Test fun `a figure that moved beside a difference word elsewhere still drafts`() = reads(listOf(
        "Kamran ne 500 diye" to got(500.0, 1), "kam se kam 500 diye Kamran ne" to got(500.0, 1), "Kamran ne 500 diye kam se kam" to got(500.0, 1),
        "Kamran ne 500 aur diye" to got(500.0, 1), "Kamran ne 500 diye, 200 kam hain" to got(500.0, 1),
        "Kamran ne 500 diye, kal 200 kam the" to got(500.0, 1), "Kamran ne 500 diye aur 200 kam hain" to got(500.0, 1),
        "Kamran ne 1500 diye jo 500 zyada the" to got(1500.0, 1), "Rafiq ne 700 diye maal kam tha" to got(700.0, 3),
        "Rafiq ne 700 diye, maal 2 bori kam tha" to got(700.0, 3), "रफ़ीक़ ने 700 दिए" to got(700.0, 3), "رفیق نے 700 دیے" to got(700.0, 3)
    ))

    // BC-1002: the speaker's own "aaya" compound — "de aaya" the shop gave, "le aaya" the shop fetched.

    private val aayaWrong = listOf(
        "Kamran ke ghar 500 de aaya", "Kamran ke ghar 500 de aya", "Kamran ke ghar 500 de aayi", "Kamran ke ghar 500 de aaye",
        "Kamran ki dukan pe 500 de aaya", "Kamran ko 500 de aaye", "Kamran bola 500 do main de aaya", "Rafiq ke ghar gaya, 700 de aaya",
        "bank se 500 nikal ke Kamran ko de aaya",
        // A man bare before the compound may be its subject ("he went and gave", or the shop to him): no draft.
        "Kamran 500 de aaya", "Kamran 500 le aaya",
        "کامران کے گھر 500 دے آیا", "कामरान के घर 500 दे आया", "रफ़ीक़ के घर 700 दे आया"
    )

    @Test fun `an aaya compound never drafts the other side`() = nothing(aayaWrong)

    @Test fun `the microphone fills nothing for an aaya compound read on the other side`() = micEmpty(aayaWrong)

    @Test fun `the shop's own aaya compound on its own side still drafts`() = reads(listOf(
        "Kamran ko 500 de aaya" to gave(500.0, 1), "main Kamran ko 500 de aaya" to gave(500.0, 1), "Kamran ko 500 de ke aaya" to gave(500.0, 1),
        "Kamran ko 500 dekar aaya" to gave(500.0, 1), "Kamran ko 500 de aaya hun" to gave(500.0, 1), "Kamran se 500 le aaya" to got(500.0, 1),
        "Kamran ke ghar se 500 le aaya" to got(500.0, 1), "main Kamran se 500 le aaya" to got(500.0, 1), "Rafiq ke ghar gaya 700 le aaya" to got(700.0, 3),
        "رفیق کو 700 دے آیا" to gave(700.0, 3),
        // BC-1420 (16 Dec 2026): the Hindi says what the Urdu says.
        "रफ़ीक़ को 700 दे आया" to gave(700.0, 3)
    ))

    // BC-1003: the microphone's side with no figure (goods with no price) is checked against Hudhud's reading.

    @Test fun `the microphone sets no side for goods Hudhud withholds`() = micEmpty(listOf(
        "Kamran n 2 bori urea li", "Aslam ne Kamran ko 2 bori urea di", "Kamran ne Aslam ko 2 bori urea di", "bank ne Kamran ko 2 bori di",
        "Kamran ne maal diya main 2 bori de aaya", "Kamran ne 2 bori mangi, usne Aslam ko 2 bori di", "Kamran ne 2 bori kam di"
    ))

    @Test fun `the microphone keeps the side of goods Hudhud reads alike`() {
        val rows = listOf("maine Kamran ko 2 bori urea di" to true, "mere bete ne Kamran ko 2 bori di" to true, "Kamran ne 2 bori di" to false)
        val bad = rows.mapNotNull { (s, side) -> mic(s).let { d -> if (d.amount == null && d.agreed && d.isGiven == side) null else "[$s] want side $side, got $d" } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun `the microphone still fills a plain entry`() {
        // ("Kamran ko 500 de aaya": the screen's own reader says no side, so the amount alone is filled.)
        val rows = listOf("Kamran ne 500 diye" to false, "maine Kamran ko 500 diye" to true, "Kamran ko 500 de aaya" to null)
        val bad = rows.mapNotNull { (s, side) -> mic(s).let { d -> if (d.amount == 500.0 && d.agreed && d.isGiven == side) null else "[$s] want 500 $side, got $d" } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    // BC-1004: a third person ("usne", "us ne", "he") handing money to or taking it from somebody who is not the shop.

    private val thirdsMoney = listOf(
        "Kamran ne 500 mange, usne Aslam ko 300 diye", "Kamran ne 500 mange aur usne Aslam ko 300 diye", "Kamran ne 500 mange phir usne Aslam ko 300 de diye",
        "Kamran ne 500 mange, unhone Aslam ko 300 diye", "Kamran ne 500 mange, unhon ne Aslam ko 300 diye", "Kamran ne 500 mange, usne Aslam se 300 liye",
        "Kamran ne 500 mange, usne Aslam se 300 le liye", "Kamran aaya, usne Aslam ko 300 diye", "Rafiq aaya tha, usne apne bhai ko 700 diye",
        "usne Aslam ko 300 diye", "us ne Aslam ko 300 diye",
        "کامران نے 500 مانگے، اس نے اسلم کو 300 دیے", "اس نے اسلم سے 300 لیے", "कामरान ने 500 मांगे, उसने असलम को 300 दिए", "उसने असलम से 300 लिए",
        "Kamran asked for 500, he paid Aslam 300", "Kamran asked for 500 and he gave Aslam 300", "Kamran ne 500 mange aur he got 300 from Aslam"
    )

    @Test fun `a third person's money to somebody else drafts nothing`() = nothing(thirdsMoney)

    @Test fun `the microphone fills nothing for a third person's money to somebody else`() = micEmpty(thirdsMoney)

    @Test fun `a third person paying the shop still drafts`() = reads(listOf(
        "Kamran ne 500 mange, usne mujhe 300 diye" to got(300.0, 1), "Kamran ne 500 mange, usne 300 diye" to got(300.0, 1),
        "Kamran ne 500 mange, usne mujh ko 300 diye" to got(300.0, 1), "Kamran ne 500 mange, usne dukan pe 300 diye" to got(300.0, 1),
        "Kamran aaya, usne mujhe 300 diye" to got(300.0, 1), "Rafiq aaya tha usne 700 diye" to got(700.0, 3),
        "usne Kamran ke khate mein 500 jama kiye" to got(500.0, 1), "Kamran came and he paid 500 cash" to got(500.0, 1),
        "Kamran sent 500 but I did not receive the stock he paid for" to got(500.0, 1), "I gave Kamran 500 for the stock he sent to us" to gave(500.0, 1)
    ))
}
