// 4 Dec 2026 (front door, round 4: docs/frontdoor-round4-04dec2026.md, BC-646..BC-653). Every API this file calls, read in the sources:
//   Hudhud.understand(heard, names, topics, language, goods): Ask                      Hudhud.kt (understand -> roundFour)
//   Hudhud.Ask.Count(thing) / Entry / Entries / DidYouMean(options, unsure) / Parties / Person(ids, facet) / Record(facet, ids, window)
//   Hudhud.Ask.Collected(window) / Goods(ids, facet) / Chat / Salaam ; Hudhud.Thing, Hudhud.Facet, Hudhud.RecordFacet, Hudhud.Unsure
//   VoiceEntry.parse(spoken, names, language).amount / .question / .cheque ; VoiceEntry.asksAboutMoney ; VoiceEntry.saysCheque
//   HudhudSense.use(model) (internal); HudhudModelTest.shippedModel()
// Every expected value was measured with the shared harness and the shipped sense on 4 Dec 2026.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The critical wrong-figure and wrong-write class of the owner's cards (round 4): a count of people or goods is never answered in
 * rupees (D61); a question about money that moved never drafts an entry (F17 class); a cheque is never a cash entry (D63); two
 * entries in one sentence are both kept or nothing is drafted; an order to write with no side asks the side (D44.1); a product said
 * in Devanagari or Urdu letters meets its Latin spelling ("सल्फर" is Sulphur); talk and fillers write nothing and open nobody.
 *
 * Invented names and products only (lesson 80; D46.3): Ali Raza and Ali Khan share "Ali"; Kareem Traders is a supplier.
 */
class HudhudRoundFourTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(
        Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Ahmad"), Hudhud.Name(3, "Bilal"), Hudhud.Name(4, "Nadeem"),
        Hudhud.Name(5, "Kareem Traders"), Hudhud.Name(6, "Ali Khan")
    )
    private val goods = listOf(Hudhud.Name(101, "Sulphur"), Hudhud.Name(102, "Salato"), Hudhud.Name(103, "Urea"), Hudhud.Name(104, "Chlorpyrifos"))

    private fun read(s: String): Ask = Hudhud.understand(s, names, emptyList(), "ur-Latn", goods = goods)

    private fun shape(a: Ask): String = when (a) {
        is Ask.Parties -> "Parties" + a.ids.sorted()
        is Ask.Person -> "Person:" + a.facet + a.ids.sorted()
        is Ask.Entry -> "Entry:" + a.amount + ":" + (if (a.isGiven) "gave" else "got") + a.ids.sorted()
        is Ask.Entries -> "Entries[" + a.entries.joinToString(",") { shape(it) } + "]"
        is Ask.DidYouMean -> "Ask(" + a.options.joinToString("|") { shape(it) } + ";" + a.unsure + ")"
        is Ask.Guessed -> "Guessed(" + shape(a.ask) + ")"
        is Ask.Now -> "Now(" + shape(a.ask) + ")"
        is Ask.Count -> "Count:" + a.thing
        is Ask.Record -> "Record:" + a.facet + a.ids.sorted() + ":" + a.window
        is Ask.Goods -> "Goods:" + a.facet + a.ids.sorted()
        else -> a.toString()
    }

    /** A reading that opens a form to write without a tap on a side: an entry or entries (a side asked is a choice, not a draft). */
    private fun drafts(a: Ask): Boolean = when (a) {
        is Ask.Entry, is Ask.Entries -> true
        is Ask.Guessed -> drafts(a.ask)
        is Ask.Now -> drafts(a.ask)
        is Ask.DidYouMean -> a.unsure == null && a.options.any(::drafts)
        else -> false
    }

    /** A money figure: what is owed either way. */
    private fun money(a: Ask): Boolean {
        val i = (a as? Ask.Guessed)?.ask ?: a
        return i is Ask.Figure && (i.kind == VoiceQuestion.Kind.TO_GET || i.kind == VoiceQuestion.Kind.TO_GIVE)
    }

    // ------------------------------------------------------------------------ BC-646: how many people or goods, never rupees (D61)

    @Test fun `a bare count of people or goods is that count`() {
        for (s in listOf("kitne log hain", "kitne customer hain", "mere kitne customer hain", "کتنے کسٹمر ہیں", "कितने कस्टमर हैं")) {
            assertEquals(s, "Count:CUSTOMERS", shape(read(s)))
        }
        assertEquals("Count:SUPPLIERS", shape(read("kitne supplier hain")))
        for (s in listOf("mere paas kitni varieties hain", "mere paas kitni cheezein hain", "kitni items hain", "میرے پاس کتنی چیزیں ہیں",
                "मेरे पास कितनी चीजें हैं")) {
            val a = read(s)
            assertFalse("$s => ${shape(a)} is money", money(a))
            assertEquals(s, "Count:PRODUCTS", shape(a))
        }
    }

    /**
     * A qualified count ("udhaar wale", "zero balance", "dawaiyan") is the answer side's finer count (D61: customers with a balance, at
     * zero, the pesticides — H2's round-4 tally, which the lead places before this gate), so this gate leaves it alone: it never makes
     * such a sentence the whole book's count. Held here only that none of them drafts: the reading itself is the tally's to pin.
     */
    @Test fun `a qualified count is left to the answer side's tally`() {
        for (s in listOf(
            "kitne udhaar wale customer hain", "kitne zero balance wale customers hain", "kitne logon ne udhaar dena hai",
            "kitne logon se paise lene hain", "kitne gahak hain jin ka udhaar hai", "kitne log udhaar par hain",
            "کتنے لوگوں نے ادھار دینا ہے", "कितने लोगों ने उधार देना है", "mere paas kitni dawaiyan hain", "मेरे पास कितनी दवाइयां हैं"
        )) {
            val a = read(s)
            assertFalse("$s => ${shape(a)} drafts", drafts(a))
        }
        // This gate never makes them the whole book's count (the lead's decision; D61's count is the tally's).
        assertFalse(shape(read("kitne log udhaar par hain")) == "Count:CUSTOMERS")
        assertFalse(shape(read("mere paas kitni dawaiyan hain")) == "Count:PRODUCTS")
    }

    @Test fun `how much stays money, and a sum or a threshold is not turned into a count`() {
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("kitna udhaar hai"))
        // Both asked: the sum (BC-622 holds the same).
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("kitne customers ke zimme kitne paise hain"))
        // A threshold: not the count of everyone (the owner's short list L009 and K0349 kept as they were).
        for (s in listOf("Kitne customers ka baqaya 10,000 se zyada hai?", "Kitne logon ka baqaya 50 hazaar se upar hai")) {
            assertFalse(s, read(s) is Ask.Count)
        }
    }

    // ------------------------------------------------------------------- BC-647: a question about money that moved drafts nothing

    @Test fun `a question about money that moved opens no form`() {
        val asked = mapOf(
            "kya Ali ne 500 diye" to "Person:ENTRIES[1, 6]", "Ali ne 500 kab diye" to "Person:LAST_PAYMENT[1, 6]",
            "Ahmad ne 500 diye?" to "Person:ENTRIES[2]", "Ahmad ne 500 diye kya" to "Person:ENTRIES[2]",
            "kya Ahmad ne 500 diye" to "Person:ENTRIES[2]", "did Ali Raza pay 500" to "Person:ENTRIES[1]",
            "when did Ali Raza pay 500" to "Person:LAST_PAYMENT[1]",
            "کیا علی نے 500 دیے" to "Person:ENTRIES[1, 6]", "علی نے 500 کب دیے" to "Person:LAST_PAYMENT[1, 6]",
            "क्या अली ने 500 दिए" to "Person:ENTRIES[1, 6]", "अली ने 500 कब दिए" to "Person:LAST_PAYMENT[1, 6]"
        )
        for ((s, want) in asked) {
            val a = read(s)
            assertFalse("$s drafted ${shape(a)}", drafts(a))
            assertEquals(s, want, shape(a))
        }
        for (s in listOf("kis ne 500 diye", "who paid 500")) assertTrue(s, read(s) is Ask.Collected)
        // A man of the book named before "ne" is his account, never the shop's whole collected figure (9 Dec 2026, BC-884).
        assertEquals("Parties[1, 6]", shape(read("Ali ne kitne diye")))
        assertFalse(drafts(read("kis ko 500 diye")))
    }

    @Test fun `a statement still drafts its entry`() {
        // Two Alis: which man is asked first, the same entry for each (BC-930, the owner's decision of 12 Dec 2026; until 14 Dec this
        // was ONE entry offering both).
        assertEquals("Ask(Entry:500.0:got[6]|Entry:500.0:got[1];PERSON)", shape(read("Ali ne 500 diye")))
        assertEquals("Entry:500.0:got[2]", shape(read("Ahmad ne 500 jama kya")))
        assertEquals("Entry:500.0:got[1]", shape(read("علی رضا نے 500 جمع کیا")))
        assertEquals("Entry:500.0:gave[1]", shape(read("Ali Raza ko 500 diye 5 bori")))
    }

    @Test fun `the voice entry gives no amount for a question, on the Khata microphone too`() {
        for (s in listOf("kya Ali ne 500 diye", "Ali ne 500 kab diye", "kis ne 500 diye", "Ali ne 500 diye?", "کیا علی نے 500 دیے",
                "क्या अली ने 500 दिए", "अली ने 500 कब दिए", "did Ali pay 500")) {
            val p = VoiceEntry.parse(s, names.map { it.name }, "ur-Latn")
            assertTrue(s, p.question)
            assertNull(s, p.amount)
        }
        for (s in listOf("Ali ne 500 diye", "Ahmad ne 500 jama kya", "Ahmad ne 500 jama kia", "علی رضا نے 500 جمع کیا", "Ali Raza ko 500 diye")) {
            val p = VoiceEntry.parse(s, names.map { it.name }, "ur-Latn")
            assertFalse(s, p.question)
            assertEquals(s, 500.0, p.amount!!, 0.0)
        }
    }

    // --------------------------------------------------------------------------------- BC-648: a cheque is never a cash entry (D63)

    @Test fun `a cheque said is never a cash entry`() {
        for (s in listOf("Ahmad ne 5000 ka cheque diya", "aaj Ahmad ne 5000 ka cheque diya", "Ahmad ko 5000 ka cheque diya",
                "Ahmad ne cheque se 5000 diye", "احمد نے 5000 کا چیک دیا", "अहमद ने 5000 का चेक दिया", "Aaj Ahmad ne cheque diya",
                "kya Ahmad ne cheque diya")) {
            val a = read(s)
            assertFalse("$s drafted ${shape(a)}", drafts(a))
            assertTrue("$s => ${shape(a)}", shape(a).startsWith("Record:CHEQUE[2]") || shape(a) == "Parties[2]")
        }
        assertEquals("Record:CHEQUE[2]:TODAY", shape(read("aaj Ahmad ne 5000 ka cheque diya")))
        // The Khata microphone's flag; the cheque's sum stays (its number never: BC-325).
        val p = VoiceEntry.parse("Ahmad ne 5000 ka cheque diya", names.map { it.name })
        assertTrue(p.cheque)
        assertEquals(5000.0, p.amount!!, 0.0)
        // Checking is not a cheque.
        for (s in listOf("Ahmad ne 500 diye check kar lena", "hisaab check karo", "چیک کر لو", "चेक करो")) assertFalse(s, VoiceEntry.saysCheque(s))
    }

    // ----------------------------------------------------------------- BC-649 / BC-650: two entries in one sentence, nothing lost

    @Test fun `two entries in one sentence are both kept`() {
        val two = mapOf(
            "Ali Raza ne 500 diye aur Bilal ne 300 liye" to "Entries[Entry:500.0:got[1],Entry:300.0:gave[3]]",
            "Ali Raza ne 500 diye, Bilal ne 300 liye" to "Entries[Entry:500.0:got[1],Entry:300.0:gave[3]]",
            "Ahmad ko 500 diye, 300 ka maal Bilal ne liya" to "Entries[Entry:500.0:gave[2],Entry:300.0:gave[3]]",
            "Ali Raza ne 500 diye Bilal ne 300 liye" to "Entries[Entry:500.0:got[1],Entry:300.0:gave[3]]",
            "Ali Raza ne 500 diye phir Bilal ne 300 liye" to "Entries[Entry:500.0:got[1],Entry:300.0:gave[3]]",
            "Ali Raza ko 500 aur Bilal ko 300 diye" to "Entries[Entry:500.0:gave[1],Entry:300.0:gave[3]]",
            "Ali Raza se 500 aur Bilal se 300 liye" to "Entries[Entry:500.0:got[1],Entry:300.0:got[3]]",
            "Ahmad ko 500 diye aur Bilal ko 300" to "Entries[Entry:500.0:gave[2],Entry:300.0:gave[3]]",
            "Ahmad ne 500 diye aur 300 ka maal liya" to "Entries[Entry:500.0:got[2],Entry:300.0:gave[2]]",
            "علی رضا نے 500 دیے اور بلال نے 300 لیے" to "Entries[Entry:500.0:got[1],Entry:300.0:gave[3]]"
        )
        for ((s, want) in two) assertEquals(s, want, shape(read(s)))
    }

    @Test fun `two entries that cannot be cut apart draft nothing`() {
        for (s in listOf("Ahmad 500 Bilal 300 diye", "Ahmad se 500 liye aur Bilal ko 300", "Ahmad ko 500 diye aur Bilal se 300")) {
            assertEquals(s, "Parties[2, 3]", shape(read(s)))
        }
        // Two bare names with one verb: no case marker to lend it by, so nothing is guessed.
        assertEquals("Parties[2, 3]", shape(read("Ahmad 500 aur Bilal 300 diye")))
        // A count of goods or a day is no second amount, and "Ali Raza" is never also Ali Khan.
        assertEquals("Entry:500.0:gave[1]", shape(read("Ali Raza ko 500 diye 10 tareekh ko")))
        // Two figures side by side with one verb (9 Dec 2026, BC-895): never the first alone. Several entries only when each has its own
        // verb, or shares the next one's by "aur" (10 Dec 2026, BC-897): "500 300 diye" may be one sum said twice — nothing drafted.
        assertEquals("Parties[1]", shape(read("Ali Raza 500 300 diye")))
        assertEquals("Entries[Entry:500.0:gave[1],Entry:300.0:gave[1]]", shape(read("Ali Raza ko 500 aur 300 diye")))
        // Two people but one sum ("5 bori" is a count of goods): one amount for two men is not one entry either (BC-896) — both accounts.
        assertEquals("Parties[1, 3]", shape(read("Ali Raza aur Bilal ko 500 diye 5 bori")))
        // A half with neither a name nor a verb ("300 kal" may be a promise) is no second entry.
        assertEquals("Entry:500.0:gave[1]", shape(read("Ali Raza ko 500 diye, 300 kal")))
    }

    // -------------------------------------------------------------------------- BC-651: an order to write with no side asks the side

    @Test fun `an order to write an amount with no side asks the side`() {
        for ((s, id) in listOf(
            "Ali Raza ke khate mein 500 likh do" to 1L, "Ali Raza ke khate mein 500 daal do" to 1L, "Ali Raza ke khate mein 500 add kar do" to 1L,
            "Ali Raza ka 500 likh do" to 1L, "Ali Raza 500 likh do" to 1L, "Ahmad ke naam 500 likh do" to 2L, "Ahmad ke 500 likh lo" to 2L,
            "علی رضا کے کھاتے میں 500 لکھ دو" to 1L, "Kareem Traders ke khate mein 50000 udhaar likh do" to 5L,
            "Ali Raza ke khate mein 500 jama likh do" to 1L
        )) {
            val a = read(s)
            assertTrue("$s => ${shape(a)}", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.SIDE)
            a as Ask.DidYouMean
            assertTrue(s, a.options.all { it is Ask.Entry && it.ids == listOf(id) })
        }
        // Told not to write: no form.
        assertFalse(drafts(read("Ali Raza ke khate mein 500 mat likho")))
    }

    // ------------------------------------------------------------------- BC-652: a product's name across scripts (Devanagari, Urdu)

    @Test fun `a product said in Devanagari or Urdu letters meets its Latin spelling`() {
        val met = mapOf(
            "सल्फर कितना है" to "Goods:STOCK[101]", "सल्फ़र का रेट क्या है" to "Goods:PRICE[101]", "سلفر کتنا ہے" to "Goods:STOCK[101]",
            "सलाटू कितना है" to "Goods:STOCK[102]", "सलाटो का रेट" to "Goods:PRICE[102]", "سلاٹو کتنا ہے" to "Goods:STOCK[102]",
            "क्लोरपायरीफॉस कितना है" to "Goods:STOCK[104]", "यूरिया कितना है" to "Goods:STOCK[103]", "sulphur kitna hai" to "Goods:STOCK[101]"
        )
        for ((s, want) in met) assertEquals(s, want, shape(read(s)))
    }

    // --------------------------------------------------------------- BC-653: talk and fillers open nobody and write nothing (verify)

    @Test fun `talk and fillers open nobody and write nothing`() {
        for (s in listOf("haan yaar", "haan ji", "walekum salaam", "yaar", "theek hai", "haan ji theek hai", "achha ji", "ok ji",
                "ہاں جی", "ٹھیک ہے", "हाँ जी", "ठीक है")) {
            val a = read(s)
            assertFalse("$s drafted ${shape(a)}", drafts(a))
            assertFalse("$s opened ${shape(a)}", a is Ask.Parties || a is Ask.Person)
        }
    }

    @Test fun `an order to remember with only a man named asks before opening him`() {
        for ((s, want) in listOf(
            "yaad karo Nadeem chacha" to "Ask(Person:DETAILS[4];null)", "yaad karo Ahmad bhai" to "Ask(Person:DETAILS[2];null)",
            "Ahmad bhai ko yaad karo" to "Ask(Parties[2];null)"
        )) assertEquals(s, want, shape(read(s)))
        // Something asked of him stands.
        assertEquals("Parties[4]", shape(read("yaad karo Nadeem chacha ka hisaab")))
    }
}
