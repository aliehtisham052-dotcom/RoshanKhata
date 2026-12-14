// 2 Dec 2026, BC-595..599 (docs/voiceentry-talkwords-02dec2026.md). Every API this file calls, read in the sources first:
//   VoiceEntry.nameWords(spoken): List<String>; VoiceEntry.parse(spoken, knownNames, language): Parsed       VoiceEntry.kt
//   VoiceEntry.talkWords(): Set<String>                                                                     VoiceEntry.kt
//   NameSearch.confidentMatch(items, words, nameOf) / scoreSpoken(items, words, nameOf)                     ui/NameSearch.kt
//   Hudhud.understand(heard, names, topics, language, goods): Ask; Hudhud.Name(id, name); Ask.Entry(ids)    Hudhud.kt
//   HudhudSense.use(model), HudhudModelTest.shippedModel() (jvmSharedTest)                                  as HudhudCasualNameTest
// Every expected value was MEASURED on 2 Dec 2026 with the shared harness (lesson 93); CI's :shared:desktopTest is its first
// Gradle run. Names and sentences are invented.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.NameSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A talk word at the start of a voice entry ("yaar", "bas", "acha", "haan", "theek hai", "ji", "salaam", "shukriya"...) was the
 * start of a customer's name: the entry form pre-filled a WRONG person behind Save — "bas 200 diye" Bashir, "acha 500 liye"
 * Achhan, "haan, 500 diye" Hanif, "yaar ahmad ko 500 diye" Yar Muhammad, "ٹھیک ہے 300 دیے" Theekedar, and "ahmad ko bas 200 diye"
 * Bashir Ahmad. A talk word is now a name's word only when the sentence makes it one (a link word after it, a name's own end
 * after it, or a calling word right after a name), so the owner is asked instead; the real person is never lost.
 */
class VoiceEntryTalkWordsTest {
    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private fun ns(base: Long, vararg s: String) = s.mapIndexed { i, n -> Hudhud.Name(base + i, n) }

    /** A book where every talk word begins somebody's name. */
    private val talk = ns(1, "Yar Muhammad", "Bashir Ahmad", "Achhan Khan", "Hanif Butt", "Theekedar Aslam", "Abdul Ghafoor",
        "Salamat Ali", "Shukar Din", "Ahmad Raza", "Wahid Ali", "Sunny Traders", "Ustad Karim", "Dost Muhammad", "Jan Muhammad")

    /** Customers whose whole name IS a talk word. */
    private val exact = ns(31, "Haan", "Bas", "Yaar", "Theek", "Bashir", "Hanif", "Ahmad Raza", "Abdul Ghafoor")

    /** Names that end with a calling word. */
    private val plain = ns(91, "Ahmad Raza", "Ali Khan", "Abdul Ghafoor", "Muhammad Aslam", "Allah Yar", "Ali Jan", "Bashir Bhai", "Sher Muhammad")

    private val urdu = ns(51, "یار محمد", "بشیر احمد", "اچھن خان", "حنیف بٹ", "ٹھیکیدار اسلم", "عبدالغفور", "احمد رضا")
    private val hindi = ns(71, "यार मुहम्मद", "बशीर अहमद", "ठेकेदार असलम", "हनीफ बट", "अहमद रज़ा")

    /** The Khata microphone's decision (KhataActivity.readSpoken): one customer pre-filled, or null (the picker asks). */
    private fun khata(heard: String, book: List<Hudhud.Name>): String? =
        NameSearch.confidentMatch(book, VoiceEntry.nameWords(heard)) { it.name }?.name

    /** The customers Hudhud's entry opens on (one pre-filled, several offered, none: the whole book offered). */
    private fun hudhud(heard: String, book: List<Hudhud.Name>, language: String = "ur-Latn"): List<String> {
        val a = Hudhud.understand(heard, book, emptyList(), language)
        // One entry, or which man asked first when the words fit several (BC-930): the men it offers.
        val e = if (a is Hudhud.Ask.Entry || a is Hudhud.Ask.DidYouMean) HudhudOffered.entry(a) else null
        assertTrue("$heard -> $a", e != null)
        return e!!.ids.map { id -> book.first { it.id == id }.name }
    }

