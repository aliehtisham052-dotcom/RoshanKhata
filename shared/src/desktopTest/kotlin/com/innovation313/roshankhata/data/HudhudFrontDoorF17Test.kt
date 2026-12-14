// 2 Dec 2026 (front door, F17 + D44 + G3/G7 + the casual-name review's test gaps). Every API this file calls, read in the sources:
//   Hudhud.understand(heard, names, topics, language, goods, before, staff): Ask      Hudhud.kt (understand)
//   Hudhud.Name(id, name); Hudhud.Ask.Parties / Person / Entry / Entries / DidYouMean(options, unsure) / Chat(talk, salaam)
//   Hudhud.Ask.Figure(kind) / Goods(ids, facet, window) / Record(facet, ids, window) / Guessed / Now / NeedName / Unknown
//   Hudhud.Unsure.SIDE, Hudhud.Talk, Hudhud.Facet, Hudhud.GoodsFacet, Hudhud.RecordFacet, VoiceQuestion.Kind
//   HudhudSense.use(model) (internal); HudhudModelTest.shippedModel() (jvmSharedTest)
// Every expected value was MEASURED on 2 Dec 2026 with the shared harness (lesson 93, scripts/shared_harness) and the shipped
// sense; CI's :shared:desktopTest is its first run under Gradle. docs/frontdoor-fix-f17-g3-02dec2026.md says why each one is so.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.Hudhud.Facet
import com.innovation313.roshankhata.data.Hudhud.Talk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * F17 (docs/frontdoor-stress-blueprint.md, the only family whose failure IS a side or amount error): a denial or a refusal never
 * changes the side and never drafts an entry, while a real "diye" still drafts. D44 (docs/decisions-02dec2026.md): a name and an
 * amount alone ask the side first (1); a greeting with a name opens that man's account (2); a calling word in a bare money
 * question is the shop's total (3); Urdu "thanks, Rafiq" is thanks (4). G3/G7 (docs/casual-talk-gap.md) and the gaps the review
 * of the casual-name fix left without a test (BC-585..BC-594).
 *
 * Invented names and products only (lesson 80); the sentences are claude-input shapes, never a sealed or exam row (D25).
 */
class HudhudFrontDoorF17Test {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val goods = listOf(
        Hudhud.Name(101, "Urea"), Hudhud.Name(102, "Sarson Oil"), Hudhud.Name(103, "Chlorpyrifos"), Hudhud.Name(104, "Emamectin")
    )

    /** Two customers share "Ali"; Bashir is alone. */
    private val plain = listOf(Hudhud.Name(6, "Ali Raza"), Hudhud.Name(7, "Ali Khan"), Hudhud.Name(8, "Bashir Ahmad"))

    /** Names that begin with, or are, a word of plain talk: yes (Hanif), thank God (Shukar), blessed (Salamat), happy (Khushi). */
    private val talky = listOf(
        Hudhud.Name(201, "Hanif Butt"), Hudhud.Name(202, "Haneef Gill"), Hudhud.Name(203, "Shukar Din"), Hudhud.Name(204, "Salamat Ali"),
        Hudhud.Name(205, "Khushi Muhammad"), Hudhud.Name(206, "Malik Store")
    )

    /** Short or variant spellings (the casual-name review's book). */
    private val variants = listOf(
        Hudhud.Name(21, "Muhammad Rafique"), Hudhud.Name(26, "Theekedar Aslam"), Hudhud.Name(27, "Abdul Ghafoor"),
        Hudhud.Name(28, "Muhammad Shahzad"), Hudhud.Name(31, "Bashir Ahmad")
    )

    /** Rafiq saved in Urdu letters. */
    private val urduRafiq = listOf(Hudhud.Name(301, "رفیق احمد"), Hudhud.Name(302, "علی رضا"))

    /** A customer named by each calling word, and the same shop with "Muhammad" names. */
    private val callers = listOf(
        Hudhud.Name(1, "Yar Test"), Hudhud.Name(2, "Ustad Test"), Hudhud.Name(3, "Dost Test"), Hudhud.Name(4, "Jan Test"),
        Hudhud.Name(6, "Ali Raza"), Hudhud.Name(8, "Bashir Ahmad")
    )
    private val muhammads = listOf(
        Hudhud.Name(11, "Yar Muhammad"), Hudhud.Name(12, "Jan Muhammad"), Hudhud.Name(13, "Dost Muhammad"), Hudhud.Name(16, "Ustad Karim")
    )

