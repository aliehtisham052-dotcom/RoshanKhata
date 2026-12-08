package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.AboutTopic
import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Three open faults of 7 Dec 2026, each a class read in Roman Urdu, Urdu letters and Devanagari (8 Dec 2026):
 *
 *  - BC-808: a count of goods is never money. "Ali Raza ne 2 bori urea li" drafted Rs 2; now the entry is drafted with NO amount
 *    (the form asks for it) and the goods said kept for its note; a price said too is the amount; a rate per unit is never a total.
 *    On the Khata microphone (VoiceEntry) as in Hudhud.
 *  - BC-778: Hindi's "most" written as two words ("सब से कम उधार किस का है") reads as the one word does, never the shop's total.
 *  - BC-779: a name word that is also a concept, straight after a superlative ("sab se awal kaun hai" with a customer Awal), reads as
 *    a book without that man reads it; unframed ("Awal ka khata", "Awal ko 500 diye") it is still the man.
 *
 * Invented names, goods and amounts only (lesson 80).
 */
class HudhudCountsAndFramesTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(
        Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Bashir Ahmad"), Hudhud.Name(3, "Kallay Traders"), Hudhud.Name(6, "علی رضا"),
        Hudhud.Name(7, "अली रज़ा"), Hudhud.Name(8, "Awal Khan"), Hudhud.Name(9, "اول دین"), Hudhud.Name(10, "अव्वल सिंह")
    )
    private val goods = listOf(Hudhud.Name(100, "Urea"), Hudhud.Name(101, "DAP"), Hudhud.Name(102, "یوریا"), Hudhud.Name(103, "यूरिया"))

    private fun read(s: String, book: List<Hudhud.Name> = names): Ask = Hudhud.understand(s, book, emptyList(), null, goods, null, emptyList())
    private fun plain(a: Ask): Ask = when (a) {
        is Ask.Guessed -> plain(a.ask)
        is Ask.Now -> plain(a.ask)
        else -> a
    }

    // ------------------------------------------------------------------------------------------- BC-808: a count is never money

    @Test fun `goods said with a count and no price draft an entry with no amount, the goods kept, in every script`() {
        val cases = listOf(
            Triple("Ali Raza ne 2 bori urea li", 1L, "2 bori urea"),
            Triple("urea 20 bori Ali Raza ko di", 1L, "urea 20 bori"),
            Triple("Ali Raza ko 2 bori urea di", 1L, "2 bori urea"),
            Triple("Ali Raza ne 3 litre dawai li", 1L, "3 litre"),
            Triple("Ali Raza ko 20kg cheeni di", 1L, "20kg"),
            Triple("Ali Raza ne teen bag DAP liye", 1L, "teen bag DAP"),
            Triple("Ali Raza ko 4 packet diye", 1L, "4 packet"),
            Triple("Ali Raza ko 6 bottle di", 1L, "6 bottle"),
            Triple("Ali Raza ko 2 carton diye", 1L, "2 carton"),
            Triple("Ali Raza ko 3 dabba diye", 1L, "3 dabba"),
            Triple("Ali Raza ko 2 mann gandum di", 1L, "2 mann"),
            Triple("علی رضا نے 2 بوری یوریا لی", 6L, "2 بوری یوریا"),
            Triple("علی رضا کو دو بوری یوریا دی", 6L, "دو بوری یوریا"),
            Triple("अली रज़ा ने 2 बोरी यूरिया ली", 7L, "2 बोरी यूरिया"),
            Triple("अली रज़ा ने दो बोरी यूरिया ली", 7L, "दो बोरी यूरिया"),
            Triple("अली रज़ा को 5 किलो चीनी दी", 7L, "5 किलो")
        )
        for ((s, id, said) in cases) {
            val a = plain(read(s))
            assertTrue("$s read as $a", a is Ask.Entry)
            a as Ask.Entry
            assertFalse("$s: a count is no amount ($a)", a.priced)
            assertEquals("$s: no amount at all", 0.0, a.amount, 0.0)
            assertTrue("$s: the shop gave the goods", a.isGiven)
            assertEquals("$s: the man named", listOf(id), a.ids)
            assertEquals("$s: the goods said", said, a.goods)
        }
    }

    @Test fun `goods asked about, promised or denied open no form`() {
        for (s in listOf("kya Ali Raza ne 2 bori urea li", "Ali Raza ne 2 bori urea li?", "Ali Raza ne kitni bori urea li",
            "क्या अली रज़ा ने 2 बोरी यूरिया ली", "کیا علی رضا نے 2 بوری یوریا لی؟",
            // A promise or a denial is no goods that moved (BC-113, BC-321): the same rules as an amount's.
            "Ali Raza kal 2 bori urea lega", "Ali Raza ne 2 bori urea nahi li")) {
            val a = plain(read(s))
            assertFalse("$s opened a form: $a", a is Ask.Entry || a is Ask.Entries)
        }
    }

    @Test fun `a price said with the goods is the amount, a rate per unit is never a total`() {
        val priced = listOf(
            "Ali Raza ne 2 bori urea 9000 ki li" to 9000.0, "Ali Raza ko 5 bag DAP diye 25000 ke" to 25000.0,
            "Ali Raza ko 2 bori di 9000 ki" to 9000.0, "Ali Raza ko 500 ka 1 packet diya" to 500.0,
            "علی رضا کو 2 بوری یوریا 9000 کی دی" to 9000.0, "अली रज़ा को 2 बोरी यूरिया 9000 की दी" to 9000.0
        )
        for ((s, amount) in priced) {
            val a = plain(read(s))
            assertTrue("$s read as $a", a is Ask.Entry && a.priced && a.amount == amount && a.goods != null)
        }
        // "4500 ki bori" beside a count is the rate of one bag: the total is not said, so there is none (never Rs 4,500 for two bags).
        // With no count said it is the one bag's price, which is the amount (BC-825, HudhudUnitsAndRatesTest).
        for (s in listOf("Ali Raza ko 2 bori urea 4500 ki bori di", "Ali Raza ko 2 bori 4500 per bori di")) {
            val a = plain(read(s))
            assertTrue("$s read as $a", a is Ask.Entry && !a.priced && a.rate)
        }
    }

    @Test fun `two men's goods are two entries, each his own, never one man's with both`() {
        val a = plain(read("Ali Raza ko 1 bori di aur Bashir Ahmad ko 2 bori di"))
        assertTrue("read as $a", a is Ask.Entries)
        val e = (a as Ask.Entries).entries
        assertEquals(listOf(listOf(1L), listOf(2L)), e.map { it.ids })
        assertEquals(listOf("1 bori", "2 bori"), e.map { it.goods })
        assertTrue(e.none { it.priced })
        // Goods taken and money paid in one sentence: the goods with no amount, the payment its own entry.
        val b = plain(read("Ali Raza ne 2 bori urea li aur 500 diye"))
        assertTrue("read as $b", b is Ask.Entries)
        val (goodsTaken, paid) = (b as Ask.Entries).entries
        assertTrue(!goodsTaken.priced && goodsTaken.isGiven && goodsTaken.goods == "2 bori urea")
        assertTrue(paid.priced && paid.amount == 500.0 && !paid.isGiven && paid.goods == null)
    }

    @Test fun `money said plainly, stock that came in and money for goods keep their readings`() {
        assertEquals(Ask.Entry(500.0, true, listOf(1), listOf("ali", "raza")), plain(read("Ali Raza ko 500 diye")))
        // Roman "tin" is also "three": "3000 tin din pehle" stays Rs 3,000 (it is no unit of goods).
        val t = plain(read("Ali Raza ne 3000 tin din pehle diye"))
        assertTrue("read as $t", t is Ask.Entry && t.amount == 3000.0 && t.goods == null)
        for (s in listOf("dealer se 20 bori udhaar li", "maal aa gaya 20 bori urea", "Kallay Traders se 30 bori DAP aa gayi")) {
            assertEquals(s, Ask.About(AboutTopic.STOCK_IN), plain(read(s)))
        }
        val m = plain(read("Ali Raza se 5000 aaye urea ke"))
        assertTrue("read as $m", m is Ask.Entry && m.amount == 5000.0 && !m.isGiven)
    }

    @Test fun `the Khata microphone reads no count as money either`() {
        for (s in listOf("Ali ko 2 bori urea di", "Ali ko do bori urea di", "Ali ne 20 bag liye", "علی کو 2 بوری دی", "अली को 2 बोरी दी",
            "Ali ko 20kg di", "Ali ko 2 bori 4500 ki bori di")) {
            assertNull("$s: a count is no amount", VoiceEntry.parse(s, listOf("Ali")).amount)
        }
        assertEquals(9000.0, VoiceEntry.parse("Ali ko 2 bori urea 9000 ki di", listOf("Ali")).amount!!, 0.0)
        assertEquals(500.0, VoiceEntry.parse("Ali ko 500 diye", listOf("Ali")).amount!!, 0.0)
        assertEquals(1500.0, VoiceEntry.parse("Ali ko 1500 diye", listOf("Ali")).amount!!, 0.0)
        // Stock's readers and the amount reader keep ONE list of units (BC-812's, now VoiceEntry's).
        val hudhud = File(HudhudRealPages.root, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/Hudhud.kt").readText()
        assertFalse("Hudhud keeps a second list of units", "W_UNITS" in hudhud)
        assertTrue("Hudhud's unit reader asks VoiceEntry's reading", "VoiceEntry.goodsReading(" in hudhud && "VoiceEntry.goodsSaid(" in hudhud)
    }

    @Test fun `with no amount the card shows none and the form opens empty, by the source`() {
        val root = HudhudRealPages.root
        val book = File(root, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/AnswerBook.kt").readText()
        val entry = book.substringAfter("private fun entry(context: AnswerEnv").substringBefore("\n    private fun ")
        assertTrue("the entry card's figure only when priced", "val figure = if (ask.priced) money(ask.amount) else null" in entry)
        assertTrue("the card says the form asks for the amount (entryLine, BC-825)", "entryLine(ask)" in entry &&
            "else -> W.hudhud_entry_no_amount" in book.substringAfter("internal fun entryLine("))
        assertFalse("no amount figure outside `figure`", Regex("""figure = money\(ask\.amount\)""").containsMatchIn(entry))
        val phoneEnv = File(root, "app/src/main/java/com/innovation313/roshankhata/data/HudhudPhoneEnv.kt").readText()
        assertTrue("the phone asks for the amount instead of writing 0",
            "if (w.amount > 0.0) putDouble(PartyDetailActivity.EXTRA_VOICE_AMOUNT, w.amount)" in phoneEnv &&
                "else putBoolean(PartyDetailActivity.EXTRA_VOICE_ASK_AMOUNT, true)" in phoneEnv)
        val page = File(root, "app/src/main/java/com/innovation313/roshankhata/PartyDetailActivity.kt").readText()
        assertTrue("the phone's page opens the form with the amount empty", "(spokenAmount > 0.0 || askAmount)" in page &&
            "prefillAmount = spokenAmount.takeIf { it > 0.0 }" in page)
        val desk = File(root, "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/Main.kt").readText()
        assertTrue("the computer opens the form with the amount empty", "entryAmount = form.amount.takeIf { it > 0.0 }" in desk)
    }

    // ------------------------------------------------------------------------------------------- BC-778: "सब से" is "सबसे"

    @Test fun `Hindi's most written as two words reads as the one word does`() {
        val pairs = listOf(
            "सब से कम उधार किस का है" to Ask.Figure(VoiceQuestion.Kind.WHO_OWES_LEAST),
            "सब से ज़्यादा उधार किस का है" to Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST),
            "सब से ज्यादा उधार किसका है" to Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST),
            "सब से छोटा बकाया किसका है" to Ask.Figure(VoiceQuestion.Kind.WHO_OWES_LEAST)
        )
        for ((s, want) in pairs) {
            assertEquals(s, want, plain(read(s)))
            assertEquals(s, plain(read(s.replace("सब से", "सबसे"))), plain(read(s)))
        }
        // The counter's and the ranks' lists too: every reader looks words up through the one door.
        for (s in listOf("सब से ज्यादा किसने खरीदा", "सब से बड़ा बिल कौन सा है")) {
            assertEquals(s, plain(read(s.replace("सब से", "सबसे"))), plain(read(s)))
        }
        // Joined where the readers look, never in normalise: the learnt sense reads the words as said.
        assertEquals("सब से कम उधार", VoiceQuestion.normalise("सब से कम उधार"))
    }

    // ------------------------------------------------------------------------------------------- BC-779: the frame keeps the concept

    @Test fun `a name word after a superlative is the concept, read as a book without that man reads it`() {
        val without = names.filter { it.id !in setOf(8L, 9L, 10L) }
        for (s in listOf("sab se awal kaun hai", "sabse awal kaun hai", "sab se awal customer kaun hai", "سب سے اول کون ہے",
            "سب سے اول گاہک کون ہے", "सबसे अव्वल कौन है", "सब से अव्वल कौन है")) {
            assertEquals(s, plain(read(s, without)), plain(read(s)))
        }
        // Unframed, or with another word of his name, it is the man.
        assertEquals(Ask.Parties(listOf(8)), plain(read("Awal ka khata")))
        assertEquals(Ask.Parties(listOf(8)), plain(read("sab se awal Awal Khan ka khata")))
        assertEquals(Ask.Parties(listOf(8)), plain(read("Awal sab se awal hai")))
        // With no frame of the concept's own either (a verb after him, "aaya"), only the superlative makes it the concept.
        assertEquals(Ask.Parties(listOf(8)), plain(read("Awal aaya tha")))
        assertEquals(Ask.Parties(listOf(8)), plain(read("Awal ki payment aayi")))
        val e = plain(read("Awal ko 500 diye"))
        assertTrue("read as $e", e is Ask.Entry && e.ids == listOf(8L) && e.amount == 500.0)
        assertEquals(Ask.Person(listOf(8), Hudhud.Facet.PHONE), plain(read("Awal Khan ka number")))
    }
}