    @Test fun `the reported sentences pre-fill nobody on the Khata microphone`() {
        for (s in listOf("bas 200 diye", "acha 500 liye", "achha 500 diye", "haan, 500 diye", "han 300 liye", "theek hai 300 diye",
            "theek 300 diye", "yaar 500 diye", "ji 500 diye", "salaam 500 diye", "shukriya 200 diye", "wah 300 diye", "chalo 400 diye",
            "sun 500 diye", "suno 500 diye", "dekho 600 liye", "ustad 300 diye", "dost 300 diye", "bhai jaan 500 diye",
            "acha theek hai 500 diye", "haan ji 300 diye", "bas yaar 500 diye", "allah ka shukar 500 diye")) {
            assertEquals(s, emptyList<String>(), VoiceEntry.nameWords(s))
            assertNull(s, khata(s, talk))
        }
    }

    @Test fun `urdu and hindi talk words pre-fill nobody`() {
        for (s in listOf("ٹھیک ہے 300 دیے", "بس 300 دیے", "اچھا 300 دیے", "ہاں، 500 لیے", "یار 300 دیے", "شکریہ 300 دیے", "سلام 300 دیے",
            "استاد 300 دیے", "دوست 300 دیے", "اچھا ٹھیک ہے 300 دیے")) {
            assertEquals(s, emptyList<String>(), VoiceEntry.nameWords(s))
            assertNull(s, khata(s, urdu))
        }
        for (s in listOf("बस 300 दिए", "अच्छा 300 दिए", "हाँ 300 दिए", "हां 300 दिए", "ठीक है 300 दिए", "यार 300 दिए", "शुक्रिया 300 दिए")) {
            assertEquals(s, emptyList<String>(), VoiceEntry.nameWords(s))
            assertNull(s, khata(s, hindi))
        }
    }

    @Test fun `a talk word before a real name leaves the real name`() {
        assertEquals(listOf("ahmad"), VoiceEntry.nameWords("yaar ahmad ko 500 diye"))
        assertEquals("Ahmad Raza", khata("yaar ahmad ko 500 diye", plain))
        assertEquals("Abdul Ghafoor", khata("bas ghafoor ko 500 diye", talk))
        assertEquals("Hanif Butt", khata("acha hanif ko 500 diye", talk))
        assertEquals("Abdul Ghafoor", khata("theek hai, ghaf ne 300 diye", talk))
        assertEquals("Bashir Ahmad", khata("ustad bashir ko 500 diye", talk))
        assertEquals(listOf("ghaf"), VoiceEntry.nameWords("theek hai, ghaf 500"))
        assertEquals(listOf("احمد"), VoiceEntry.nameWords("یار احمد کو 500 دیے"))
        assertEquals(listOf("बशीर"), VoiceEntry.nameWords("बस बशीर को 500 दिए"))
    }

    @Test fun `a talk word after the name or in the middle is talk too`() {
        assertEquals(listOf("ahmad"), VoiceEntry.nameWords("ahmad ko bas 200 diye"))
        assertEquals(listOf("ahmad"), VoiceEntry.nameWords("ahmad ko 500 diye yaar"))
        assertEquals(listOf("ghafoor"), VoiceEntry.nameWords("ghafoor bas 200 diye"))
        assertEquals(listOf("ghafoor"), VoiceEntry.nameWords("ghafoor ne acha 300 diye"))
        assertEquals(listOf("ahmad"), VoiceEntry.nameWords("ahmad, yaar 500 diye"))
        assertEquals(listOf("احمد"), VoiceEntry.nameWords("احمد کو بس 200 دیے"))
        // "ahmad ko bas 200 diye" was Bashir Ahmad alone: now Ahmad Raza and Bashir Ahmad, both said "ahmad", are asked.
        assertNull(khata("ahmad ko bas 200 diye", talk))
    }

    @Test fun `a talk word the sentence ties to the money is the name`() {
        assertEquals(listOf("haan"), VoiceEntry.nameWords("haan ko 500 diye"))
        assertEquals(listOf("bas"), VoiceEntry.nameWords("bas ne 500 diye"))
        assertEquals(listOf("haan"), VoiceEntry.nameWords("main ne haan ko 500 diye"))
        assertEquals(listOf("ہاں"), VoiceEntry.nameWords("ہاں کو 500 دیے"))
        // The man named exactly so is offered first: never dropped.
        val first = NameSearch.scoreSpoken(exact, VoiceEntry.nameWords("haan ko 500 diye")) { it.name }.first().item.name
        assertEquals("Haan", first)
        assertTrue(hudhud("haan ko 500 diye", exact).contains("Haan"))
        assertTrue(hudhud("bas ko 500 diye", exact).contains("Bas"))
    }

