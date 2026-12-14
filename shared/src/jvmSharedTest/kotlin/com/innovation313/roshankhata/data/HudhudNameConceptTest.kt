package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-757 and BC-776 (the owner's phone, 7 Dec 2026: "I say Asghar Ali and nothing shows"). A name word that is also a concept word of the
 * readers ([Hudhud]'s NAME_CONCEPTS): in Urdu letters "اصغر" (Asghar) is the Arabic "smallest" once the hamza is dropped, "اکبر" (Akbar)
 * the "biggest", "اول" (Awal) "first", "باقی"/"baqi" (Baqi) "remaining", Roman "bahar" (Bahar) "outside", Roman "wali" (Wali) the
 * suffix of "dene wali", "رفیق" (Rafiq) a word that calls, "aman" (Aman) "safe". Each was set aside as the question's before the name
 * search saw it: "اصغر علی کا کھاتہ" was who owes least, "اصغر" alone nothing, "اصغر علی" every Ali.
 *
 * The book is the evidence: with such a name in it, the name wins wherever a name stands, in Roman Urdu, Urdu and Hindi letters (bare,
 * khata, hisaab, balance, "ko 500 diye", "se 500 liye", "ka number"), one man or a choice of all of them in the name search's order;
 * with no such name the concept reading stays; and the concept's own frames (sab se, kitna, a link before it, Arabic's letters, a word
 * after it that never follows a name) keep the concept even when the book has the name. Through Hudhud.understand with the shipped
 * sense; names are generic given names with invented place words.
 */
class HudhudNameConceptTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private fun read(s: String, names: List<Hudhud.Name>, language: String? = null): Ask =
        Hudhud.understand(s, names, emptyList(), language, emptyList(), null, emptyList())

    private fun idsOf(a: Ask): List<Long>? = when (a) {
        is Ask.Parties -> a.ids
        is Ask.Person -> a.ids
        is Ask.Entry -> a.ids
        is Ask.Guessed -> idsOf(a.ask)
        // The side asked first, or which man asked (BC-930): the men it offers.
        is Ask.DidYouMean -> HudhudOffered.entry(a)?.ids
        else -> null
    }

    /** What the sentence asks of the man. */
    private enum class Kind { NAME, KHATA, GAVE, GOT, PHONE }

    private fun checkKind(s: String, kind: Kind, a: Ask) {
        when (kind) {
            Kind.NAME -> assertTrue("[$s] is about the man: $a", a is Ask.Person || a is Ask.Parties)
            Kind.KHATA -> assertTrue("[$s] is his khata: $a", a is Ask.Parties)
            Kind.PHONE -> assertTrue("[$s] is his number: $a", a is Ask.Person && a.facet == Hudhud.Facet.PHONE)
            Kind.GAVE, Kind.GOT -> {
                val e = (a as? Ask.Entry) ?: ((a as? Ask.DidYouMean)?.options?.firstOrNull() as? Ask.Entry)
                assertTrue("[$s] is an entry: $a", e != null)
                assertEquals("[$s] amount", 500.0, e!!.amount, 0.0)
                if (a is Ask.Entry) assertEquals("[$s] side", kind == Kind.GAVE, a.isGiven)
            }
        }
    }

    /** "par" keeps a name of two words or more, or Arabic's elative alone (BC-867 after the review of 9 Dec 2026). */
    private fun parOk(x: String) = ' ' in x.trim() || x.trim().lowercase() in setOf("asghar", "asgar", "akbar", "اصغر", "اکبر", "असगर", "अकबर")

    /** The sentences of one name ([w] Roman, [u] Urdu, [h] Hindi), each with what it asks. */
    private fun sentences(w: String?, u: String?, h: String?): List<Pair<String, Kind>> = listOfNotNull(
        w?.let { listOf(it to Kind.NAME, "$it ka khata" to Kind.KHATA, "$it ka hisaab" to Kind.KHATA, "$it ka balance" to Kind.KHATA,
            "$it ko 500 diye" to Kind.GAVE, "$it se 500 liye" to Kind.GOT, "$it ka number" to Kind.PHONE,
            // BC-867: "on" after the name is his debt, as "ka" is (two words, or Arabic's elative alone)
            ) + (if (parOk(it)) listOf("$it par kitna udhaar hai" to Kind.NAME, "$it pe kitne paise hain" to Kind.NAME) else emptyList()) },
        u?.let { listOf(it to Kind.NAME, "$it کا کھاتہ" to Kind.KHATA, "$it کا حساب" to Kind.KHATA, "$it کا بیلنس" to Kind.KHATA,
            "$it کو 500 دیے" to Kind.GAVE, "$it سے 500 لیے" to Kind.GOT, "$it کا نمبر" to Kind.PHONE,
            ) + (if (parOk(it)) listOf("$it پر کتنا ادھار ہے" to Kind.NAME, "$it پہ کتنے پیسے ہیں" to Kind.NAME,
            "$it پے کتنا بقایا ہے" to Kind.NAME, "$it پر کتنی رقم ہے" to Kind.NAME) else emptyList()) },
        h?.let { listOf(it to Kind.NAME, "$it का खाता" to Kind.KHATA, "$it का हिसाब" to Kind.KHATA, "$it को 500 दिए" to Kind.GAVE,
            "$it से 500 लिए" to Kind.GOT, "$it का नंबर" to Kind.PHONE
            ) + (if (parOk(it)) listOf("$it पर कितना उधार है" to Kind.NAME) else emptyList()) }
    ).flatten()

    private val places = listOf("Kallay", "Totte", "Dhoonga", "Pheeru", "Jhimbo", "Saddo", "Bharang")

    /** Customers of other names: an "Ali Raza" (the "Ali" of "Asghar Ali" must not offer him), a Bilal. */
    private val others = listOf(Hudhud.Name(501, "Ali Raza"), Hudhud.Name(502, "Bilal Khan"), Hudhud.Name(503, "Rashid Mehmood"))

    /** n customers "Asghar Ali <place>" (ids 1..n). */
    private fun asghars(n: Int) = (1..n).map { k -> Hudhud.Name(k.toLong(), "Asghar Ali " + places[(k - 1) % places.size]) }

    private fun nameOrder(list: List<Hudhud.Name>) = list.sortedWith(compareBy<Hudhud.Name> { it.name.lowercase() }.thenBy { it.id }).map { it.id }

    @Test fun `Asghar Ali in every script and every way of asking is every Asghar Ali, never Ali Raza, never who owes least`() {
        val forms = sentences("Asghar Ali", "اصغر علی", "असगर अली") + sentences("Asghar", "اصغر", "असगर")
        for (n in listOf(1, 2, 6)) {
            val book = asghars(n) + others
            for ((s, kind) in forms) {
                val a = read(s, book)
                checkKind(s, kind, a)
                val got = idsOf(a)!!
                assertEquals("n=$n [$s] each man once: $got", got.size, got.toSet().size)
                assertEquals("n=$n [$s] the Asghar Alis, in the search's order", nameOrder(asghars(n)), got)
            }
        }
    }

    @Test fun `the owner's three sentences, as he reported them`() {
        val book = asghars(1) + others
        assertEquals(Ask.Parties(listOf(1L)), read("اصغر علی کا کھاتہ", book))
        assertEquals(Ask.Parties(listOf(1L)), read("اصغر علی کا حساب", book))
        assertEquals(Ask.Parties(listOf(1L)), read("اصغر", book))
        assertEquals(listOf(1L), idsOf(read("اصغر علی", book)))
    }

    /** Each listed word with its spellings that reach a Latin-saved name (Roman, Urdu, Hindi; null where the bridge cannot: BC-777). */
    private val words = listOf(
        Triple("Akbar", "اکبر", "अकबर"),
        Triple("Baqi", "باقی", "बाकी"),
        Triple("Awal", "اول", "अव्वल"),
        Triple("Bahar", "بہار", null),
        Triple("Wali", "ولی", "वली"),
        Triple("Rafiq", "رفیق", "रफीक"),
        Triple("Gul", null, "गुल")
    )

    @Test fun `every listed name word is the man in a book that holds him, one or several`() {
        for ((w, u, h) in words) {
            for (n in listOf(1, 2, 6)) {
                val men = (1..n).map { k -> Hudhud.Name(k.toLong(), "$w " + places[(k - 1) % places.size]) }
                val book = men + others
                for ((s, kind) in sentences(w, u, h)) {
                    val a = read(s, book)
                    // "رفیق" alone calls (an address, lesson 138; HudhudNameWordsTest): with anything asked of him it is the man.
                    if (s == "رفیق") { assertEquals("n=$n [$s]", Ask.Chat(Hudhud.Talk.ADDRESS, false), a); continue }
                    checkKind(s, kind, a)
                    assertEquals("n=$n [$s]: $a", nameOrder(men), idsOf(a))
                }
            }
        }
    }

    @Test fun `a name saved in Urdu letters is met from Roman letters too`() {
        val book = listOf(Hudhud.Name(1, "امان کلے"), Hudhud.Name(2, "اصغر علی ٹوٹے")) + others
        for ((s, kind) in sentences("aman", null, null)) {
            val a = read(s, book)
            checkKind(s, kind, a)
            assertEquals("[$s]: $a", listOf(1L), idsOf(a))
        }
        for ((s, kind) in sentences(null, "اصغر علی", null)) {
            val a = read(s, book)
            checkKind(s, kind, a)
            assertEquals("[$s]: $a", listOf(2L), idsOf(a))
        }
    }

    @Test fun `a book with no such name keeps the concept`() {
        assertEquals(Ask.Figure(VoiceQuestion.Kind.WHO_OWES_LEAST), read("اصغر علی کا کھاتہ", others))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.WHO_OWES_LEAST), read("اصغر کا حساب", others))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST), read("اکبر کا نمبر", others))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("باقی کا حساب", others))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("baqi ka khata", others))
        assertEquals(Ask.About(Hudhud.AboutTopic.PRIVACY), read("bahar ka khata", others))
    }

    /** A book holding every listed name (Latin and Urdu letters) and the book without them. */
    private val crowded = others + listOf("Asghar Ali Kallay", "Akbar Totte", "Abdul Baqi", "Awal Dhoonga", "Bahar Pheeru",
        "Wali Jhimbo", "Gul Saddo", "Rafiq Bharang", "Aman Lalka", "اصغر کھوڑا", "اکبر ٹلہ", "باقی ٹوٹے")
        .mapIndexed { i, s -> Hudhud.Name(10L + i, s) }

    @Test fun `the concept's own sentences read the same whether or not the book holds the name`() {
        val concept = listOf(
            // The superlatives, in the three scripts and Arabic's (its own letters: "أصغر", "اكبر").
            "sab se kam udhaar kis ka hai", "سب سے کم ادھار کس کا ہے", "सबसे कम उधार किसका है", "sab se zyada udhaar kis ka hai",
            "سب سے زیادہ ادھار کس کا ہے", "सबसे ज़्यादा उधार किसका है", "سب سے اصغر کون ہے", "سب سے اکبر کھاتہ کس کا ہے",
            "من يدين لي بأكبر مبلغ", "من عليه أصغر رصيد", "أكبر مدين", "اجعل الخط أصغر", "اجعل الخط اصغر", "اکبر رقم کس کی ہے",
            // "Remaining", asked as how much, after a figure, before a group or money, after a link.
            "kitna baqi hai", "baqi kitna hai", "کتنا باقی ہے", "باقی کتنا ہے", "कितना बाकी है", "बाकी कितना है", "500 baqi hain",
            "baqi customers ka hisaab", "is mahine ka baqi", "baqi paise kitne hain", "باقی پیسے کتنے ہیں", "kul baqi kitna hai",
            // Another man's remaining ("Ali Raza ka kitna baqi hai") is his.
            "Ali Raza ka kitna baqi hai", "Ali Raza ka baqi kitna hai", "علی رضا کا کتنا باقی ہے",
            // Outside, the suffix, the drawer, a look, and plain questions.
            "data bahar jata hai?", "kya mera data bahar jata hai", "udhaar dene wali list", "Ali Raza wali ka khata",
            "gallay mein kitne paise hain", "گلے میں کتنے پیسے ہیں", "kya data aman hai", "font chhota karo", "Ali Raza ka khata",
            "Bilal Khan ko 500 diye", "آج کی سیل کتنی ہے"
        )
        for (s in concept) assertEquals("[$s]", read(s, others), read(s, crowded))
    }

    @Test fun `each frame alone keeps the concept`() {
        val akbar = others + Hudhud.Name(1, "Akbar Kallay")
        val baqi = others + Hudhud.Name(1, "Baqi Kallay")
        val wali = others + Hudhud.Name(1, "Wali Kallay")
        // "sab se" before it, a name's own link after it: the biggest's account, not Akbar's.
        assertEquals("sab se", read("سب سے اکبر کا کھاتہ", others), read("سب سے اکبر کا کھاتہ", akbar))
        // "kitna" before, "ka" after.
        assertEquals("kitna", read("kitna baqi ka hisaab", others), read("kitna baqi ka hisaab", baqi))
        // A link before ("is mahine ka"), "ka" after.
        assertEquals("link before", read("is mahine ka baqi ka hisaab", others), read("is mahine ka baqi ka hisaab", baqi))
        // Arabic's letters with a name's link after: "أكبر" is the elative, never Akbar.
        assertEquals("Arabic letters", read("أكبر کا نمبر", others), read("أكبر کا نمبر", akbar))
        // The recogniser's Arabic, letters that Urdu also writes.
        assertEquals("language ar", read("اکبر کا نمبر", others, "ar-SA"), read("اکبر کا نمبر", akbar, "ar-SA"))
        // "wali" after a word is the suffix ("dene wali ka khata"), at the head the man.
        assertEquals("wali after a word", read("dene wali ka khata", others), read("dene wali ka khata", wali))
        assertEquals(listOf(1L), idsOf(read("wali ka khata", wali)))
        // A word after it that never follows a name.
        assertEquals("after", read("baqi hai", others), read("baqi hai", baqi))
    }

    @Test fun `the Khata screen's microphone meets the same names, one or several, and no listed word names a man not in the book`() {
        fun mic(s: String, book: List<Hudhud.Name>) = SpokenParties.of(s, book, VoiceEntry.nameWords(s, book.map { it.name }))
        for ((w, u, h) in words + Triple("Asghar", "اصغر", "असगर")) {
            for (n in listOf(1, 2, 6)) {
                val men = (1..n).map { k -> Hudhud.Name(k.toLong(), "$w " + places[(k - 1) % places.size]) }
                for (s in listOfNotNull("$w ko 500 diye", u?.let { "$it کو 500 دیے" }, h?.let { "$it को 500 दिए" })) {
                    assertEquals("n=$n [$s]", men.map { it.id }.toSet(), mic(s, men + others).toSet())
                }
            }
        }
        // No such man: nobody (the picker offers the whole book), never Ali Raza for the "Ali" of nobody's name.
        assertEquals(emptyList<Long>(), Hudhud.conceptNamedIds("اول کو 500 دیے", others))
        assertEquals(emptyList<Long>(), Hudhud.conceptNamedIds("kitna baqi hai", others + Hudhud.Name(1, "Baqi Kallay")))
    }

    @Test fun `other men named beside the word leave it to the plain reading`() {
        val book = others + Hudhud.Name(1, "Abdul Baqi")
        assertEquals(listOf(501L), idsOf(read("Ali Raza ko baqi 500 diye", book)))
        assertEquals(read("Ali Raza ko baqi 500 diye", others), read("Ali Raza ko baqi 500 diye", book))
        assertEquals(listOf(501L), idsOf(read("Ali Raza ka kitna baqi hai", book)))
        // Seven Bilals and one Asghar, said together (BC-755's case, and in Urdu letters): every one of them, never the Asghar alone.
        val bilals = listOf(Hudhud.Name(1, "Asghar Ali Kallay")) + (2..8).map { Hudhud.Name(it.toLong(), "Bilal " + places[it - 2]) }
        for (s in listOf("Bilal Asghar se 500 liye", "بلال اصغر سے 500 لیے")) {
            assertEquals("[$s]", (1L..8L).toSet(), idsOf(read(s, bilals))?.toSet())
        }
    }

    @Test fun `words that follow a name keep it a name - a call, a figure`() {
        val asghar = asghars(1) + others
        val akbar = others + Hudhud.Name(1, "Akbar Kallay")
        // A respect or kin word after it ("sahab", "chacha").
        assertEquals(Ask.Parties(listOf(1L)), read("اصغر صاحب کا کھاتہ", asghar))
        assertEquals(Ask.Person(listOf(1L), Hudhud.Facet.PHONE), read("اکبر چاچا کا نمبر", akbar))
        // A figure after it: his entry, gave or got asked, with the name as said (never the stand-in).
        for (s in listOf("اکبر 500", "اصغر 500")) {
            val a = read(s, if (s.startsWith("اکبر")) akbar else asghar)
            val e = ((a as? Ask.DidYouMean)?.options?.firstOrNull() ?: a) as? Ask.Entry
            assertTrue("[$s] is his entry: $a", e != null)
            assertEquals("[$s]", listOf(1L), e!!.ids)
            assertTrue("[$s] the said name: ${e.nameWords}", e.nameWords.none { it.startsWith("qq") })
        }
    }

    @Test fun `a question mark on the name keeps the sentence a question, and a comma joined to it is read`() {
        val book = asghars(1) + others
        val asked = read("500 دیے اصغر؟", book)
        assertTrue("a question, never a form: $asked", asked !is Ask.Entry && asked !is Ask.DidYouMean)
        assertEquals("[500 دیے اصغر؟]", listOf(1L), idsOf(asked))
        assertEquals(Ask.Parties(listOf(1L)), read("اصغر،کا کھاتہ", book))
    }

    @Test fun `a name that only comes near the word is never offered for it`() {
        // "Asghari Bibi" comes near "asghar" in the search; she has no word "Asghar".
        val book = asghars(1) + Hudhud.Name(9, "Asghari Bibi") + others
        for (s in listOf("asghar ka khata", "asghar ko 500 diye", "asghar")) {
            val got = idsOf(read(s, book))
            assertTrue("[$s]: $got", got != null && 1L in got && 9L !in got)
        }
    }

    @Test fun `a lone concept word before par or the English pay and per stays the concept`() {
        // The review of 9 Dec 2026 (BC-867): with Abdul Baqi, Bahar Din and Awal Sher in the book these read a customer.
        val book = listOf("Abdul Baqi", "Bahar Din", "Awal Sher", "Akbar Khan").mapIndexed { i, s -> Hudhud.Name(i + 1L, s) }
        for (s in listOf("baqi pay karo", "baqi pay karne wale kaun hain", "baqi per customer kitna hai", "bahar per kitna maal gaya",
            "baqi par kitna hai", "baqi pe kitna hai", "اول پر کون ہے")) {
            val got = idsOf(read(s, book))
            assertTrue("[$s]: $got", got == null || got.none { it in 1L..3L })
        }
        // A name that is only Arabic's elative keeps the man before par, alone too.
        assertEquals(listOf(4L), idsOf(read("اکبر پر کتنے پیسے ہیں", book)))
    }
}