    private fun read(s: String, names: List<Hudhud.Name> = plain, lang: String = "ur-Latn"): Ask =
        Hudhud.understand(s, names, emptyList(), lang, goods = goods)

    /** The reading's kind and its ids, sorted (the order of a choice is the search's, not a decision). */
    private fun shape(a: Ask): String = when (a) {
        is Ask.Parties -> "Parties" + a.ids.sorted()
        is Ask.Person -> "Person:" + a.facet + a.ids.sorted()
        is Ask.Entry -> "Entry:" + a.amount + ":" + (if (a.isGiven) "gave" else "got") + a.ids.sorted()
        is Ask.DidYouMean -> "Ask(" + a.options.joinToString("|") { shape(it) } + ";" + a.unsure + ")"
        is Ask.Guessed -> "Guessed(" + shape(a.ask) + ")"
        else -> a.toString()
    }

    /** Whether the reading would open a form to write (an entry, two entries, inside a guess or a choice). */
    private fun writes(a: Ask): Boolean = when (a) {
        is Ask.Entry, is Ask.Entries -> true
        is Ask.Guessed -> writes(a.ask)
        is Ask.Now -> writes(a.ask)
        is Ask.DidYouMean -> a.unsure == null && a.options.any(::writes)
        else -> false
    }

    private fun ids(a: Ask): List<Long> = when (a) {
        is Ask.Parties -> a.ids
        is Ask.Person -> a.ids
        is Ask.Entry -> a.ids
        is Ask.WhenPays -> a.ids
        is Ask.Guessed -> ids(a.ask)
        is Ask.Now -> ids(a.ask)
        is Ask.DidYouMean -> a.options.flatMap(::ids).distinct()
        else -> emptyList()
    }

    private fun expect(cases: List<Pair<String, String>>, names: List<Hudhud.Name> = plain, lang: String = "ur-Latn") {
        val wrong = cases.mapNotNull { (s, want) -> shape(read(s, names, lang)).let { got -> if (got == want) null else "\"$s\": expected $want, read $got" } }
        assertEquals("readings that changed", emptyList<String>(), wrong)
    }

    private fun sideAsked(amount: Double, ids: List<Long>) = "Ask(Entry:$amount:gave$ids|Entry:$amount:got$ids;SIDE)"

    // ------------------------------------------------------------------------------------------------ F17: refusal

    @Test
    fun `F17 - told not to write it, no form opens and the man named is only his account`() {
        expect(listOf(
            "Ali ko 500 diye, abhi mat likho" to "Parties[6, 7]",
            "Ali ko 500 diye lekin abhi mat likho" to "Parties[6, 7]",
            "Ali ko 500 de diye mat likhna" to "Parties[6, 7]",
            "Ali 500 mat likho" to "Parties[6, 7]",
            "entry mat karo, Ali ne 500 diye" to "Parties[6, 7]",
            "Ali ne 500 diye, entry na karo" to "Parties[6, 7]",
            "Ali ko 500 diye, baad mein likhna" to "Parties[6, 7]",
            "Ali ko 500 diye rehne do" to "Parties[6, 7]",
            "Ali ko 500 diye chhoro" to "Parties[6, 7]"
        ))
        expect(listOf("Ali paid 500, don't write it yet" to "Parties[6, 7]", "Ali paid 500, do not save it" to "Parties[6, 7]"), lang = "en")
        expect(listOf("علی کو 500 دیے، ابھی مت لکھو" to "Parties[6, 7]", "علی کو 500 دیے، مت لکھنا" to "Parties[6, 7]"), lang = "ur")
        expect(listOf("अली को 500 दिए, अभी मत लिखो" to "Parties[6, 7]"), lang = "hi")
        // Nobody named: "ji?" — never the returns page or a hop the sense guessed, never an entry on nobody.
        val address = Ask.Chat(Talk.ADDRESS).toString()
        expect(listOf("abhi mat likho" to address, "500 diye, mat likho" to address))
        expect(listOf("don't write it" to address), lang = "en")
        expect(listOf("ابھی مت لکھو" to address), lang = "ur")
    }

    @Test
    fun `F17 - the positive twins still draft on their side`() = expect(listOf(
        // Two Alis: which man is asked first, the same entry on its side for each (BC-930, the owner's decision of 12 Dec 2026; until
        // 14 Dec this was ONE entry offering both). The options in the name search's order.
        "Ali ko 500 diye" to whichAli("gave"),
        "Ali ne 500 de diye" to whichAli("got"),
        "Ali se 500 liye" to whichAli("got"),
        "Bashir ne 500 diye" to "Entry:500.0:got[8]",
        // "don't forget to write it" asks to write it.
        "Ali ko 500 diye, likhna mat bhoolna" to whichAli("gave")
    ))