    @Test fun `a talk word that begins a name said whole stays`() {
        assertEquals(listOf("yaar", "muhammad"), VoiceEntry.nameWords("yaar muhammad ko 500 diye"))
        assertEquals("Yar Muhammad", khata("yaar muhammad ko 500 diye", talk))
        assertEquals("Yar Muhammad", khata("yar muhammad se 700 liye", talk))
        assertEquals("Dost Muhammad", khata("dost muhammad ko 500 diye", talk))
        assertEquals("Shukar Din", khata("shukar din ko 500 diye", talk))
        assertEquals("Jan Muhammad", khata("jan muhammad ko 500 diye", talk))
        assertEquals(listOf("یار", "محمد"), VoiceEntry.nameWords("یار محمد کو 500 دیے"))
        assertEquals(listOf("यार", "मुहम्मद"), VoiceEntry.nameWords("यार मुहम्मद को 500 दिए"))
        // A pause between them: the talk, then the name.
        assertEquals(listOf("muhammad", "aslam"), VoiceEntry.nameWords("yaar, muhammad aslam ko 500 diye"))
        // Names that are no talk words are never touched.
        assertEquals("Bashir Ahmad", khata("bashir ko 500 diye", talk))
        assertEquals("Theekedar Aslam", khata("theekedar ko 500 diye", talk))
        assertEquals("Achhan Khan", khata("achhan ko 500 diye", talk))
        assertEquals("Salamat Ali", khata("salamat ali ko 500 diye", talk))
    }

    @Test fun `a calling word right after a name stays with the name`() {
        assertEquals(listOf("ali", "jan"), VoiceEntry.nameWords("ali jan 500 diye"))
        assertEquals("Ali Jan", khata("ali jan 500 diye", plain))
        assertEquals(listOf("allah", "yar"), VoiceEntry.nameWords("allah yar 400 liye"))
        assertEquals("Allah Yar", khata("allah yar 400 liye", plain))
        assertEquals("Bashir Bhai", khata("bashir bhai 600 diye", plain))
        // A phrase of the talk is talk whole, but "allah" of a name is the name's.
        assertEquals(listOf("allah", "yar"), VoiceEntry.nameWords("allah yar ko 500 diye"))
        assertEquals(emptyList<String>(), VoiceEntry.nameWords("khuda hafiz 500 diye"))
    }

    @Test fun `the parsed party is a talk word only said whole`() {
        val book = talk.map { it.name }
        assertNull(VoiceEntry.parse("theek hai, ghaf 500", book).partyName)
        assertNull(VoiceEntry.parse("bas 200 diye", book).partyName)
        assertNull(VoiceEntry.parse("ٹھیک ہے 300 دیے", urdu.map { it.name }).partyName)
        assertEquals("Ustad Karim", VoiceEntry.parse("ustad karim ko 500 diye", book).partyName)
        assertEquals("Yar Muhammad", VoiceEntry.parse("yar muhammad ko 500 diye", book).partyName)
        assertEquals("Haan", VoiceEntry.parse("haan ko 500 diye", exact.map { it.name }).partyName)
        // A one-word name that IS a talk word, said with nothing to tie it: findParty's whole-name match still finds him, as it
        // did before the talk rule (partyName has no app caller; the Khata microphone and Hudhud ask instead).
        assertEquals("Haan", VoiceEntry.parse("haan 500 diye", listOf("Haan", "Hanif Butt")).partyName)
    }

    @Test fun `hudhud's entry pre-fills nobody for the talk and the right man for a name`() {
        assertEquals(emptyList<String>(), hudhud("bas 200 diye", talk))
        assertEquals(emptyList<String>(), hudhud("acha 500 liye", talk))
        assertEquals(emptyList<String>(), hudhud("haan, 500 diye", talk))
        assertEquals(emptyList<String>(), hudhud("ٹھیک ہے 300 دیے", urdu, "ur"))
        assertEquals(listOf("Abdul Ghafoor"), hudhud("theek hai, ghaf 500 diye", talk))
        assertEquals(listOf("Ahmad Raza"), hudhud("yaar ahmad ko 500 diye", plain))
        assertEquals(listOf("Yar Muhammad"), hudhud("yaar muhammad ko 500 diye", talk))
        assertTrue(hudhud("ahmad ko bas 200 diye", talk).containsAll(listOf("Ahmad Raza", "Bashir Ahmad")))
    }

    @Test fun `the amount and the side never move`() {
        val book = talk.map { it.name }
        for ((s, amount, given) in listOf(Triple("bas 200 diye", 200.0, true), Triple("haan, 500 liye", 500.0, false),
            Triple("yaar ahmad ko 500 diye", 500.0, true), Triple("theek hai, ghafoor ne 300 diye", 300.0, false),
            Triple("ٹھیک ہے 300 دیے", 300.0, true), Triple("बस 300 दिए", 300.0, true))) {
            val p = VoiceEntry.parse(s, book)
            assertEquals(s, amount, p.amount!!, 0.0)
            assertEquals(s, given, p.isGiven)
        }
    }

