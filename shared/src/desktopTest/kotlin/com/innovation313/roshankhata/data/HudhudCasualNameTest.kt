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
 *  - the cases where today's engine is WRONG, written as known-gap tests: each asserts TODAY's (wrong) reading with a comment
 *    "KNOWN GAP G<n>: flips when the front door lands". When the front door (docs/frontdoor-audit-01dec2026.md section 4) or any
 *    fix makes the sentence talk, that assertion fails ON PURPOSE: move the sentence into the talk table above and delete it here.
 *    The project has no @Ignore convention (grep of desktopTest and jvmSharedTest, 2 Dec 2026: none), so the gaps are pinned, not
 *    skipped — a gap that silently changes into another wrong person is caught too.
 *
 * Invented names only (lesson 80): "Yar Test", "Ustad Test", "Dost Test", "Jan Test", "Sahib Test", "Ali Raza", "Ali Khan",
 * "Bashir Ahmad". The sentences are claude-input shapes, never a sealed or exam row (D25).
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

    // --------------------------------------------------------------------------------------- known gaps: today WRONG, pinned

    @Test
    fun `KNOWN GAP G1 - small talk with yaar, dost or jaan opens the customer named by the word`() = expect(callers, listOf(
        // KNOWN GAP G1: flips when the front door lands. Right answer: talk (HOW_ARE_YOU), never an account. Today: the phrase is
        // not a talk phrase ("scene" is in no talk list, Hudhud.kt:4926-4927), so the call word becomes a loose name
        // (whoIsNamed, Hudhud.kt:4036-4053; CALLS_AS_NAMES Hudhud.kt:5231-5240) and the account opens (Hudhud.kt:2633).
        "kya scene hai yaar" to Ask.Parties(listOf(1L)),
        "kya scene hai dost" to Ask.Parties(listOf(3L)),
        "kya scene hai jaan" to Ask.Parties(listOf(4L)),
        "aur dost, kya scene hai" to Ask.Parties(listOf(3L)),
        // KNOWN GAP G1: flips when the front door lands. A salaam with a call word is a greeting; "salaam" alone is Salaam and
        // "shukriya yaar" is THANKS (above), but "salaam <call word>" opens the man named by the word.
        "salaam yaar" to Ask.Parties(listOf(1L)),
        "salaam dost" to Ask.Parties(listOf(3L)),
        "salaam jaan" to Ask.Parties(listOf(4L)),
        "salaam sahib" to Ask.Parties(listOf(5L))
    ))

    @Test
    fun `KNOWN GAP G2 - ustad is not a filler word, so thanks, praise or a greeting with it opens Ustad Test`() =
        expect(callers, listOf(
            // KNOWN GAP G2: flips when the front door lands. "ustad" is in CALLS_AS_NAMES but not in FILLER (Hudhud.kt:5051-5053),
            // so "shukriya ustad" is not whole talk while "shukriya yaar" is; the name branch opens Ustad Test.
            "shukriya ustad" to Ask.Parties(listOf(2L)),
            "thanks ustad" to Ask.Parties(listOf(2L)),
            "wah ustad" to Ask.Parties(listOf(2L)),
            "salaam ustad" to Ask.Parties(listOf(2L)),
            "kya scene hai ustad" to Ask.Parties(listOf(2L)),
            "aur ustad, kya scene hai" to Ask.Parties(listOf(2L))
        ))

    @Test
    fun `KNOWN GAP G5 - a short ordinary word beside a call word reaches a name it begins`() = expect(callers, listOf(
        // KNOWN GAP G5: flips when the front door lands. "bas" (only) begins "Bashir Ahmad"; "bas theek hoon" alone is talk (below),
        // but with "yaar" the sentence is not whole talk and "bas" is searched as a name (namedIn, Hudhud.kt:5169-5173;
        // shortOrdinaryPrefix guards only words the sense bank taught, Hudhud.kt:3994-3997). A new instance of G5's class with a
        // three-letter word; found by this file's measurement, not in docs/casual-talk-gap.md.
        "yaar bas theek hoon" to Ask.Parties(listOf(8L))
    ))

    @Test
    fun `the same short word without the call word is talk - the control of G5`() = expect(callers, listOf(
        "bas theek hoon" to chat(Talk.HOW_ARE_YOU)
    ))

    // --------------------------------------------------------------------------------------- the gap is the book's names

    @Test
    fun `in a book with nobody named by the call words the same sentences open nobody`() {
        // The hard zero above needs a name in the book: here the same sentences name no one. Not every reading is right (see the
        // known gap below), but none opens a person.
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
    fun `KNOWN GAP G1 - with no name to collide, kya scene hai is still not talk`() = expect(plain, listOf(
        // KNOWN GAP G1: flips when the front door lands. The phrase gap of docs/trace-casual-name-01dec2026.md (point D): "kya scene
        // hai" is in no talk list, so the sense guesses a data reading (SAFE_GUESS of low stock). Medium, not a hard zero: no
        // person, product, amount or side.
        "kya scene hai yaar" to Ask.Guessed(Ask.Status(Hudhud.StatusOf.LOW_STOCK)),
        "kya scene hai" to Ask.Guessed(Ask.Status(Hudhud.StatusOf.LOW_STOCK))
    ))
}
