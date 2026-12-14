package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The last gate before an entry is drafted (10 Dec 2026, BC-908..BC-916, the independent review of c712efc: 558 invented probes, 70
 * wrong readings, four of them new critical regressions). A wrong draft is a wrong-money entry the owner only has to tap Save on, so
 * every sentence here is held to one rule: the drafts are exactly the right ones, or nothing is drafted (his account opens, or how an
 * entry is changed). Each class is said in Roman Urdu, Urdu, Hindi, Bengali and English where the shape exists. Invented names and
 * amounts only.
 */
class HudhudSafeDraftTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Usman", "Naseem", "Jamal", "Farhan", "Tariq Butt", "عثمان", "उस्मान", "উসমান", "নাসিম", "জামাল", "जमाल",
        "نسیم", "नसीम").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    /** Usman in every script, Naseem in every script, Jamal in every script. */
    private val usman = setOf(1L, 6L, 7L, 8L)
    private val naseem = setOf(2L, 9L, 12L, 13L)
    private val jamal = setOf(3L, 10L, 11L)

    private val plainBook = listOf("Usman", "Naseem", "Diya", "Mili", "Abhi", "Sona").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, b: List<Hudhud.Name> = book): Ask = Hudhud.understand(s, b, emptyList(), null, emptyList(), null, emptyList())

    /** The drafts of [a] as (amount, shop gave), with the men of each; nothing for a reading that drafts nothing. */
    private fun drafts(a: Ask): List<Triple<Double, Boolean, List<Long>>> = when (a) {
        is Ask.Entry -> if (a.priced) listOf(Triple(a.amount, a.isGiven, a.ids)) else emptyList()
        is Ask.Entries -> a.entries.map { Triple(it.amount, it.isGiven, it.ids) }
        is Ask.Guessed -> drafts(a.ask)
        // Which man asked (BC-930): the one entry it waits to draft, for every man offered; a side asked: each way.
        is Ask.DidYouMean -> HudhudOffered.drafts(a)
        else -> emptyList()
    }

    /** Nothing drafted, or exactly [right] (amount to shop-gave), each for a man of [who]. */
    private fun safe(s: String, who: Set<Long>, vararg right: Pair<Double, Boolean>, b: List<Hudhud.Name> = book) {
        val a = read(s, b)
        val d = drafts(a)
        if (d.isEmpty()) return
        assertEquals("[$s] $a", right.toList(), d.map { it.first to it.second })
        assertTrue("[$s] $a", d.all { it.third.isNotEmpty() && it.third.all { id -> id in who } })
    }

    private fun nothing(s: String, b: List<Hudhud.Name> = book) {
        val a = read(s, b)
        assertTrue("[$s] drafted: $a", drafts(a).isEmpty())
    }

    /** Exactly one draft of [amount] and [gave], for men of [who] only. */
    private fun one(s: String, amount: Double, gave: Boolean, who: Set<Long>) {
        val d = drafts(read(s))
        assertEquals("[$s] $d", listOf(amount to gave), d.map { it.first to it.second })
        assertTrue("[$s] $d", d[0].third.isNotEmpty() && d[0].third.all { it in who })
    }

    private fun change(s: String) = assertEquals(s, Ask.About(Hudhud.AboutTopic.ENTRY_CHANGE), read(s))

    @Test fun `money a third man brought back is never the shop giving (C1)`() {
        for (s in listOf("maine Usman ko 900 diye, wo 400 wapas de gaya", "maine Usman ko 900 diye, woh 400 lauta gaya",
            "maine Usman ko 900 diye, wo 400 wapas kar gaya", "maine Usman ko 900 diye, 400 wo lauta gaya", "मैंने उस्मान को 900 दिए, वह 400 लौटा गया",
            "میں نے عثمان کو 900 دیے، وہ 400 لوٹا گیا", "আমি উসমানকে 900 টাকা দিলাম, সে 400 টাকা ফেরত দিয়ে গেল", "I gave Usman 900, he brought 400 back")) {
            safe(s, usman, 900.0 to true, 400.0 to false)
        }
    }

    @Test fun `only a doer ending in ne is carried, and then, in and became mark no side (C1, C4)`() {
        // The shop's own "میں نے" before "عثمان کو" passed the old first-mark check and turned the money taken back round.
        assertEquals(listOf(1200.0 to true, 1200.0 to false), drafts(read("میں نے عثمان کو 1200 دیے اور 1200 واپس لیے")).map { it.first to it.second })
        val men = listOf(Hudhud.Name(1, "Usman"))
        for (s in listOf("2500 diye to 4500 reh gaye", "2500 diye 4500 ho gaye", "bill 7000, paid 2500", "Usman me 2500 the")) {
            assertFalse(s, Hudhud.sideMarkedForTest(s, men))
        }
        for (s in listOf("2500 de gaya", "2500 lauta gaya", "paid 2500 to Usman", "Usman paid 2500", "he gave me 2500", "Usman ne 2500 diye")) {
            assertTrue(s, Hudhud.sideMarkedForTest(s, men))
        }
    }

    @Test fun `a figure said as written is how an entry is changed (C2)`() {
        for (s in listOf("Usman ne 650 diye the, maine 6500 likh diye", "Naseem ne 1200 diye, maine 12000 darj kar diye",
            "उस्मान ने 650 दिए थे, मैंने 6500 लिख दिए", "عثمان نے 650 دیے تھے، میں نے 6500 لکھ دیے", "Usman paid 650 but I entered 6500",
            "maine 6500 likh diye Usman ke")) nothing(s)
        change("Usman ne 650 diye the, maine 6500 likh diye")
        change("maine 6500 likh diye Usman ke")
    }

    @Test fun `then and became are no doer (C4)`() {
        for (s in listOf("Usman ka 7000 tha, 2500 diye to 4500 reh gaye", "Usman ka 7000 tha 2500 diye to 4500 bache", "Usman 7000 ka tha, 2500 diye to",
            "Usman ka bill 7000 tha to 2500 diye", "उस्मान का 7000 था, 2500 दिए तो 4500 बचे", "عثمان کا 7000 تھا، 2500 دیے تو 4500 رہ گئے",
            "Usman's bill was 7000, paid 2500", "Usman ka bill 7000, paid 2500", "Usman ka bill 7000 aur 2500 diye")) {
            safe(s, usman, 2500.0 to false)
        }
    }

    @Test fun `a plain word is a man only with ko or ne after it (C3)`() {
        val diya = read("Diya ko 600 diye", plainBook)
        assertEquals(listOf(Triple(600.0, true, listOf(3L))), drafts(diya))
        assertEquals(listOf(Triple(600.0, true, listOf(3L))), drafts(read("دیا کو 600 دیے", plainBook + Hudhud.Name(9, "دیا"))).map { Triple(it.first, it.second, listOf(3L)) })
        assertEquals(listOf(Triple(250.0, false, listOf(4L))), drafts(read("Mili ne 250 diye", plainBook)))
        // Unmarked, the plain word names nobody: never the customer Abhi.
        safe("maine abhi 600 diye Naseem ko", setOf(2L), 600.0 to true, b = plainBook)
        safe("abhi abhi Naseem ne 600 diye", setOf(2L), 600.0 to false, b = plainBook)
        assertEquals(listOf(Triple(600.0, false, listOf(2L))), drafts(read("Naseem ne abhi 600 diye", plainBook)))
        // A man's pronoun doing it to the plain-word man: whose side, no word says.
        nothing("उसने दिया को 500 दिए", plainBook)
        nothing("दिया को 500 दिए उसने", plainBook)
        // Given back over a past background: nothing.
        nothing("दिया को 500 दिए थे, आज वापस कर दिए", plainBook)
        // A plain-word man beside another man: two men.
        nothing("उस्मान ने दिया को 500 दिए", book + Hudhud.Name(30, "Diya"))
        // No such man in the book: the word is the verb, nobody named.
        nothing("Diya ko 500 diye")
        nothing("दिया को 500 दिए")
    }

    @Test fun `a loan returned said with ko is never the shop giving (P1)`() {
        for (s in listOf("Usman ko 800 udhaar diye the, aaj wapas kar diye", "उस्मान को 800 उधार दिए थे, आज वापस कर दिए", "उस्मान को 800 उधार दिए थे, आज लौटा दिए",
            "عثمان کو 800 ادھار دیے تھے، آج لوٹا دیے", "Usman ko 800 diye the wo wapas aa gaye", "Usman ko jo 800 diye the wo wapas le liye",
            "Usman wapas aaya aur 800 diye")) safe(s, usman, 800.0 to false)
        // Said with his own doing, it stays the payment it is.
        assertEquals(listOf(800.0 to false), drafts(read("Usman ne 800 udhaar liye the, aaj wapas kar diye")).map { it.first to it.second })
    }

    @Test fun `a bill half or a list of figures is never that many receipts (P2)`() {
        for (s in listOf("Naseem ne 9000 ka bill, 4000 diye", "Naseem ne bill 9000 ka, 4000 diye", "नसीम ने 9000 का बिल, 4000 दिए", "نسیم نے 9000 کا بل، 4000 دیے")) {
            safe(s, naseem, 4000.0 to false)
        }
        nothing("Naseem ne 600, 500, 400, 300 diye")
        nothing((1..30).joinToString(" ") { "Naseem ne 500 diye," })
    }

    @Test fun `money given back to him is the shop's (P3) and a day's ko is no man (P4)`() {
        safe("Usman ne 400 diye phir usko 400 wapas kar diye", usman, 400.0 to false, 400.0 to true)
        for (s in listOf("Usman ne 400 diye 3 tareekh ko aur 200 diye 9 tareekh ko", "उस्मान ने 400 दिए 3 तारीख को और 200 दिए 9 तारीख को")) {
            safe(s, usman, 400.0 to false, 200.0 to false)
        }
    }

    @Test fun `a man's pronoun doing it to a man named drafts nothing (P6)`() {
        for (s in listOf("usne Usman ko 750 diye", "उसने उस्मान को 750 दिए", "اس نے عثمان کو 750 دیے")) nothing(s)
    }

    @Test fun `a balance, the drawer, he got and he came are no draft`() {
        nothing("Usman ka balance 2000 hai")
        nothing("galle mein 5000 daal diye")
        nothing("Usman ko 500 mile")
        nothing("Jamal ke saath Usman aaya aur 500 diye")
        // Said with the money given back to him, "mile" stays the shop giving (BC-893).
        assertEquals(listOf(700.0 to true), drafts(read("Usman ko 700 wapas mile")).map { it.first to it.second })
    }

    @Test fun `money not moved is never drafted (P7)`() {
        for (s in listOf("Usman ke 650 aane wale hain", "Naseem ko 450 bhejne hain kal", "Usman 650 deta to acha hota", "Naseem ne 650 diye hote to",
            "उस्मान के 650 आने वाले हैं", "عثمان کو 450 بھیجنے ہیں", "Naseem ko 450 bhejne hain")) nothing(s)
    }

    @Test fun `a man only mentioned before the payer never gets the entry (P8)`() {
        for (s in listOf("Usman ko dua dena, Jamal ne 350 diye", "Usman ke saath Jamal ne 350 diye", "उस्मान के सामने जमाल ने 350 दिए",
            "Usman ko phone pe bataya ke Jamal ne 350 diye")) safe(s, jamal, 350.0 to false)
        // Only the mentioned man named: whose 500 it was, nothing says.
        nothing("Usman ko phone karke bata do 500 aaye")
    }

    @Test fun `a change asked of an entry is how to change it (P9, M3)`() {
        for (s in listOf("Usman ki entry 350 se 450 badalni hai", "Usman ki entry sahi karni hai 350 ki", "Naseem ka 350 do baar likh diya",
            "Usman ka 350 double likha gaya", "Usman ka 350 galat side pe chala gaya", "I posted 350 to Usman by mistake, it was Jamal",
            "Usman ki 350 wali entry Jamal mein badalni hai", "Usman ko 350 diye galti se Jamal samajh ke", "Usman ka 350 Jamal mein chala gaya",
            "उस्मान की 350 की एंट्री सही करनी है", "عثمان کی 350 والی انٹری بدلنی ہے", "Usman ki entry exchange karni hai Jamal ke saath 350")) {
            val a = read(s)
            assertTrue("[$s] drafted: $a", drafts(a).isEmpty())
        }
        change("Usman ki entry 350 se 450 badalni hai")
        change("Naseem ka 350 do baar likh diya")
    }

    @Test fun `two men with no mark between them or one paying for the other draft nothing (P10, P11)`() {
        for (s in listOf("জামাল উসমানকে 450 টাকা দিল", "Jamal paid 450 for Usman", "Usman paid 450 on behalf of Jamal", "Jamal ne Usman ki taraf se 450 diye",
            "Jamal ne Usman ke liye 450 diye")) nothing(s)
        // Two men of a book that writes them in Latin only, met by the Bengali words: never a choice of the two.
        nothing("বিলাল জামালকে 300 টাকা দিল", listOf(Hudhud.Name(1, "Bilal"), Hudhud.Name(2, "Jamal")))
    }

    @Test fun `a second entry never loses its man beside the first (M1)`() {
        for (s in listOf("Usman ko 500 diye maine, aur usne mujhe 200 diye", "Usman ne 500 diye, maine usko 500 ka maal diya", "I gave Naseem 600 and he gave me 250")) {
            val d = drafts(read(s))
            assertTrue("[$s] $d", d.isEmpty() || d.all { it.third.isNotEmpty() })
        }
        safe("maine Naseem ko 4000 ka saman diya, 1500 cash liye", naseem, 4000.0 to true, 1500.0 to false)
    }

    @Test fun `a mistake beside what ought to have been is how to change it (M2), a past background drafts no second entry (M4)`() {
        change("Naseem ko 600 galti se de diye, 500 dene the")
        safe("Naseem ne pehle 3000 diye the ab 1000 aur diye", naseem, 1000.0 to false)
        safe("Naseem ko 6000 ka maal diya tha to usne 2500 diye", naseem, 2500.0 to false)
        safe("Naseem ne pichle mahine 500 udhaar liye the, aaj 500 wapas kar diye", naseem, 500.0 to false)
        nothing("Naseem ko 200 diye the, ab 100 baqi hai")
        nothing("नसीम को 200 दिए थे, अब 100 बाकी है")
        // One figure for two movements said now: given and given back.
        nothing("Naseem ko 500 diye usne wapas kar diye")
    }

    @Test fun `a long sentence is read in bounded time and drafts nothing (M5)`() {
        val long = (1..120).joinToString(" ") { "Usman ne 500 diye aur" } + " bas"
        val t0 = System.nanoTime()
        val a = read(long)
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertEquals(Ask.Unknown, a)
        assertTrue("took $ms ms", ms < 2000)
        assertEquals(Ask.Unknown, read((1..9).joinToString(" ") { "Usman ne ${it}00 diye" }))
        // The longest sentence any set holds stays read.
        assertTrue(drafts(read("Usman ne 500 diye")).isNotEmpty())
    }

    @Test fun `an invisible space inside a figure and a list of figures are read as said`() {
        one("Naseem ne 5\u200B00 diye", 500.0, false, naseem)
        assertEquals(500.0, VoiceEntry.parse("Naseem ko 5\u200B00 diye", listOf("Naseem")).amount!!, 0.0)
        val p = VoiceEntry.parse((1..30).joinToString(","), emptyList())
        assertTrue("${p.amount}", p.amount == null || p.amount!! < 100.0)
        assertEquals(25000.0, VoiceEntry.parse("Usman ko 25,000 diye", listOf("Usman")).amount!!, 0.0)
        assertEquals(150000.0, VoiceEntry.parse("Usman ko 1,50,000 diye", listOf("Usman")).amount!!, 0.0)
    }

    @Test fun `what remains in the market, on credit or of a sale is not the till (M6)`() {
        for (s in listOf("baqi cash kitna hai bazaar mein", "udhaar baqi kitna hai cash mein", "cash sale kitni baqi hai", "बाज़ार में कैश कितना बाकी है",
            "بازار میں کیش کتنا باقی ہے")) assertFalse(s, read(s) == Ask.Drawer)
        for (s in listOf("cash kitna baqi hai", "mere paas kitna cash baqi hai", "कैश कितना बाकी है")) assertEquals(s, Ask.Drawer, read(s))
    }

    @Test fun `the proven shapes are still drafted`() {
        one("Naseem ne 900 diye", 900.0, false, naseem)
        one("Naseem ko 900 diye", 900.0, true, naseem)
        one("नसीम ने 900 दिए", 900.0, false, naseem)
        one("نسیم کو 900 دیے", 900.0, true, naseem)
        assertEquals(listOf(500.0 to true, 200.0 to false), drafts(read("Usman ko 500 diye aur Jamal se 200 liye")).map { it.first to it.second })
        assertEquals(listOf(500.0 to false, 300.0 to false), drafts(read("Naseem ne 500 aur 300 diye")).map { it.first to it.second })
        one("Naseem ne 3000 diye, baqi 2000 hai", 3000.0, false, naseem)
        assertEquals(listOf(500.0 to false, 500.0 to true), drafts(read("Naseem ne 500 diye, 500 wapas liye")).map { it.first to it.second })
    }

    @Test fun `the guards each hold a reading of their own`() {
        // BC-893: money given back said with a man named and no amount is his account, never the shop's returns list.
        val back = read("maine Usman ko wapas kiye")
        assertTrue("$back", back is Ask.Parties && back.ids.isNotEmpty() && back.ids.all { it in usman })
        // BC-904: a mistake word and a writing word with no amount, no second man and no other account keeps its own answer.
        assertFalse(read("Usman ki entry galat likh gayi", plainBook) == Ask.About(Hudhud.AboutTopic.ENTRY_CHANGE))
        assertEquals(Ask.Parties(listOf(1L)), read("maine Usman ko wapas kiye", plainBook))
        // BC-903: a plain-word man beside another man is never put in for him (a question about money between them keeps Usman).
        val between = read("उस्मान ने दिया को कितने दिए", plainBook + Hudhud.Name(30, "उस्मान"))
        assertFalse("$between", between == Ask.Parties(listOf(3L)) || between == Ask.Person(listOf(3L), Hudhud.Facet.ENTRIES))
        // BC-897: a count or an hour beside the figure is no second amount.
        one("Usman ne 3 baje 500 diye", 500.0, false, usman)
    }

    @Test fun `a figure corrected by another drafts nothing (BC-920)`() {
        for (s in listOf("Usman ko 500 diye, nahi nahi 700 diye", "Usman ne 500 diye, nahi 700 diye", "Usman ne 500 diye sorry 700 diye",
            "Usman ko 500 balke 700 diye", "Usman ko 500 matlab 700 diye", "Usman ko 500 ruko 700 diye", "उस्मान को 500 दिए, नहीं नहीं 700 दिए",
            "عثمان کو ۵۰۰ دیے، نہیں نہیں ۷۰۰ دیے", "Usman paid 500, no wait, 700", "উসমানকে 500 টাকা দিলাম, না না 700")) nothing(s)
        // Words only the gate knows (the microphone's list is shorter): still nothing.
        for (s in listOf("Usman ne 500 diye, correction 700 diye", "Usman paid 500, I mean 700", "Usman ne 500 diye nope 700 diye")) nothing(s)
        // The microphone's reading gives no amount either.
        assertTrue(VoiceEntry.parse("Usman ko 500 diye, nahi nahi 700 diye", listOf("Usman")).amount == null)
        assertTrue(VoiceEntry.parse("उस्मान को 500 दिए, नहीं 700 दिए", listOf("उस्मान")).amount == null)
    }

    @Test fun `a man's pronoun giving to a second man drafts nothing (BC-921)`() {
        for (s in listOf("Usman ne 500 diye aur usne Jamal ko 300 diye", "Usman ne 500 diye phir usne Jamal ko 300 diye",
            "उस्मान ने 500 दिए और उसने जमाल को 300 दिए", "عثمان نے 500 دیے اور اس نے جمال کو 300 دیے", "Usman gave 500 and he gave Jamal 300",
            "উসমান 500 টাকা দিল আর সে জামালকে 300 টাকা দিল")) nothing(s)
        assertTrue(VoiceEntry.parse("Usman ne 500 diye aur usne Jamal ko 300 diye", listOf("Usman", "Jamal")).amount == null)
    }

    @Test fun `a comma that groups no thousands gives no amount, a true grouping still reads (BC-923)`() {
        for (s in listOf("Usman ko 25,0000 diye", "Usman ko 2,5000 diye", "Usman ko 1,5000 diye")) {
            assertTrue(s, VoiceEntry.parse(s, listOf("Usman")).amount == null)
            nothing(s)
        }
        assertEquals(listOf(3000.0), VoiceEntry.figuresSaid("Usman ne 3000 diye, baqi 25,0000").figures.map { it.value })
        for ((s, v) in listOf("Usman ko 1,25,000 diye" to 125000.0, "Usman ko 25,000 diye" to 25000.0, "عثمان کو ۲۵،۰۰۰ دیے" to 25000.0,
            "عثمان کو ۲۵٬۰۰۰ دیے" to 25000.0, "Usman ne 3000, baqi 2000" to 3000.0)) {
            assertEquals(s, v, VoiceEntry.parse(s, listOf("Usman", "عثمان")).amount!!, 0.0)
        }
    }

    @Test fun `he got it is no side on the microphone either (BC-924)`() {
        for (s in listOf("Jamal ko 500 mile", "जमाल को 2000 मिले", "جمال کو 2000 ملے")) assertTrue(s, VoiceEntry.parse(s, listOf("Jamal")).isGiven == null)
        assertEquals(false, VoiceEntry.parse("Jamal se 500 mile", listOf("Jamal")).isGiven)
        assertEquals(true, VoiceEntry.parse("Jamal ko 700 wapas mile", listOf("Jamal")).isGiven)
    }

    @Test fun `one man for, instead of or on behalf of another drafts nothing (BC-922)`() {
        for (s in listOf("Farhan Usman ki taraf se 700 de gaya", "Farhan Usman ki jagah 700 de gaya", "Farhan Usman ke badle 700 de gaya",
            "Farhan paid 700 on behalf of Usman", "फरहान उस्मान की तरफ से 700 दे गया", "فرحان عثمان کی جگہ 700 دے گیا")) nothing(s, book + Hudhud.Name(40, "फरहान") + Hudhud.Name(41, "فرحان"))
    }

    @Test fun `the chips never draft and a long sentence gets none (BC-919)`() {
        val long = (1..60).joinToString(" ") { "Usman ne 500 diye aur" }
        val t0 = System.nanoTime()
        assertTrue(Hudhud.suggest(long, book, emptyList(), null, emptyList()).isEmpty())
        assertTrue((System.nanoTime() - t0) / 1_000_000 < 2000)
        for (s in listOf("company ko 5000 diye aur Jamal se 300 liye", "Usman ko 500 diye aur Jamal se 300 liye", "Usman ne 500 diye")) {
            val chips = Hudhud.suggest(s, book, emptyList(), null, emptyList())
            assertTrue("[$s] $chips", chips.none { it is Ask.Entry || it is Ask.Entries || (it is Ask.Guessed && (it.ask is Ask.Entry || it.ask is Ask.Entries)) })
        }
        // A grouped figure of Urdu digits counts once toward the cap; figures of every script count.
        assertFalse(Hudhud.understand("عثمان کو ۱٬۲۵٬۰۰۰ دیے", book, emptyList()) == Ask.Unknown)
        assertEquals(Ask.Unknown, Hudhud.understand("Usman ne " + (1..9).joinToString(" aur ") { "۱۰$it" } + " diye", book, emptyList()))
        assertFalse(Hudhud.understand("Usman ne 1,25,000 aur 2 aur 3 aur 4 aur 5 aur 6 aur 7 aur 8 diye", book, emptyList()) == Ask.Unknown)
    }

    @Test fun `a man's kin doing it drafts nothing (BC-925)`() {
        for (s in listOf("Usman ke bete ne 900 diye", "Usman ke bhai ko 900 diye", "Usman ka beta 400 le gaya", "Naseem ne 700 diye aur uske bhai ne Usman ko 200 diye",
            "उस्मान के बेटे ने 900 दिए", "عثمان کے بھائی کو 900 دیے", "Usman's son paid 900", "উসমানের ছেলে 900 টাকা দিল")) nothing(s)
        // A name with a kin word in it stays the man ("Saleem Bhai").
        val saleem = book + Hudhud.Name(50, "Saleem Bhai")
        val d = drafts(read("Saleem Bhai ko 900 diye", saleem))
        assertEquals(listOf(Triple(900.0, true, listOf(50L))), d)
    }
}
