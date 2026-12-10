package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The round-5 review of d2b1311 (10 Dec 2026): what still drafted a wrong amount after BC-920..BC-925. Every sentence is held to the
 * one rule of [HudhudSafeDraftTest]: exactly the right draft, or none — in Hudhud's chat AND on the Khata screen's microphone
 * ([VoiceEntry.parse] and [KhataMicDraft.agreed], what KhataActivity.readSpoken offers). Roman Urdu, Urdu, Hindi, Bengali and English
 * where the shape exists. Invented names and amounts only.
 */
class HudhudRoundFiveTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Bilal", "Jamal", "Tariq Butt", "Usman", "Naseem", "Ali Raza", "Ali Khan", "Farhan")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private fun drafts(a: Ask): List<Triple<Double, Boolean, List<Long>>> = when (a) {
        is Ask.Entry -> if (a.priced) listOf(Triple(a.amount, a.isGiven, a.ids)) else emptyList()
        is Ask.Entries -> a.entries.map { Triple(it.amount, it.isGiven, it.ids) }
        is Ask.Guessed -> drafts(a.ask)
        is Ask.DidYouMean -> a.options.filterIsInstance<Ask.Entry>().filter { it.priced }.map { Triple(it.amount, it.isGiven, it.ids) }
        else -> emptyList()
    }

    private fun nothing(s: String) = assertTrue("[$s] drafted: ${read(s)}", drafts(read(s)).isEmpty())

    /** The microphone as the Khata screen asks it: parse, the man met surely, then the shared check. */
    private fun mic(s: String): KhataMicDraft.Draft {
        val parsed = VoiceEntry.parse(s, book.map { it.name }, null)
        val met = SpokenParties.met(s, book, VoiceEntry.nameWords(s, book.map { it.name }))
        val id = if (met.sure) met.ids.singleOrNull() else null
        return KhataMicDraft.agreed(s, book, parsed.amount, parsed.isGiven, id, null)
    }

    private fun micEmpty(s: String) = assertNull("[$s] the microphone filled in ${mic(s)}", mic(s).amount)

    // --- Item 1: the correction words the gate and the microphone missed (BC-920, BC-924) -------------------------------------

    private val corrected = listOf(
        "Bilal ne 1200 diye, ek minute, 1300 diye", "Bilal ko 800 diye, ek second, 900 diye", "Bilal ne 1200 diye, maaf karna 1300 diye",
        "Bilal ne 1200 diye maaf kijiye 1300", "Bilal ko 800 diye, ek min, 900", "Bilal ko 800 diye, ek sec, 900 diye",
        "Bilal ne 1200 diye, maafi chahta hoon, 1300 diye",
        "बिलाल ने 1200 दिए, माफ़ करना 1300 दिए", "बिलाल ने 1200 दिए, माफ करो 1300 दिए", "बिलाल को 800 दिए, एक मिनट, 900 दिए",
        "बिलाल को 800 दिए, सॉरी 900",
        "بلال نے ۱۲۰۰ دیے، معاف کیجئے ۱۳۰۰", "بلال کو ۸۰۰ دیے، ایک منٹ، ۹۰۰ دیے", "بلال کو ۸۰۰ دیے، معاف کرنا ۹۰۰",
        "বিলাল ১২০০ টাকা দিয়েছে, দুঃখিত, ১৩০০ টাকা", "বিলালকে ৮০০ টাকা দিলাম, এক মিনিট, ৯০০ টাকা", "বিলালকে ৮০০ টাকা দিলাম, মাফ করবেন ৯০০",
        "Bilal paid 1200, I mean 1300", "I gave Bilal 800, correction, 900", "Bilal paid 1200, nope, 1300", "I gave Bilal 800, one second, 900",
        "Bilal paid 1200, my bad, 1300", "Bilal paid 1200, pardon, 1300", "Bilal paid 1200, hold on, 1300", "Bilal paid 1200, scratch that, 1300"
    )

    @Test fun `a pause or an apology between two figures drafts nothing in the chat`() {
        for (s in corrected) nothing(s)
    }

    @Test fun `a pause or an apology between two figures gives the microphone's reader no amount`() {
        for (s in corrected) assertNull("[$s] parse read ${VoiceEntry.parse(s, book.map { it.name })}", VoiceEntry.parse(s, book.map { it.name }).amount)
    }

    @Test fun `a pause or an apology before a second man takes the first back, nothing is drafted`() {
        // Two men, so no rule of one man's repeated figure holds these: only the correction words do.
        for (s in listOf("Kamran ko 800 diye, maaf karna, Bilal ko 800 diye", "Kamran ko 800 diye, ek minute, Bilal ko 800 diye",
            "Kamran ne 800 diye, my bad, Bilal ne 800 diye", "कामरान को 800 दिए, माफ़ करना, बिलाल को 800 दिए", "कामरान को 800 दिए, एक मिनट, बिलाल को 800 दिए",
            "کامران کو ۸۰۰ دیے، معاف کیجئے، بلال کو ۸۰۰ دیے", "کامران کو ۸۰۰ دیے، ایک منٹ، بلال کو ۸۰۰ دیے",
            "কামরানকে ৮০০ টাকা দিলাম, দুঃখিত, বিলালকে ৮০০ টাকা দিলাম", "কামরানকে ৮০০ টাকা দিলাম, এক মিনিট, বিলালকে ৮০০ টাকা দিলাম",
            "I gave Kamran 800, one second, I gave Bilal 800")) {
            nothing(s)
            assertNull("[$s]", VoiceEntry.parse(s, book.map { it.name }).amount)
        }
    }

    // --- Item 1b: one man, one way, two figures with nothing joining them -------------------------------------------------------

    @Test fun `two figures of one man with no word joining them draft nothing`() {
        for (s in listOf("Bilal ne 1200 diye, 1300 diye", "Bilal ko 800 diye 900 diye", "बिलाल ने 1200 दिए, 1300 दिए", "بلال نے ۱۲۰۰ دیے، ۱۳۰۰ دیے",
            "বিলাল ১২০০ টাকা দিয়েছে, ১৩০০ টাকা দিয়েছে", "Bilal paid 1200, paid 1300", "Bilal ne 1200 diye, haan 1300 diye", "Bilal ko 800 diye, 900 diye")) {
            nothing(s)
            micEmpty(s)
        }
    }

    @Test fun `two figures joined by and, then or another verb stay two entries`() {
        val two = listOf(
            "Bilal ne 500 diye aur 300 diye" to listOf(500.0 to false, 300.0 to false),
            "Bilal ne 500 diye phir 300 diye" to listOf(500.0 to false, 300.0 to false),
            "बिलाल ने 500 दिए और 300 दिए" to listOf(500.0 to false, 300.0 to false),
            "بلال نے ۵۰۰ دیے اور ۳۰۰ دیے" to listOf(500.0 to false, 300.0 to false),
            "বিলাল ৫০০ টাকা দিয়েছে আর ৩০০ টাকা দিয়েছে" to listOf(500.0 to false, 300.0 to false),
            "Bilal ko 500 diye aur Bilal se 300 liye" to listOf(500.0 to true, 300.0 to false),
            "Kamran ko 500 diye aur Bilal ko 700 diye" to listOf(500.0 to true, 700.0 to true)
        )
        for ((s, want) in two) assertEquals("[$s] ${read(s)}", want, drafts(read(s)).map { it.first to it.second })
    }

    // --- Item 2: a last group of fewer than three digits (BC-923) ---------------------------------------------------------------

    @Test fun `a figure whose last group is not three digits gives no amount anywhere`() {
        for (s in listOf("Jamal ko 1,20,00 diye", "Jamal ko 12,00 diye", "Jamal ko 1,25,00 diye", "Jamal ko 12,00,00 diye", "Jamal ko 1,2,00 diye",
            "جمال کو ۱٬۲۰٬۰۰ دیے", "جمال کو ۱۲،۰۰ دیے", "جمال کو ۱۲,۰۰ دیے", "जमाल को १,२०,०० दिए", "जमाल को 12,00 दिए", "জামালকে ১,২০,০০ টাকা দিলাম",
            "জামালকে ১২,০০ টাকা দিলাম", "gave Jamal 12,00")) {
            nothing(s)
            assertNull("[$s]", VoiceEntry.parse(s, book.map { it.name }).amount)
        }
    }

    @Test fun `thousands in threes and lakhs in twos still read`() {
        val right = listOf("Jamal ko 25,000 diye" to 25000.0, "Jamal ko 1,25,000 diye" to 125000.0, "Jamal ko 12,00,000 diye" to 1200000.0,
            "Jamal ko 1,00,00,000 diye" to 10000000.0, "Jamal ko 1,200 diye" to 1200.0, "Jamal ko 12,000.50 diye" to 12000.5,
            "I gave Jamal 1,000,000" to 1000000.0, "جمال کو ۱٬۲۵٬۰۰۰ دیے" to 125000.0, "जमाल को १,२५,००० दिए" to 125000.0,
            "জামালকে ১,২৫,০০০ টাকা দিলাম" to 125000.0)
        for ((s, v) in right) {
            assertEquals("[$s] ${read(s)}", listOf(Triple(v, true, listOf(3L))), drafts(read(s)))
            assertEquals("[$s]", v, VoiceEntry.parse(s, book.map { it.name }).amount)
        }
    }

    // --- Item 3: the microphone fills in only what Hudhud's own reading agrees with (BC-927) ----------------------------------

    @Test fun `a bill's figure beside the payment opens the page with no amount on the microphone`() {
        for (s in listOf("Tariq Butt ne 9000 ke bill ke 4000 diye", "Tariq Butt ka 9000 ka bill tha, 4000 jama karwaye",
            "Tariq Butt ne 9000 ke bill mein se 4000 diye", "طارق بٹ نے ۹۰۰۰ کے بل میں سے ۴۰۰۰ دیے", "তারিক বাট ৯০০০ টাকার বিল থেকে ৪০০০ টাকা দিয়েছে",
            "तारिक बट ने 9000 के बिल में से 4000 दिए", "कामरान का 5000 का बिल था, 2000 जमा कराए", "کامران کا ۵۰۰۰ کا بل تھا، ۲۰۰۰ جمع کرائے",
            "কামরানের ৫০০০ টাকার বিল ছিল, ২০০০ টাকা দিয়েছে", "Kamran's bill was 5000, he paid 2000")) {
            val d = mic(s)
            // Never the bill's figure; the payment only when the chat reads the same.
            assertTrue("[$s] $d", d.amount == null || d.amount == 4000.0 || d.amount == 2000.0)
            assertTrue("[$s] $d", d.amount != 9000.0 && d.amount != 5000.0)
        }
        micEmpty("Tariq Butt ne 9000 ke bill ke 4000 diye")
    }

    @Test fun `one man paying for another opens no amount on the payer's page`() {
        for (s in listOf("Farhan ne Usman ki taraf se 900 jama karwaye", "Usman ke badle Farhan ne 900 diye", "फरहान ने उस्मान की जगह 900 दिए",
            "فرحان نے عثمان کی طرف سے ۹۰۰ دیے", "Farhan paid 900 on behalf of Usman", "ফারহান উসমানের হয়ে ৯০০ টাকা দিল", "Usman ke liye Farhan ne 900 diye",
            "Farhan Kamran ki jagah 700 de gaya", "फरहान ने कामरान की तरफ से 700 दिए", "ফারহান কামরানের বদলে ৭০০ টাকা দিল", "Farhan paid 700 instead of Kamran")) {
            micEmpty(s)
            nothing(s)
        }
    }

    @Test fun `a sentence Hudhud drafts the same way still fills the microphone's form`() {
        val agree = listOf(
            "Kamran ne 500 diye" to Pair(500.0, false), "Bilal ko 700 diye" to Pair(700.0, true), "Kamran paid 500" to Pair(500.0, false),
            "I gave Bilal 700" to Pair(700.0, true), "کامران نے ۵۰۰ دیے" to Pair(500.0, false), "بلال کو ۷۰۰ دیے" to Pair(700.0, true),
            "कामरान ने 500 दिए" to Pair(500.0, false), "বিলালকে ৭০০ টাকা দিলাম" to Pair(700.0, true), "Usman se 1500 wasool kiye" to Pair(1500.0, false),
            "Jamal ko 1,25,000 diye" to Pair(125000.0, true)
        )
        for ((s, want) in agree) {
            val d = mic(s)
            assertTrue("[$s] $d", d.agreed)
            assertEquals("[$s] $d", want.first, d.amount)
            assertEquals("[$s] $d", want.second, d.isGiven)
        }
    }

    @Test fun `the check itself parts an agreeing reading from another amount, man or side`() {
        val s = "Kamran ne 500 diye"
        assertEquals(500.0, KhataMicDraft.agreed(s, book, 500.0, false, 1L, null).amount)
        assertNull(KhataMicDraft.agreed(s, book, 900.0, false, 1L, null).amount)
        assertNull(KhataMicDraft.agreed(s, book, 500.0, false, 2L, null).amount)
        assertNull(KhataMicDraft.agreed(s, book, 500.0, true, 1L, null).isGiven)
        assertNull(KhataMicDraft.agreed(s, book, 500.0, true, 1L, null).amount)
        // No amount said (goods with no price): nothing to check, passed through.
        assertEquals(KhataMicDraft.Draft(null, true, true), KhataMicDraft.agreed("Kamran ko 2 bori di", book, null, true, 1L, null))
    }

    // --- Round 5b: money waived, written off or discounted is no money moved (BC-928) --------------------------------------------

    private val waived = listOf(
        "Bilal ke 500 maaf kar diye", "Bilal ke 500 maaf kiye", "Bilal ka 500 maaf kardiya", "Bilal ke 500 muaf kar diye", "Bilal ka baqi 700 maaf kiya",
        "Bilal ke 300 chhod diye", "Bilal ke 300 chhor diye", "Bilal ko 200 ki chhoot di", "Bilal ko 200 discount diya", "Bilal ko 200 ka rebate diya",
        "Bilal ka 400 kharch maaf", "Bilal ke 500 maaf kiye aur 300 diye", "Bilal par rahm kar ke 500 chhod diye",
        "बिलाल के 500 माफ़ कर दिए", "बिलाल के 500 छोड़ दिए", "बिलाल को 200 की छूट दी",
        "بلال کے ۵۰۰ معاف کر دیے", "بلال کے ۵۰۰ چھوڑ دیے", "بلال کو ۲۰۰ کی چھوٹ دی",
        "বিলালের ৫০০ টাকা মাফ করে দিলাম", "বিলালের ৫০০ টাকা ছেড়ে দিলাম", "বিলালকে ২০০ টাকা ছাড় দিলাম",
        "I waived 500 for Bilal", "Wrote off Bilal's 500", "I forgave Bilal 500", "Let go of Bilal's 500", "Gave Bilal a 200 discount",
        "Bilal's 500 written off"
    )

    @Test fun `money waived, written off or discounted drafts nothing in the chat`() {
        for (s in waived) nothing(s)
    }

    @Test fun `money waived, written off or discounted gives the microphone no amount`() {
        for (s in waived) {
            assertNull("[$s] parse read ${VoiceEntry.parse(s, book.map { it.name })}", VoiceEntry.parse(s, book.map { it.name }).amount)
            micEmpty(s)
        }
    }

    @Test fun `an apology is no waiver, a plain payment is still drafted`() {
        for ((s, want) in listOf("maaf kijiye, Bilal ne 500 diye" to (500.0 to false), "माफ़ कीजिए, बिलाल ने 500 दिए" to (500.0 to false),
            "Bilal ne 500 diye" to (500.0 to false), "Bilal ko 700 diye" to (700.0 to true), "বিলাল ৫০০ টাকা দিয়েছে" to (500.0 to false))) {
            assertEquals("[$s] ${read(s)}", listOf(want), drafts(read(s)).map { it.first to it.second })
            assertEquals("[$s]", want.first, mic(s).amount)
        }
    }
}
