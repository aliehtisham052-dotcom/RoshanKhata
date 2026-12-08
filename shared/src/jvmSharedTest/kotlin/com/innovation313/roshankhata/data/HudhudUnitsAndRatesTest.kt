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
 * The independent review of aeb0fae (8 Dec 2026): BC-816 made a count of goods no money, and left six classes, each read here in Roman
 * Urdu, Urdu letters and Devanagari, by Hudhud and by the Khata microphone (VoiceEntry.parse) alike:
 *
 *  - BC-822: a tin is a unit straight after a figure ("20 tin ghee aa gaye" is stock in, never Rs 20), and "tin" is still three before a
 *    time or number word ("3000 tin din pehle" is Rs 3,000).
 *  - BC-823: every common unit is in the ONE list — ml, gram, piece, dozen, box, thaila, adad, bora, gallon, ser, acre — so "250 ml spray"
 *    is no Rs 250 and "250 ml spray 1200 ka diya" is Rs 1,200.
 *  - BC-824: a price of each one ("2 bori di 500 each", "500 ki har ek", "bori 4500 ki 3 di") drafts no amount: never the total, never
 *    multiplied out; the card says a rate was said.
 *  - BC-825: with no count said, "9000 ki bori di" is the price of the one bag, which is the amount (it was dropped by BC-816).
 *  - BC-826: "500 mann se diye" (willingly) is Rs 500; a maund is a unit only before a goods word, a price or the verb.
 *  - BC-827: the Khata microphone opens the man's form with the amount empty and the goods in the note, as Hudhud does.
 *
 * Invented names, goods and amounts only (lesson 80).
 */
class HudhudUnitsAndRatesTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(
        Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Bashir Ahmad"), Hudhud.Name(3, "Kallay Traders"), Hudhud.Name(6, "علی رضا"),
        Hudhud.Name(7, "अली रज़ा")
    )
    private val goods = listOf(Hudhud.Name(100, "Urea"), Hudhud.Name(101, "DAP"), Hudhud.Name(102, "یوریا"), Hudhud.Name(103, "यूरिया"))

    private fun read(s: String): Ask = plain(Hudhud.understand(s, names, emptyList(), null, goods, null, emptyList()))
    private fun plain(a: Ask): Ask = when (a) {
        is Ask.Guessed -> plain(a.ask)
        is Ask.Now -> plain(a.ask)
        else -> a
    }
    private fun mic(s: String): Double? = VoiceEntry.parse(s, names.map { it.name }).amount

    private fun entry(s: String): Ask.Entry {
        val a = read(s)
        assertTrue("$s read as $a", a is Ask.Entry)
        return a as Ask.Entry
    }

    /** No amount drafted, the man named, the goods said kept; the microphone reads no amount either. */
    private fun unpriced(s: String, id: Long, said: String, rate: Boolean = false) {
        val e = entry(s)
        assertFalse("$s: a count or a price of each one is no amount ($e)", e.priced)
        assertEquals("$s: no amount at all", 0.0, e.amount, 0.0)
        assertEquals("$s: the man named", listOf(id), e.ids)
        assertEquals("$s: the goods said", said, e.goods)
        assertEquals("$s: a rate said", rate, e.rate)
        assertNull("$s: the Khata microphone reads no amount", mic(s))
    }

    /** The amount said, the man named; the microphone reads the same amount. */
    private fun priced(s: String, id: Long, amount: Double, said: String?) {
        val e = entry(s)
        assertTrue("$s: priced ($e)", e.priced)
        assertEquals("$s: the amount", amount, e.amount, 0.0)
        assertEquals("$s: the man named", listOf(id), e.ids)
        assertEquals("$s: the goods said", said, e.goods)
        assertFalse("$s: no rate left over", e.rate)
        assertEquals("$s: the Khata microphone's amount", amount, mic(s)!!, 0.0)
    }

    // ------------------------------------------------------------------------------------------- BC-822: a tin in its place

    @Test fun `tins of goods that came in are stock, never money, in every script`() {
        for (s in listOf("maal aa gaya 20 tin ghee", "dealer se 20 tin ghee aaye", "Kallay Traders se 20 tin ghee aa gaye", "20 tin ghee aa gaya",
            "Kallay Traders se 20 tin ghee li", "Kallay Traders se 20 ٹین گھی آ گئے", "Kallay Traders से 20 टिन घी आ गए")) {
            assertEquals(s, Ask.About(AboutTopic.STOCK_IN), read(s))
        }
        unpriced("Ali Raza ko 2 tin ghee diye", 1, "2 tin")
        unpriced("علی رضا کو 2 ٹین گھی دیے", 6, "2 ٹین")
        unpriced("अली रज़ा को 2 टिन घी दिए", 7, "2 टिन")
        priced("Ali Raza ko 2 tin ghee 5000 ka diya", 1, 5000.0, "2 tin")
    }

    @Test fun `tin before a time or a number word is still three, never a unit`() {
        priced("Ali Raza ko 3000 tin din pehle diye", 1, 3000.0, null)
        priced("Ali Raza ne 3000 tin hafte pehle liye", 1, 3000.0, null)
        priced("अली रज़ा को 3000 तीन दिन पहले दिए", 7, 3000.0, null)
        priced("علی رضا کو 3000 تین دن پہلے دیے", 6, 3000.0, null)
        assertEquals(3000.0, VoiceEntry.parse("Ali ko 3000 tin din pehle diye", listOf("Ali")).amount!!, 0.0)
        // Only straight after a figure: "teen/tin" said alone is the number it always was.
        assertTrue(VoiceEntry.goodsReading("tin din pehle 500 diye").blank.isEmpty())
    }

    // ------------------------------------------------------------------------------------------- BC-823: one list, every unit

    @Test fun `every common unit is a count, never money, in every script`() {
        val cases = listOf(
            Triple("Ali Raza ko 250 ml spray diya", 1L, "250 ml"), Triple("Ali Raza ko 500 gram dawai di", 1L, "500 gram"),
            Triple("Ali Raza ko 500 gm dawai di", 1L, "500 gm"), Triple("Ali Raza ko 500 g dawai di", 1L, "500 g"),
            Triple("Ali Raza ko 3 piece diye", 1L, "3 piece"), Triple("Ali Raza ko 3 pcs diye", 1L, "3 pcs"),
            Triple("Ali Raza ko 2 darjan anday diye", 1L, "2 darjan"), Triple("Ali Raza ko 2 dozen anday diye", 1L, "2 dozen"),
            Triple("Ali Raza ko 2 box diye", 1L, "2 box"), Triple("Ali Raza ko 3 thaila diye", 1L, "3 thaila"),
            Triple("Ali Raza ko 2 thaile diye", 1L, "2 thaile"), Triple("Ali Raza ko 3 adad diye", 1L, "3 adad"),
            Triple("Ali Raza ko 2 boray diye", 1L, "2 boray"), Triple("Ali Raza ko 2 bora diye", 1L, "2 bora"),
            Triple("Ali Raza ko 2 gallon diye", 1L, "2 gallon"), Triple("Ali Raza ko 5 ser diye", 1L, "5 ser"),
            Triple("Ali Raza ko 5 acre ki dawai di", 1L, "5 acre"), Triple("Ali Raza ko 5 killa ki dawai di", 1L, "5 killa"),
            Triple("علی رضا کو 3 عدد دیے", 6L, "3 عدد"), Triple("علی رضا کو 2 درجن انڈے دیے", 6L, "2 درجن"),
            Triple("علی رضا کو 500 گرام دوائی دی", 6L, "500 گرام"), Triple("علی رضا کو 2 تھیلے دیے", 6L, "2 تھیلے"),
            Triple("علی رضا کو 2 بورا دیے", 6L, "2 بورا"),
            Triple("अली रज़ा को 3 पीस दिए", 7L, "3 पीस"), Triple("अली रज़ा को 2 दर्जन अंडे दिए", 7L, "2 दर्जन"),
            Triple("अली रज़ा को 500 ग्राम दवाई दी", 7L, "500 ग्राम"), Triple("अली रज़ा को 2 थैले दिए", 7L, "2 थैले"),
            Triple("अली रज़ा को 2 बोरा दिए", 7L, "2 बोरा")
        )
        for ((s, id, said) in cases) unpriced(s, id, said)
    }

    @Test fun `a price said beside any unit is the amount`() {
        priced("Ali Raza ko 250 ml spray 1200 ka diya", 1, 1200.0, "250 ml")
        priced("Ali Raza ko 5 acre ki dawai 3000 ki di", 1, 3000.0, "5 acre")
        priced("Ali Raza ko 2 darjan anday 600 ke diye", 1, 600.0, "2 darjan")
        priced("علی رضا کو 500 گرام دوائی 1200 کی دی", 6, 1200.0, "500 گرام")
        priced("अली रज़ा को 500 ग्राम दवाई 1200 की दी", 7, 1200.0, "500 ग्राम")
        // The units are ONE list, VoiceEntry's: Hudhud keeps none of its own.
        val hudhud = File(HudhudRealPages.root, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/Hudhud.kt").readText()
        for (u in listOf("\"ml\"", "\"gram\"", "\"darjan\"", "\"thaila\"")) assertFalse("Hudhud lists the unit $u itself", u in hudhud)
    }

    // ------------------------------------------------------------------------------------------- BC-824: a price of each one

    @Test fun `a price of each one is never the total and drafts no amount, in every script`() {
        unpriced("Ali Raza ko 2 bori di 500 ki har ek", 1, "2 bori 500 ki har ek", rate = true)
        unpriced("Ali Raza ko 2 bori di 500 each", 1, "2 bori 500 each", rate = true)
        unpriced("Ali Raza ko 2 bori di 500 har ek", 1, "2 bori 500 har ek", rate = true)
        unpriced("Ali Raza ko 2 bori di 500 rupay ki har ek", 1, "2 bori 500 rupay ki har ek", rate = true)
        unpriced("Ali Raza ko 2 bori di 500 ki ek", 1, "2 bori 500 ki ek", rate = true)
        unpriced("Ali Raza ko bori 4500 ki 3 di", 1, "bori 4500 ki 3", rate = true)
        unpriced("Ali Raza ko bori 4500 ki teen di", 1, "bori 4500 ki teen", rate = true)
        unpriced("Ali Raza ko 2 bori urea 4500 ki bori di", 1, "2 bori urea 4500 ki bori", rate = true)
        unpriced("Ali Raza ko 2 bori di 4500 fi bori", 1, "2 bori 4500 fi bori", rate = true)
        unpriced("علی رضا کو 2 بوری دی 500 کی ہر ایک", 6, "2 بوری 500 کی ہر ایک", rate = true)
        unpriced("علی رضا کو بوری 4500 کی 3 دی", 6, "بوری 4500 کی 3", rate = true)
        unpriced("अली रज़ा को 2 बोरी दी 500 की हर एक", 7, "2 बोरी 500 की हर एक", rate = true)
        unpriced("अली रज़ा को बोरी 4500 की 3 दी", 7, "बोरी 4500 की 3", rate = true)
    }

    @Test fun `each one's words beside no goods, and a count of one, keep their readings`() {
        // "ek" that counts the goods ("500 ki ek bori") is the count, and the 500 the amount; with no goods said, "per" and a fee are money.
        priced("Ali Raza ko 500 ki ek bori di", 1, 500.0, "ek bori")
        val month = entry("Ali Raza ko 500 per month diye")
        assertTrue("read as $month", month.amount == 500.0 && month.goods == null && !month.rate)
        val fee = entry("Ali Raza ko 500 fee di")
        assertTrue("read as $fee", fee.amount == 500.0 && fee.goods == null)
        priced("Ali Raza ko 2 bori urea 9000 ki di", 1, 9000.0, "2 bori urea")
        priced("Ali Raza ko 1 bori di 4500 ki", 1, 4500.0, "1 bori")
        // A rate in one half, a payment in the other: each its own entry, the rate's with no amount.
        val two = read("Ali Raza ko 2 bori di 500 each aur Bashir Ahmad ko 300 diye")
        assertTrue("read as $two", two is Ask.Entries)
        val (rated, paid) = (two as Ask.Entries).entries
        assertTrue("$rated", !rated.priced && rated.rate && rated.ids == listOf(1L))
        assertTrue("$paid", paid.priced && paid.amount == 300.0 && paid.ids == listOf(2L))
    }

    // ------------------------------------------------------------------------------------------- BC-825: one unit's price is the amount

    @Test fun `with no count said, one unit's price is the amount, in every script`() {
        priced("Ali Raza ko 1200 ka packet diya", 1, 1200.0, "packet")
        priced("Ali Raza ne 1500 ka bag liya", 1, 1500.0, "bag")
        priced("Ali Raza ko 9000 ki bori di", 1, 9000.0, "bori")
        priced("Ali Raza ko urea 4500 ki bori di", 1, 4500.0, "urea bori")
        priced("علی رضا کو 4500 کی بوری دی", 6, 4500.0, "بوری")
        priced("अली रज़ा को 4500 की बोरी दी", 7, 4500.0, "बोरी")
        // A rate word that is only "per" stays a rate: "4500 per bori" with nothing else is no total.
        assertNull(VoiceEntry.parse("Ali ko 2 bori 4500 per bori di", listOf("Ali")).amount)
    }

    @Test fun `the card says a rate was said apart from no price said, by the source`() {
        val book = File(HudhudRealPages.root, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/AnswerBook.kt").readText()
        val entry = book.substringAfter("private fun entry(context: AnswerEnv").substringBefore("\n    private fun ")
        assertTrue("the entry card's last line is entryLine's", "context.getString(entryLine(ask))" in entry)
        val line = book.substringAfter("internal fun entryLine(ask: Hudhud.Ask.Entry)").substringBefore("\n    }")
        assertTrue("priced: check and save", "ask.priced -> W.hudhud_entry_check" in line)
        assertTrue("a rate said: type the total", "ask.rate -> W.hudhud_entry_rate_said" in line)
        assertTrue("nothing said: type it", "else -> W.hudhud_entry_no_amount" in line)
        assertTrue("the rate is asked before 'no price'", line.indexOf("ask.rate") < line.indexOf("hudhud_entry_no_amount"))
        val en = File(HudhudRealPages.root, "app/src/main/res/values/strings.xml").readText()
        assertTrue("the words say the total is to be typed", Regex("""name="hudhud_entry_rate_said">[^<]*total""").containsMatchIn(en))
    }

    // ------------------------------------------------------------------------------------------- BC-826: "mann" is also the heart

    @Test fun `mann se is willingly, a maund only before goods, a price or the verb, in every script`() {
        priced("Ali Raza ne 500 mann se diye", 1, 500.0, null)
        priced("علی رضا نے 500 من سے دیے", 6, 500.0, null)
        priced("अली रज़ा ने 500 मन से दिए", 7, 500.0, null)
        unpriced("Ali Raza ko 2 man gandum di", 1, "2 man")
        unpriced("Ali Raza ko 2 mann diye", 1, "2 mann")
        unpriced("علی رضا کو 2 من گندم دی", 6, "2 من")
        unpriced("अली रज़ा को 2 मन गेहूं दिए", 7, "2 मन")
        priced("Ali Raza ko 2 mann 4000 ka diya", 1, 4000.0, "2 mann")
    }

    // ------------------------------------------------------------------------------------------- BC-827: the microphone as Hudhud

    @Test fun `the Khata microphone keeps the same goods as Hudhud's form, from the one reader`() {
        val product: (String) -> Boolean = { w -> VoiceEntry.spokenKey(w) in setOf("urea", "یوریا", "यूरिया") }
        for (s in listOf("Ali Raza ko 2 bori urea di", "علی رضا کو 2 بوری یوریا دی", "अली रज़ा को 2 बोरी यूरिया दी", "Ali Raza ko 2 bori di 500 each")) {
            assertEquals(s, entry(s).goods, VoiceEntry.goodsSaid(s, product))
        }
        assertNull(VoiceEntry.goodsSaid("Ali Raza ko 500 diye"))
    }

    @Test fun `the Khata microphone opens the form with the amount empty and the goods in the note, by the source`() {
        val src = File(HudhudRealPages.root, "app/src/main/java/com/innovation313/roshankhata/KhataActivity.kt").readText().replace("\r\n", "\n")
        fun body(name: String): String {
            val start = src.indexOf(name)
            assertTrue("KhataActivity has no $name", start >= 0)
            return src.substring(start, src.indexOf("\n    }\n", start))
        }
        val read = body("private fun readSpoken(")
        assertTrue("readSpoken reads the goods by the shared reader", "VoiceEntry.goodsSaid(heard)" in read)
        assertTrue("no amount and no goods (or no way said) is still 'no amount'",
            "(goods == null || parsed.isGiven == null)" in read && "R.string.voice_no_amount" in read)
        val extras = body("private fun voiceAmountExtras(")
        assertTrue("an amount said is the amount", "if (amount > 0.0) intent.putExtra(PartyDetailActivity.EXTRA_VOICE_AMOUNT, amount)" in extras)
        assertTrue("none asks for it", "else intent.putExtra(PartyDetailActivity.EXTRA_VOICE_ASK_AMOUNT, true)" in extras)
        assertTrue("the goods in the note", "intent.putExtra(PartyDetailActivity.EXTRA_PREFILL_NOTE, it)" in extras)
        // Both ways of opening the form (one man, the picker) go through it; nothing puts an amount of its own.
        assertEquals(2, Regex("""voiceAmountExtras\(this, read\.amount, read\.goods\)""").findAll(src).count())
        assertFalse("an amount put past the one door", "EXTRA_VOICE_AMOUNT, read.amount" in src)
        // Never saved here: the form waits for Save.
        for (b in listOf(read, extras, body("private suspend fun withProducts("))) {
            assertFalse("the microphone writes", Regex("""dao\.(insert|update|delete|add)""").containsMatchIn(b))
        }
    }
}