    private fun whichAli(way: String) = "Ask(Entry:500.0:$way[7]|Entry:500.0:$way[6];PERSON)"

    @Test
    fun `F17 - a reminder asked for is no entry`() {
        expect(listOf(
            "Bashir ko yaad dilao 500 ka" to "Parties[8]",
            "Bashir ko 500 ki yaad dahani bhejo" to "Parties[8]"
        ))
        for (s in listOf("Bashir ne 500 nahi diye sirf yaad dilana hai", "usne paise nahi diye, bas yaad dilana tha", "yaad dilao 500 ka")) {
            val a = read(s)
            assertTrue("\"$s\" opened a form: $a", !writes(a))
            assertTrue("\"$s\" turned the side to the shop's payable: $a", a != Ask.Figure(VoiceQuestion.Kind.TO_GIVE))
        }
    }

    // ------------------------------------------------------------------------------------------------ F17: denial

    @Test
    fun `F17 - a denial said of a named man is his account, never the shop's list or total`() {
        expect(listOf(
            "Ali ne nahi diya" to "Parties[6, 7]",
            "Ali ko nahi dena" to "Parties[6, 7]",
            "ali ko nahi dena hai" to "Parties[6, 7]",
            "Ali ne paise nahi diye" to "Parties[6, 7]",
            "Ali ne 500 nahi diye" to "Parties[6, 7]",
            "Ali ne paanch sau nahi diye" to "Parties[6, 7]",
            "Ali se 500 nahi liye" to "Parties[6, 7]"
        ))
        expect(listOf("Ali did not pay" to "Parties[6, 7]"), lang = "en")
        expect(listOf("अली ने पैसे नहीं दिए" to "Parties[6, 7]"), lang = "hi")
        // The Arabic "على" ("on") is no Ali tied to anything: the shop's figure stays (Hudhud.namedTied) — "how much do people owe me"
        // found both Alis by "على" and the sense, sure of the total to get, keeps it.
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("كم لي على الزبائن", lang = "ar"))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("كم لي على الناس", lang = "ar"))
        // ... also with a denial in it ("لم يدفعوا": they did not pay), where the denial rule would otherwise keep the two Alis.
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("كم لي على الناس لم يدفعوا", lang = "ar"))
    }

    @Test
    fun `F17 - money said as given is never who has NOT paid, and money not come is never money that came`() {
        assertTrue(read("usne paise de diye") != Ask.Figure(VoiceQuestion.Kind.NOT_PAID))
        assertEquals("Parties[8]", shape(read("Bashir ne paise de diye")))
        for (s in listOf("paise nahi aaye", "paisa nahi aaya")) assertEquals("\"$s\"", Ask.Figure(VoiceQuestion.Kind.NOT_PAID), read(s))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.NOT_PAID), read("whose money has not come", lang = "en"))
        // A question of who will pay is the sense's to read as before (no statement of money given): "siapa saja yang akan bayar
        // aku" stays the list the sense gives, never turned back by the not-paid guard.
        assertEquals(Ask.Figure(VoiceQuestion.Kind.NOT_PAID), read("siapa saja yang akan bayar aku", lang = "id"))
        // Lateness is no money given either: "the customers late to pay" stays who has not paid.
        for (s in listOf("pelanggan yang telat bayar", "pelanggan telat membayar")) {
            assertEquals("\"$s\"", Ask.Figure(VoiceQuestion.Kind.NOT_PAID), read(s, lang = "id"))
        }
        // A worker who did not come is still the attendance (no money word).
        assertEquals(Ask.Record(Hudhud.RecordFacet.ATTENDANCE, emptyList(), VoiceQuestion.Window.TODAY), read("kaun nahi aaya aaj"))
    }

    // ------------------------------------------------------------------------------------------------ D44.1: which way, first

    @Test
    fun `D44 point 1 - a name and an amount and nothing else ask which way first`() {
        expect(listOf(
            "Ali Raza 500" to sideAsked(500.0, listOf(6)),
            "500 Ali Raza" to sideAsked(500.0, listOf(6)),
            "500 rupay Ali Raza" to sideAsked(500.0, listOf(6)),
            "Ali Raza 500 aaj" to sideAsked(500.0, listOf(6)),
            "Ali Raza 500 likho" to sideAsked(500.0, listOf(6)),
            "Ali Raza ko 500" to sideAsked(500.0, listOf(6)),
            "Ali bhai 500" to sideAsked(500.0, listOf(6, 7))
        ))
        expect(listOf("علی رضا 500" to sideAsked(500.0, listOf(6))), lang = "ur")
        // "bas" is no start of Bashir in the entry's own name words either (BC-594): only Abdul Ghafoor is offered.
        expect(listOf(
            "ghafoor 900" to sideAsked(900.0, listOf(27)),
            "bas ghafoor 900" to sideAsked(900.0, listOf(27))
        ), names = variants)
    }

    @Test
    fun `D44 point 1 - an amount put in his khata with no way said asks which way too`() {
        expect(listOf(
            "Ali Raza ke khate mein 500 add karne hain" to sideAsked(500.0, listOf(6)),
            "Ali Raza ke khate mein 500 add karo" to sideAsked(500.0, listOf(6)),
            "Ali Raza ke khate mein 500 daalo" to sideAsked(500.0, listOf(6)),
            // The same order in Hindi and Urdu letters (BC-636; the owner's own voice sentence came as Devanagari).
            // In Devanagari the nukta "ज़" of "रज़ा" meets Raza's "z" (BC-945; until then the second name word was not matched as
            // surely and both Alis were offered on each side).
            "अली रज़ा के खाते में 500 ऐड करने हैं" to sideAsked(500.0, listOf(6)),
            "علی رضا کے کھاتے میں 500 ایڈ کرنے ہیں" to sideAsked(500.0, listOf(6)),
            // "jama" (got) and "udhaar" (gave) say the way: drafted on it.
            "Ali Raza ke khate mein 500 jama karo" to "Entry:500.0:got[6]",
            "Ali Raza ke khate mein 500 udhaar daalo" to "Entry:500.0:gave[6]"
        ))
    }

    @Test
    fun `D44 point 1 - a side said in words the entry reader does not know is not asked again`() {
        expect(listOf(
            "Ali Raza ka 750 udhaar likho" to "Entry:750.0:gave[6]",
            "Ali Raza ko 750 udhaar diye" to "Entry:750.0:gave[6]"
        ))
        // "جاني من" (came to me from): an Arabic little word is never counted as nothing said (Hudhud.nameAndAmountOnly).
        expect(listOf("جاني من علي رضا 900" to "Entry:900.0:got[6]"), lang = "ar")
    }

    // ------------------------------------------------------------------------------------------------ D44.2 / G7 / G3

    @Test
    fun `D44 point 2 - a greeting with a name opens that man's account, in either script`() {
        expect(listOf(
            "salaam Ali bhai" to "Parties[6, 7]",
            "salaam Ali" to "Parties[6, 7]",
            "hello Ali" to "Parties[6, 7]",
            "assalam o alaikum Ali bhai" to "Parties[6, 7]",
            // A greeting with a name and a how-are-you is talk (the courtesy with nothing asked of him).
            "salaam Ali bhai, kya haal hai" to Ask.Chat(Talk.HOW_ARE_YOU, salaam = true).toString()
        ))
        // Latin "salaam rafiq" and Urdu "سلام رفیق" agree, whichever script the book wrote him in (whole word across scripts).
        expect(listOf("salaam rafiq" to "Parties[21]"), names = variants)
        expect(listOf("سلام رفیق" to "Parties[21]"), names = variants, lang = "ur")
        expect(listOf("salaam rafiq" to "Parties[301]"), names = urduRafiq)
        expect(listOf("سلام رفیق" to "Parties[301]"), names = urduRafiq, lang = "ur")
        // D44.4: thanks with the Urdu "رفیق" stays thanks, a salaam beside it too.
        assertEquals(Ask.Chat(Talk.THANKS), read("شکریہ رفیق", urduRafiq, "ur"))
        assertEquals(Ask.Chat(Talk.THANKS, salaam = true), read("سلام شکریہ رفیق", urduRafiq, "ur"))
        // A calling word that is only a calling stays one ("سلام دوست" with Dost Muhammad is talk, BC-473).
        assertEquals(emptyList<Long>(), ids(read("سلام دوست", muhammads, "ur")))
    }

    @Test
    fun `G3 - a calling word alone, or yes with it, is an address and opens nobody`() {
        val address = Ask.Chat(Talk.ADDRESS).toString()
        expect(listOf("bhai jaan" to address, "janab ji" to address, "ustad ji" to address, "suno bhai" to address))
        // "haan" is no start of Hanif or Haneef (BC-591); Hanif said is still Hanif.
        expect(listOf("haan bhai" to address, "haan ji" to address, "Hanif ka hisaab" to "Parties[201, 202]", "haan Hanif" to "Parties[201, 202]"),
            names = talky)
    }

    @Test
    fun `yes and thinking aloud name nobody`() {
        val address = Ask.Chat(Talk.ADDRESS).toString()
        expect(listOf("Haan ji" to address, "ji haan" to address), names = talky)
        expect(listOf("ہاں جی" to address), names = talky, lang = "ur")
        expect(listOf("हाँ जी" to address), names = talky, lang = "hi")
        // A customer named exactly "Haan": "haan" said before another name is the talk word, not him (VoiceEntry.talkWords).
        val haan = listOf(Hudhud.Name(401, "Haan"), Hudhud.Name(402, "Abdul Ghafoor"))
        expect(listOf("haan ghafoor ko 500 diye" to "Entry:500.0:gave[402]"), names = haan)
        // "What do you call it", said while thinking, asks nothing of the man "yaar" could begin.
        assertEquals(emptyList<Long>(), ids(read("mere jo kya kehte hain usko yaar", muhammads)))
        assertEquals(emptyList<Long>(), ids(read("wo kya kehte hain yaar", muhammads)))
        assertEquals(listOf(11L), ids(read("Yar Muhammad ko kya kehte hain", muhammads)))
    }

    // ------------------------------------------------------------------------------------------------ D44.3

    @Test
    fun `D44 point 3 - a calling word in a bare money question is the shop's total, the amount unused`() {
        for (book in listOf(callers, muhammads)) {
            assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GIVE), read("dost kitne dene hain", book))
            assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("yaar 500 lene hain", book))
            assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GIVE), read("ustad 500 dene hain", book))
            assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GIVE), read("ustad kitne paise dene hain", book))
            assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("یار کتنے پیسے لینے ہیں", book, "ur"))
        }
    }

    // ------------------------------------------------------------------------------------------------ the review's test gaps

    @Test
    fun `talk phrases - thank God and a blessing name nobody, the names said in full still do`() {
        expect(listOf(
            "shukar hai" to Ask.Chat(Talk.FINE).toString(),
            "shukar hai yaar" to Ask.Chat(Talk.FINE).toString(),
            "allah ka shukar hai" to Ask.Chat(Talk.FINE).toString(),
            "salamat raho" to Ask.Chat(Talk.PRAISE).toString(),
            "salamat raho bhai" to Ask.Chat(Talk.PRAISE).toString(),
            "salaam, khush raho" to Ask.Chat(Talk.PRAISE, salaam = true).toString(),
            "Shukar Din ka hisaab" to "Parties[203]",
            "Salamat Ali ka number" to "Person:PHONE[204]"
        ), names = talky)
    }

    @Test
    fun `a greeting word is a talk word - salaam begins no Salamat in a money question`() =
        expect(listOf("salaam, kitne paise lene hain" to Ask.Figure(VoiceQuestion.Kind.TO_GET).toString(),
            "salaam kitne paise lene hain" to Ask.Figure(VoiceQuestion.Kind.TO_GET).toString()), names = talky)

    @Test
    fun `a soft name word after a calling word is still searched`() =
        expect(listOf("yaar Malik Store" to "Parties[206]", "dost Malik Store" to "Parties[206]"), names = talky)

    @Test
    fun `talk-only needs a talk phrase - a short name alone still opens him`() {
        assertEquals(listOf(28L), ids(read("shahz", variants)))
        assertEquals(listOf(27L), ids(read("ghaf", variants)))
    }

    @Test
    fun `a courtesy word before a goods question or order keeps the product`() = expect(listOf(
        "shukriya, sarso ki sale" to Ask.Goods(listOf(102L), Hudhud.GoodsFacet.SOLD, VoiceQuestion.Window.THIS_MONTH).toString(),
        "theek hai, sarso ki sale" to Ask.Goods(listOf(102L), Hudhud.GoodsFacet.SOLD, VoiceQuestion.Window.THIS_MONTH).toString(),
        "shukriya, sarso aaj bika" to Ask.Goods(listOf(102L), Hudhud.GoodsFacet.SOLD, VoiceQuestion.Window.TODAY).toString(),
        "shukriya, sarso likh do" to Ask.Goods(listOf(102L), Hudhud.GoodsFacet.OVERVIEW).toString(),
        "theek hai, sarso likh do" to Ask.Goods(listOf(102L), Hudhud.GoodsFacet.OVERVIEW).toString(),
        "theek hai, ghaf likh do" to "Parties[27]"
    ), names = variants)
}