    /** Names that begin or end with a talk word, said whole (BC-628, CI 3 Dec 2026: "Jan Test ne 500 diye" offered all five Tests). */
    private val callers = listOf("Yar Test", "Ustad Test", "Dost Test", "Jan Test", "Sahib Test", "Ali Raza", "Ali Khan", "Bashir Ahmad")

    @Test fun `with the book a talk word that is two words of a name said whole stays`() {
        val book = callers.mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
        for (n in listOf("Jan Test", "Yar Test", "Ustad Test", "Dost Test", "Sahib Test")) {
            for (s in listOf("$n ne 500 diye", "$n ko 500 diye", "${n.lowercase()} se 700 liye", "$n 500 diye")) {
                val w = VoiceEntry.nameWords(s, callers)
                assertEquals(s, n.lowercase().split(' '), w)
                assertEquals(s, n, NameSearch.confidentMatch(book, w) { it.name }?.name)
            }
        }
        // "yaar" + "test" is Yar Test; "yaar" said for "Yar" alone is still talk.
        assertEquals(listOf("yaar", "test"), VoiceEntry.nameWords("yaar test ko 500 diye", callers))
        // A filler that ends a name, after it: Malik Haan.
        assertEquals(listOf("malik", "haan"), VoiceEntry.nameWords("malik haan 500 diye", listOf("Malik Haan", "Malik Zaheer")))
        // Urdu and Hindi names said whole.
        assertEquals(listOf("جان", "عباس"), VoiceEntry.nameWords("جان عباس کو 500 دیے", listOf("یار عباس", "جان عباس", "احمد رضا")))
        assertEquals(listOf("जान", "अब्बास"), VoiceEntry.nameWords("जान अब्बास को 500 दिए", listOf("यार अब्बास", "जान अब्बास")))
    }

    @Test fun `with the book a talk word that only begins a name is still talk`() {
        val talkNames = talk.map { it.name }
        // Yar Muhammad holds "yar" but not "yar ahmad": the entry is Ahmad's (BC-596 held with the book too).
        assertEquals(listOf("ahmad"), VoiceEntry.nameWords("yaar ahmad ko 500 diye", talkNames))
        assertEquals(emptyList<String>(), VoiceEntry.nameWords("bas 200 diye", talkNames))
        assertEquals(listOf("ahmad"), VoiceEntry.nameWords("ahmad ko bas 200 diye", talkNames))
        assertEquals(listOf("ghaf"), VoiceEntry.nameWords("theek hai, ghaf 500", talkNames))
        // A pause between them: the talk, then the name, even when the pair is a name.
        assertEquals(listOf("test"), VoiceEntry.nameWords("jan, test ne 500 diye", callers))
        // A book that does hold "Yar Ahmad": then it is his.
        val withYarAhmad = talkNames + "Yar Ahmad"
        assertEquals(listOf("yaar", "ahmad"), VoiceEntry.nameWords("yaar ahmad ko 500 diye", withYarAhmad))
        // Without the book, as before.
        assertEquals(listOf("test"), VoiceEntry.nameWords("Jan Test ne 500 diye"))
        assertEquals(VoiceEntry.nameWords("Jan Test ne 500 diye"), VoiceEntry.nameWords("Jan Test ne 500 diye", null))
    }

    @Test fun `the parsed party with the book finds a name said whole`() {
        assertEquals("Jan Test", VoiceEntry.parse("Jan Test ne 500 diye", callers).partyName)
        assertEquals("Sahib Test", VoiceEntry.parse("sahib test ko 500 diye", callers).partyName)
        // Part of a longer name: the pair keeps "jan", so "jan test" begins Jan Test Wala (without it only "test" was left).
        assertEquals("Jan Test Wala", VoiceEntry.parse("jan test ko 500 diye", listOf("Jan Test Wala", "Yar Test Wala")).partyName)
    }

    @Test fun `the list is shared with any reader that wants it`() {
        val w = VoiceEntry.talkWords()
        for (t in listOf("bas", "haan", "theek", "yaar", "ٹھیک", "بس", "बस", "ठीक")) assertTrue(t, t in w)
        // Not the words of a phrase: "allah" and "hafiz" begin names.
        assertTrue("allah" !in w && "hafiz" !in w)
    }
}
