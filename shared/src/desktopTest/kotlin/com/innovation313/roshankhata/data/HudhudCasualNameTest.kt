// WS5 (2 Dec 2026, the offline-chatbot programme's guard tests). Every API this file calls, read in the sources first:
//   Hudhud.understand(heard, names, topics, language, goods, before, staff): Ask   Hudhud.kt:506-509
//   Hudhud.Name(id, name)                                                          Hudhud.kt:435
//   Hudhud.Ask.Chat(talk, salaam = false)                                          Hudhud.kt:91
//   Hudhud.Ask.Parties(ids) / Person(ids, facet) / Figure(kind) / Status(of, ...)   Hudhud.kt:35 / 107 / 32 / 128
//   Hudhud.Ask.Guessed(ask) / Salaam / Unknown                                     Hudhud.kt:243 / 47 / 94
//   Hudhud.Talk { HOW_ARE_YOU, WHO_ARE_YOU, THANKS, BYE, PRAISE, FINE, CAN_TALK, ADDRESS }   Hudhud.kt:426-432
//   Hudhud.Facet.PHONE, Hudhud.StatusOf.LOW_STOCK, VoiceQuestion.Kind.SALES_TODAY  Hudhud.kt:365, 417; VoiceQuestion.kt:19
//   HudhudSense.use(model) (internal)                                              HudhudSense.kt:121
//   HudhudModelTest.shippedModel() (companion, jvmSharedTest)                      HudhudModelTest.kt:80
// The same `init { HudhudSense.use(HudhudModelTest.shippedModel()) }` and the same understand call as HudhudNameWordsTest
// (jvmSharedTest), so the reading is the app's: the shipped sense, never whatever an earlier test left loaded.
//
// Every expected value below was MEASURED on 2 Dec 2026 by compiling the shared engine with Gradle's own Kotlin compiler (lesson
// 93, scripts/shared_harness) and running this very file; CI's :shared:desktopTest is its first run under Gradle.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.Hudhud.Facet
import com.innovation313.roshankhata.data.Hudhud.Talk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The casual-talk hard-zero class (docs/casual-talk-gap.md G1, G2, G5): a word people call each other by — yaar, dost, jaan,
 * sahib, ustad — said in small talk, in a book that holds somebody whose name begins with that word. The right answer is talk;
 * opening that customer's account is a hard zero (the wrong person, D40 class 1).
 *
 * What this file holds, all measured today:
 *  - the small talk the engine already reads as talk in such a book (normal assertions: they must stay talk);
 *  - the controls: the man named in full, a call word with a fact ("ustad ka number"), a call word before a shop question;
 *  - the cases G1, G2 and G5 that opened the wrong person until 2 Dec 2026 (pinned then as KNOWN GAP tests asserting the wrong
 *    reading), now asserting the right one: fixed 2 Dec 2026, BC-473/474/475 (docs/frontdoor-fix-casual-name-02dec2026.md);
 *  - hard negatives (small talk, feelings, greetings in three scripts open nobody in two books) and positives (a question about
 *    the man a call word names, or his full name, still opens him), added with the fix;
 *  - the review of the fix (2 Dec 2026, BC-476): a courtesy word in front of a real question about a man or a product with a
 *    short or variant name keeps the man or the product (the first fix had turned them into the shop's totals), "X ka kya scene
 *    hai" asks of X, a greeting with a real name is still that man (G7, the owner's), the known gaps pinned.
 *
 * Invented names only (lesson 80): "Yar Test", "Ustad Test", "Dost Test", "Jan Test", "Sahib Test", "Ali Raza", "Ali Khan",
 * "Bashir Ahmad", "Yar Muhammad", "Jan Muhammad", "Dost Muhammad", "Ustad Karim", "Sahib Khan", and the review's book of spelling
 * variants ("Muhammad Rafique", "Tarique Mehmood", "Shafique Ahmad", "Ishaque Khan", "Siddique Akbar", "Theekedar Aslam", "Abdul
 * Ghafoor", "Muhammad Shahzad", "Wahid Ali", "Salamat Ali") with its products. The sentences are claude-input shapes, never a
 * sealed or exam row (D25).
 */
class HudhudCasualNameTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val language = "ur-Latn"

    private val goods = listOf(Hudhud.Name(100, "Urea"))

    /** A book with a customer named by each call word, and three ordinary customers. */
    private val callers = listOf(
        Hudhud.Name(1, "Yar Test"), Hudhud.Name(2, "Ustad Test"), Hudhud.Name(3, "Dost Test"), Hudhud.Name(4, "Jan Test"),
        Hudhud.Name(5, "Sahib Test"), Hudhud.Name(6, "Ali Raza"), Hudhud.Name(7, "Ali Khan"), Hudhud.Name(8, "Bashir Ahmad")
    )

    /** The same shop with nobody named by a call word. */
    private val plain = listOf(Hudhud.Name(6, "Ali Raza"), Hudhud.Name(7, "Ali Khan"), Hudhud.Name(8, "Bashir Ahmad"))

    private fun read(s: String, names: List<Hudhud.Name>): Ask = Hudhud.understand(s, names, emptyList(), language, goods = goods)

    /** Whom a reading opens (a person or an account), through a guess. */
    private fun idsOf(a: Ask): List<Long> = when (a) {
        is Ask.Parties -> a.ids
        is Ask.Person -> a.ids
        is Ask.Entry -> a.ids
        is Ask.WhenPays -> a.ids
        is Ask.Guessed -> idsOf(a.ask)
        is Ask.Now -> idsOf(a.ask)
        else -> emptyList()
    }

    private fun expect(names: List<Hudhud.Name>, cases: List<Pair<String, Ask>>) {
        val wrong = cases.mapNotNull { (s, want) ->
            val got = read(s, names)
            if (got == want) null else "\"$s\": expected $want, read $got"
        }
        assertEquals("readings that changed", emptyList<String>(), wrong)
    }

    private fun chat(t: Talk) = Ask.Chat(t)

    // --------------------------------------------------------------------------------------- correct today: they stay talk

    @Test
    fun `small talk with a call word stays talk in a book that holds people named by those words`() = expect(callers, listOf(
        "kaise ho yaar" to chat(Talk.HOW_ARE_YOU),
        "kya haal hai yaar" to chat(Talk.HOW_ARE_YOU),
        "kaise ho ustad" to chat(Talk.HOW_ARE_YOU),
        "ustad kya haal hai" to chat(Talk.HOW_ARE_YOU),
        "ustad kya haal" to chat(Talk.HOW_ARE_YOU),
        "ustad aap kaise ho" to chat(Talk.HOW_ARE_YOU),
        "ustad theek ho" to chat(Talk.HOW_ARE_YOU),
        "dost kaise ho" to chat(Talk.HOW_ARE_YOU),
        "dost sab kaisa chal raha hai" to chat(Talk.HOW_ARE_YOU),
        "jaan kaise ho" to chat(Talk.HOW_ARE_YOU),
        "sahib kaise ho" to chat(Talk.HOW_ARE_YOU),
        "kya baat hai yaar, theek ho" to chat(Talk.HOW_ARE_YOU),
        "sab khair hai yaar" to chat(Talk.HOW_ARE_YOU),
        "sahib ji kya baat hai, sab theek" to chat(Talk.HOW_ARE_YOU),
        "yaar theek ho?" to chat(Talk.FINE),
        "tum theek ho jaan" to chat(Talk.FINE),
        "main theek hoon yaar" to chat(Talk.FINE),
        "shukriya yaar" to chat(Talk.THANKS),
        "shukriya jaan" to chat(Talk.THANKS),
        "shukriya dost" to chat(Talk.THANKS),
        "shukriya sahib" to chat(Talk.THANKS),
        "thanks yaar" to chat(Talk.THANKS),
        "thanks dost" to chat(Talk.THANKS),
        "allah hafiz yaar" to chat(Talk.BYE),
        "allah hafiz dost" to chat(Talk.BYE),
        "khuda hafiz ustad" to chat(Talk.BYE),
        "wah yaar kya baat hai" to chat(Talk.PRAISE),
        "wah ustad kya baat hai" to chat(Talk.PRAISE)
    ))

    @Test
    fun `a call word alone, or with ji, ok or acha, is an address and opens nobody`() = expect(callers, listOf(
        "yaar" to chat(Talk.ADDRESS),
        "ustad" to chat(Talk.ADDRESS),
        "dost" to chat(Talk.ADDRESS),
        "ustad ji" to chat(Talk.ADDRESS),
        "ok yaar" to chat(Talk.ADDRESS),
        "acha dost" to chat(Talk.ADDRESS)
    ))

    // --------------------------------------------------------------------------------------- the controls: the man stays the man

    @Test
    fun `the man named in full, or a call word asked a fact of, is that man - and a shop question stays the shops`() =
        expect(callers, listOf(
            "Yar Test ka number" to Ask.Person(listOf(1L), Facet.PHONE),
            "Ustad Test ka number" to Ask.Person(listOf(2L), Facet.PHONE),
            "Jan Test ka number" to Ask.Person(listOf(4L), Facet.PHONE),
            "Ustad Test ka hisaab" to Ask.Parties(listOf(2L)),
            "Sahib Test ka hisaab" to Ask.Parties(listOf(5L)),
            "Dost Test ka balance" to Ask.Parties(listOf(3L)),
            // A call word with a fact word names the man the book has by that word: by design, as HudhudNameWordsTest pins for
            // "dost ka number" (Dost Muhammad). The owner may revisit it with the front door; today it is the man.
            "ustad ka number" to Ask.Person(listOf(2L), Facet.PHONE),
            "yaar ka number" to Ask.Person(listOf(1L), Facet.PHONE),
            // A call word in front of a shop question: the question is the shop's.
            "yaar aaj ki sale batao" to Ask.Figure(VoiceQuestion.Kind.SALES_TODAY),
            "ustad aaj ki sale batao" to Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)
        ))

    // --------------------------------------------------------------------------------------- once wrong, fixed 2 Dec 2026

    @Test
    fun `G1 - small talk with yaar, dost or jaan is talk and opens nobody`() = expect(callers, listOf(
        // Fixed 2 Dec 2026, BC-473/474/475 (docs/frontdoor-fix-casual-name-02dec2026.md). Each opened the customer named by the call
        // word: the call word was searched as a loose name whenever the sentence was not whole talk. Now a call word names
        // somebody by itself only when the sentence asks something of a person (Hudhud.asksOfSomebody), and "kya scene" is a
        // how-are-you phrase.
        "kya scene hai yaar" to chat(Talk.HOW_ARE_YOU),
        "kya scene hai dost" to chat(Talk.HOW_ARE_YOU),
        "kya scene hai jaan" to chat(Talk.HOW_ARE_YOU),
        "aur dost, kya scene hai" to chat(Talk.HOW_ARE_YOU),
        // A salaam with a call word is the salaam, as "salaam" alone is.
        "salaam yaar" to Ask.Salaam,
        "salaam dost" to Ask.Salaam,
        "salaam jaan" to Ask.Salaam,
        "salaam sahib" to Ask.Salaam
    ))

    @Test
    fun `G2 - thanks, praise or a greeting with ustad is talk and opens nobody`() = expect(callers, listOf(
        // Fixed 2 Dec 2026, BC-473/474/475. "ustad" is still not a FILLER word (no list was widened): the call-word rule above
        // reads it as a word, not as Ustad Test.
        "shukriya ustad" to chat(Talk.THANKS),
        "thanks ustad" to chat(Talk.THANKS),
        "wah ustad" to chat(Talk.PRAISE),
        "salaam ustad" to Ask.Salaam,
        "kya scene hai ustad" to chat(Talk.HOW_ARE_YOU),
        "aur ustad, kya scene hai" to chat(Talk.HOW_ARE_YOU)
    ))

    @Test
    fun `G5 - a short ordinary word in small talk is no name by being the start of one`() = expect(callers, listOf(
        // Fixed 2 Dec 2026, BC-473/474/475/476. "bas" (only) begins "Bashir Ahmad" and is no word the sense bank taught, so the
        // name search took it (namedIn; shortOrdinaryPrefix guards only bank words); "bas theek hoon" alone was talk only because
        // the sense was sure enough to overrule the name (>= 0.92), and "yaar" in front made it less sure. Not a call-word fault:
        // the same sentence opened Bashir in a book with no call names. Now a word of the talk itself ("bas", "theek", "shukriya",
        // "wah", "salaam": Hudhud.CASUAL_WORDS) names somebody only as a whole word of a name, in every sentence (namedIn,
        // wholeNameWord). The reading is the sense's calling answer, measured; FINE would be nicer, but no person is the hard part.
        "yaar bas theek hoon" to chat(Talk.ADDRESS)
    ))


    @Test
    fun `the same short word without the call word is talk - the control of G5`() = expect(callers, listOf(
        "bas theek hoon" to chat(Talk.HOW_ARE_YOU)
    ))

    // --------------------------------------------------------------------------------------- the gap is the book's names

    @Test
    fun `in a book with nobody named by the call words the same sentences open nobody`() {
        // The hard zero G1/G2 needed a name in the book: here the same sentences never named anyone, before or after the fix.
        val sentences = listOf(
            "kya scene hai yaar", "kya scene hai dost", "kya scene hai jaan", "aur dost, kya scene hai", "salaam yaar", "salaam dost",
            "salaam jaan", "salaam sahib", "shukriya ustad", "thanks ustad", "wah ustad", "salaam ustad", "kya scene hai ustad",
            "aur ustad, kya scene hai"
        )
        val opened = sentences.mapNotNull { s -> read(s, plain).let { a -> if (idsOf(a).isEmpty()) null else "\"$s\" -> $a" } }
        assertEquals("a sentence opened somebody in a book with no such name", emptyList<String>(), opened)
        // The greetings and thanks are read right once no name collides.
        assertTrue(read("salaam ustad", plain) == Ask.Salaam)
        assertEquals(chat(Talk.THANKS), read("shukriya ustad", plain))
        assertEquals(chat(Talk.PRAISE), read("wah ustad", plain))
    }


    @Test
    fun `G1 - with no name to collide, kya scene hai is talk`() = expect(plain, listOf(
        // Fixed 2 Dec 2026 (was a guessed low-stock status, the phrase gap of docs/trace-casual-name-01dec2026.md point D).
        "kya scene hai yaar" to chat(Talk.HOW_ARE_YOU),
        "kya scene hai" to chat(Talk.HOW_ARE_YOU)
    ))

    // --------------------------------------------------------------------------------------- added 2 Dec 2026 with the fix

    /** A book where the call words begin real-sounding names (Yar Muhammad, Jan Muhammad, Dost Muhammad, Ustad Karim). */
    private val muhammads = listOf(
        Hudhud.Name(11, "Yar Muhammad"), Hudhud.Name(12, "Jan Muhammad"), Hudhud.Name(13, "Dost Muhammad"),
        Hudhud.Name(14, "Ali Raza"), Hudhud.Name(15, "Bashir Ahmad"), Hudhud.Name(16, "Ustad Karim"), Hudhud.Name(17, "Sahib Khan")
    )

    private fun opened(names: List<Hudhud.Name>, sentences: List<String>): List<String> =
        sentences.mapNotNull { s -> read(s, names).let { a -> if (idsOf(a).isEmpty()) null else "\"$s\" -> $a" } }

    @Test
    fun `hard negatives - small talk, feelings and greetings with a call word open nobody, in any script`() {
        val sentences = listOf(
            "kya scene hai yaar", "salaam yaar", "salaam ustad", "shukriya ustad", "wah ustad", "yaar bas theek hoon",
            "yaar mood kharab hai", "yaar khush hoon", "khush raho yaar", "jaan kya kar rahe ho", "dost kal milte hain",
            "ustad aaj garmi bohat hai", "یار کیا سین ہے", "شکریہ استاد", "सलाम यार"
        )
        assertEquals("small talk opened somebody (callers)", emptyList<String>(), opened(callers, sentences))
        assertEquals("small talk opened somebody (muhammads)", emptyList<String>(), opened(muhammads, sentences))
        expect(callers, listOf(
            "یار کیا سین ہے" to chat(Talk.HOW_ARE_YOU),
            "شکریہ استاد" to chat(Talk.THANKS),
            "सलाम यार" to Ask.Salaam
        ))
    }

    @Test
    fun `positives - a question about the man a call word names still opens him`() {
        expect(callers, listOf(
            "yaar ki limit" to Ask.Person(listOf(1L), Facet.LIMIT),
            "ustad ki payment kab aayi" to Ask.Person(listOf(2L), Facet.LAST_PAYMENT),
            "ustad kidhar hai" to Ask.Person(listOf(2L), Facet.DETAILS),
            "yaar kab dega" to Ask.WhenPays(listOf(1L)),
            "yaar number batao" to Ask.Person(listOf(1L), Facet.PHONE),
            // A whole name word in small talk is still the man (G7, salaam + name, is the owner's to decide; unchanged).
            "shukriya Bashir" to Ask.Parties(listOf(8L)),
            "yaar Bashir ka number" to Ask.Person(listOf(8L), Facet.PHONE)
        ))
        expect(muhammads, listOf(
            "Yar Muhammad ka hisaab" to Ask.Parties(listOf(11L)),
            "yar muhammad ka hisaab" to Ask.Parties(listOf(11L)),
            "Ustad Karim ka balance" to Ask.Parties(listOf(16L)),
            "dost ka number" to Ask.Person(listOf(13L), Facet.PHONE)
        ))
        // Money said of him: the draft is his (the owner sees it before Save).
        assertEquals(listOf(12L), idsOf(read("jan muhammad ne 500 diye", muhammads)))
        assertEquals(listOf(12L), idsOf(read("jan ne 500 diye", muhammads)))
        assertEquals(listOf(13L), idsOf(read("dost ko 500 diye", muhammads)))
        assertEquals(listOf(4L), idsOf(read("Jan Test ne 500 diye", callers)))
    }

    // --------------------------------------------------------------------------------------- the review of the fix, 2 Dec 2026

    /**
     * The review's book (BC-476): customers whose names the owner says short or spelt another way ("rafiq" for Muhammad Rafique,
     * "tariq" for Tarique), one whose name begins with a talk word (Theekedar, Wahid, Salamat), Yar Muhammad, and the products.
     */
    private val variants = listOf(
        Hudhud.Name(21, "Muhammad Rafique"), Hudhud.Name(22, "Tarique Mehmood"), Hudhud.Name(23, "Shafique Ahmad"),
        Hudhud.Name(24, "Ishaque Khan"), Hudhud.Name(25, "Siddique Akbar"), Hudhud.Name(26, "Theekedar Aslam"),
        Hudhud.Name(27, "Abdul Ghafoor"), Hudhud.Name(28, "Muhammad Shahzad"), Hudhud.Name(29, "Wahid Ali"),
        Hudhud.Name(30, "Salamat Ali"), Hudhud.Name(31, "Bashir Ahmad"), Hudhud.Name(32, "Yar Muhammad")
    )

    private val products = listOf(
        Hudhud.Name(101, "Urea"), Hudhud.Name(102, "Sarson Oil"), Hudhud.Name(103, "Chlorpyrifos"), Hudhud.Name(104, "Emamectin"),
        Hudhud.Name(105, "Lambda Cyhalothrin"), Hudhud.Name(106, "Basta Herbicide")
    )

    private fun readV(s: String, names: List<Hudhud.Name> = variants, lang: String = language): Ask =
        Hudhud.understand(s, names, emptyList(), lang, goods = products)

    private fun expectV(cases: List<Pair<String, Ask>>, names: List<Hudhud.Name> = variants) {
        val wrong = cases.mapNotNull { (s, want) ->
            val got = readV(s, names)
            if (got == want) null else "\"$s\": expected $want, read $got"
        }
        assertEquals("readings that changed", emptyList<String>(), wrong)
    }

    @Test
    fun `C1 - a courtesy word in front of a question about a man with a short or variant name keeps the man`() = expectV(listOf(
        // The first fix switched the start-of-name search off for the WHOLE sentence when a courtesy word was in it, and these
        // became the shop's totals (wrong amount) or "whose?" (review C1, 93 readings). Each reads as without the courtesy word.
        "shukriya, rafiq ko kitne dene hain" to Ask.Parties(listOf(21L)),
        "theek hai, tariq bhai se kitne lene hain" to Ask.Parties(listOf(22L)),
        "salaam, tariq bhai se kitne lene hain" to Ask.Parties(listOf(22L)),
        "theek hai, shafiq se kitne lene hain" to Ask.Parties(listOf(23L)),
        "theek hai, ishaq se kitne lene hain" to Ask.Parties(listOf(24L)),
        "ok thanks, siddiq se kitne lene hain" to Ask.Parties(listOf(25L)),
        "good, rafiq ne kitna liya" to Ask.Parties(listOf(21L)),
        "theek hai, rafiq ka kitna baqi hai" to Ask.Parties(listOf(21L)),
        "salaam, shahza ne is mahine kitna khareeda" to Ask.Now(Ask.Parties(listOf(28L))),
        "theek hai, rafiq ka number" to Ask.Person(listOf(21L), Facet.PHONE),
        "theek hai, ghafoor ka" to Ask.Parties(listOf(27L)),
        "theek hai, ghaf ka" to Ask.Parties(listOf(27L)),
        "ok thanks, rafiq ko kitne dene hain" to Ask.Parties(listOf(21L)),
        "hi, rafiq ka number" to Ask.Person(listOf(21L), Facet.PHONE),
        "nice, rafiq ka number" to Ask.Person(listOf(21L), Facet.PHONE),
        "shukriya, ab shahza ka dikhao" to Ask.Parties(listOf(28L))
    ))

    @Test
    fun `C1 - a courtesy word in front of a question about a product keeps the product, never the shop's total`() = expectV(listOf(
        "good, sarso kitna bika aaj" to Ask.Goods(listOf(102L), Hudhud.GoodsFacet.SOLD, VoiceQuestion.Window.TODAY),
        "salaam, lamb kitna bika" to Ask.Goods(listOf(105L), Hudhud.GoodsFacet.SOLD, VoiceQuestion.Window.THIS_MONTH),
        "salaam, sarso ka rate kya hai" to Ask.Goods(listOf(102L), Hudhud.GoodsFacet.PRICE),
        "shukriya, emamec ka stock kitna hai" to Ask.Goods(listOf(104L), Hudhud.GoodsFacet.STOCK),
        "theek hai, emamec kitni biki is mahine" to Ask.Goods(listOf(104L), Hudhud.GoodsFacet.SOLD, VoiceQuestion.Window.THIS_MONTH),
        "theek hai, lamb ka stock kitna hai" to Ask.Goods(listOf(105L), Hudhud.GoodsFacet.STOCK),
        "theek hai, emamec ki khareed kitni hui" to Ask.Goods(listOf(104L), Hudhud.GoodsFacet.COST),
        "good, emamec kitni bachi" to Ask.Goods(listOf(104L), Hudhud.GoodsFacet.STOCK),
        "salaam, chlorpy kitni bachi hai" to Ask.Goods(listOf(103L), Hudhud.GoodsFacet.STOCK),
        // "theek" is no start of Theekedar Aslam (it took the product's question as his until 2 Dec 2026, in HEAD too), and the
        // calling word in front of a product's question names nobody: the product's rate, not Theekedar's or Yar Muhammad's.
        "theek hai, chlorpy ka stock" to Ask.Goods(listOf(103L), Hudhud.GoodsFacet.STOCK),
        "theek hai, sarso ka rate" to Ask.Goods(listOf(102L), Hudhud.GoodsFacet.PRICE),
        "theek hai yaar, basta ka rate" to Ask.Goods(listOf(106L), Hudhud.GoodsFacet.PRICE),
        "theek hai sarso 2 bottle likh do" to Ask.Goods(listOf(102L), Hudhud.GoodsFacet.OVERVIEW)
    ))

    @Test
    fun `a talk word is a name only as a whole word - theek, bas, wah and salaam begin nobody`() {
        expectV(listOf(
            // Per word, never per sentence: the man is still found by his own name beside the talk word.
            "theek hai, rafiq se kitne lene hain" to Ask.Parties(listOf(21L)),
            "bas ali ka hisaab" to Ask.Parties(listOf(30L, 29L)),
            "theekedar ka hisaab" to Ask.Parties(listOf(26L)),
            "wahid ka hisaab" to Ask.Parties(listOf(29L)),
            "salaam, salamat ali ka number" to Ask.Person(listOf(30L), Facet.PHONE)
        ))
        // A talk word that IS a whole word of a name still names him ("Bas" is a customer here); once it is let in, the search
        // offers the names it begins as well, the whole one first (a choice, never a guess).
        expectV(listOf("bas ka number" to Ask.Person(listOf(61L, 62L), Facet.PHONE)),
            names = listOf(Hudhud.Name(61, "Bas"), Hudhud.Name(62, "Bashir Ahmad")))
        val talk = listOf("theek hai bas", "bas theek hoon", "bas theek", "yaar bas theek hoon", "wah bhai wah", "salaam", "theek hai")
        assertEquals("a talk word opened somebody", emptyList<String>(),
            talk.mapNotNull { s -> readV(s).let { a -> if (idsOf(a).isEmpty()) null else "\"$s\" -> $a" } })
    }

    @Test
    fun `M1 - the scene OF something asks of it, and kya scene alone is how-are-you`() {
        expectV(listOf(
            "dukaan ka kya scene hai" to Ask.Shop(Hudhud.ShopFacet.ALL),
            "bill ka kya scene hai" to Ask.Count(Hudhud.Thing.BILLS),
            "rafiq ka kya scene hai" to Ask.Parties(listOf(21L)),
            "kya scene hai" to chat(Talk.HOW_ARE_YOU),
            "kia scene hai bhai" to chat(Talk.HOW_ARE_YOU),
            "aap ka kya scene hai" to chat(Talk.HOW_ARE_YOU),
            "tumhara kya scene hai" to chat(Talk.HOW_ARE_YOU),
            "دکان کا کیا سین ہے" to Ask.Shop(Hudhud.ShopFacet.ALL)
        ))
        // The sense's own readings of the day's and the payments' scene: a data question, never talk (the sense, not the rules,
        // gives the exact guess, so only the class is held here).
        for (s in listOf("aaj ka kya scene hai", "payment ka kya scene hai", "chequon ka kya scene hai")) {
            val a = readV(s)
            assertTrue("\"$s\" read as talk: $a", a !is Ask.Chat)
        }
    }

    /** Customers whose names begin with a word of plain talk ("allah", "barkat", "rehmat", "insaf"), and Rafique (BC-476). */
    private val blessings = listOf(
        Hudhud.Name(91, "Allahyar Khan"), Hudhud.Name(92, "Barkatullah"), Hudhud.Name(93, "Rehmatullah"),
        Hudhud.Name(94, "Insafullah"), Hudhud.Name(95, "Muhammad Rafique")
    )

    @Test
    fun `small talk that asks nothing names somebody only by a whole word or its longer spelling`() {
        // Hudhud.SentenceKind.onlyTalk with Hudhud.mayName: a greeting or thanks that asks no data. "barkat" is not the start
        // of Barkatullah, "rehmat" of Rehmatullah, "allah" of Allahyar (each opened that man in HEAD). A greeting alone makes it
        // small talk ("salaam, barkat ho" has no thank-you, praise or how-are-you in it).
        val talk = listOf("salaam, barkat ho", "salaam, rehmat ho", "hello, barkat ho", "salaam bhai, allah khair kare",
            "shukriya, rehmat ho aap par")
        assertEquals("small talk opened somebody", emptyList<String>(),
            talk.mapNotNull { s -> readV(s, blessings).let { a -> if (idsOf(a).isEmpty()) null else "\"$s\" -> $a" } })
        expectV(listOf(
            // "rafiq" is Rafique spelt shorter, not the start of another word; a greeting with his name opens his account (D44.2).
            "salaam rafiq" to Ask.Parties(listOf(95L)),
            // A whole name, and a question of the man: the search as ever.
            "salaam allahyar" to Ask.Parties(listOf(91L)),
            "salaam, barkat ka hisaab" to Ask.Parties(listOf(92L)),
            "shukriya, rehmat ko kitne dene hain" to Ask.Parties(listOf(93L))
        ), names = blessings)
        // "allah ka shukar" is a phrase of the talk itself since 2 Dec 2026 (BC-592, Hudhud.FINE): thanks to God, no Allahyar.
        assertEquals(Ask.Chat(Talk.FINE, salaam = true), readV("salaam, allah ka shukar hai", blessings))
        // Was a KNOWN GAP (measured 2 Dec 2026): a word no list knows tied by "ka"/"ki" was read as a name asked of, so "shukriya, insaf
        // ki baat hai" opened Insafullah. Fixed 14 Dec 2026 by the kind gate (Marhala 3, HudhudKind, the owner's O1): "... ki baat hai"
        // with no ledger word is TALK, read with no book. Turned into the list, as this pin asked.
        assertEquals(emptyList<Long>(), idsOf(readV("shukriya, insaf ki baat hai", blessings)))
    }

    @Test
    fun `M2 and G7 - a greeting or thanks with a real name is that man, short or variant spelling too`() = expectV(listOf(
        // G7, settled by the owner (D44.2, 2 Dec 2026): a greeting with a man's own name opens his ACCOUNT (it was his details
        // card by the sense); a thank-you with his name in Latin letters reads alike (Hudhud.courtesyAndName). Urdu "شکریہ رفیق"
        // stays thanks (D44.4, the owner judgement test below).
        "salaam rafiq" to Ask.Parties(listOf(21L)),
        "shukriya rafiq" to Ask.Parties(listOf(21L)),
        "salaam ghafoor" to Ask.Parties(listOf(27L))
    ))

    @Test
    fun `a calling word tied to the rest by ko, ne or se names the man the book has by it`() {
        expect(muhammads, listOf(
            "dost ko kitne dene hain" to Ask.Parties(listOf(13L)),
            "jan se kitne lene hain" to Ask.Parties(listOf(12L)),
            "yaar ne kitna liya" to Ask.Parties(listOf(11L)),
            "yaar se baat karo" to Ask.Parties(listOf(11L)),
            "دوست کو کتنے دینے ہیں" to Ask.Parties(listOf(13L)),
            "यार से कितने लेने हैं" to Ask.Parties(listOf(11L)),
            // An entry: the calling word tied by "ko" or "ne" is the man the money went to or came from.
            "dost ko 500 diye" to Ask.Entry(500.0, isGiven = true, ids = listOf(13L), nameWords = listOf("dost")),
            "jan ne 500 diye" to Ask.Entry(500.0, isGiven = false, ids = listOf(12L), nameWords = listOf("jan"))
        ))
        // A name the book does not have, tied to the rest, keeps the calling word's man as before the fix (the name may begin
        // with it): "Yar Muhammad" in a book whose only Yar is Yar Test.
        expect(callers, listOf("Yar Muhammad se 2000 lene hain" to Ask.Parties(listOf(1L))))
    }

    @Test
    fun `a calling word with the man's account, payment or entry asked names him`() = expect(callers, listOf(
        // Nothing ties the calling word to the rest; the man's money word asks of him (Hudhud.asksOfSomebody's account line).
        "ustad payment batao" to Ask.Parties(listOf(2L)),
        "yaar udhaar batao" to Ask.Parties(listOf(1L)),
        "dost credit kitna" to Ask.Parties(listOf(3L)),
        "jaan payment" to Ask.Parties(listOf(4L))
    ))

    @Test
    fun `KNOWN GAP - G14 and G23 read the shop, not talk, but open nobody`() {
        // Measured 2 Dec 2026: no person (the hard zero is fixed), but the sense takes "kharab" for expired goods and "kal" for
        // yesterday's sales. Pinned so a change cannot silently go back to a person; when they become talk, update the pins.
        // A guess since 22 Dec 2026 (BC-1603): no word of it asks the book, so the card says what it took it for.
        assertEquals(Ask.Guessed(Ask.Figure(VoiceQuestion.Kind.EXPIRING)), read("yaar mood kharab hai", callers))
        assertEquals(Ask.Guessed(Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.YESTERDAY)), read("dost kal milte hain", callers))
        assertEquals(emptyList<Long>(), idsOf(read("yaar mood kharab hai", muhammads)))
        assertEquals(emptyList<Long>(), idsOf(read("dost kal milte hain", muhammads)))
    }

    @Test
    fun `a number after a thank-you or greeting is an entry, never small talk`() {
        // Hudhud.asksNoData's number rule: "shukriya ghaf 500" asks no data by any concept or question word, but a figure is
        // money to write, so the short name keeps its start-of-name search and the entry is Abdul Ghafoor's (measured 2 Dec 2026;
        // with the rule off it read as nothing at all). No word says which way: the side is asked first (D44.1, BC-588).
        fun sideAsked(ids: List<Long>, words: List<String>) = Ask.DidYouMean(listOf(
            Ask.Entry(500.0, isGiven = true, ids = ids, nameWords = words), Ask.Entry(500.0, isGiven = false, ids = ids, nameWords = words)),
            Hudhud.Unsure.SIDE)
        // The entry's name words no longer carry the talk word (VoiceEntry.talkWords, BC-595..599).
        assertEquals(sideAsked(listOf(27L), listOf("ghaf")), readV("shukriya ghaf 500"))
        // Fixed 2 Dec 2026 (BC-594, Hudhud.partiesOf): the entry's own name words keep the talk words' whole-word rule, so "theek"
        // no longer begins Theekedar Aslam there (it offered both men until then).
        assertEquals(sideAsked(listOf(27L), listOf("ghaf")), readV("theek hai, ghaf 500"))
    }

    @Test
    fun `salaam, khush raho is a blessing, not Khushi Muhammad`() {
        // Until 2 Dec 2026 (KNOWN GAP, as HEAD) this opened Khushi Muhammad: "khush" is "Khushi" spelt shorter. "khush raho"
        // is now a blessing phrase of the talk (Hudhud.PRAISE, BC-592), answered with thanks; the whole sentence is talk.
        val book = listOf(Hudhud.Name(41, "Khushi Muhammad"), Hudhud.Name(42, "Ali Raza"))
        assertEquals(Ask.Chat(Talk.PRAISE, salaam = true), read("salaam, khush raho", book))
    }

    @Test
    fun `owner judgement calls, measured - a calling word in a bare money question, and Urdu rafiq after thanks`() {
        // M4: "ustad kitne paise dene hain" was Ustad Test's account; with nothing tied to "ustad" it is now the shop's total to
        // give, as "kitne paise dene hain" is. The owner decides whether a bare calling word here means the man.
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GIVE), read("ustad kitne paise dene hain", callers))
        // "رفیق" is a calling word ("friend", in Persian and Arabic) as well as Rafiq: after a thank-you with nothing asked of him it
        // calls, as "شکریہ استاد" does; asked of ("رفیق کو کتنے دینے ہیں") it is still Muhammad Rafique.
        assertEquals(chat(Talk.THANKS), readV("شکریہ رفیق", lang = "ur"))
        assertEquals(listOf(21L), idsOf(readV("ٹھیک ہے، رفیق کو کتنے دینے ہیں", lang = "ur")))
    }
}
