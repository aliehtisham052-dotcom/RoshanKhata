package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The round-5c review of d918a3f (10 Dec 2026). Held to one rule, in Hudhud's chat AND on the Khata screen's microphone
 * ([VoiceEntry.parse] then [KhataMicDraft.agreed], as KhataActivity.readSpoken asks): exactly the right draft, or none. Invented names
 * and amounts only; Roman Urdu, English, Hindi, Urdu and Bengali.
 */
class HudhudRoundFiveCTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Zubair", "Noman", "Rafiq", "Waqas", "Imtiaz", "Danish", "ज़ुबैर", "زبیر", "জুবায়ের", "नोमान", "نعمان", "নোমান")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private fun drafts(a: Ask): List<Triple<Double, Boolean, List<Long>>> = when (a) {
        is Ask.Entry -> if (a.priced) listOf(Triple(a.amount, a.isGiven, a.ids)) else emptyList()
        is Ask.Entries -> a.entries.map { Triple(it.amount, it.isGiven, it.ids) }
        is Ask.Guessed -> drafts(a.ask)
        // Which man asked (BC-930): the one entry it waits to draft, for every man offered; a side asked: each way.
        is Ask.DidYouMean -> HudhudOffered.drafts(a)
        else -> emptyList()
    }

    private fun mic(s: String): KhataMicDraft.Draft {
        val parsed = VoiceEntry.parse(s, book.map { it.name }, null)
        val met = SpokenParties.met(s, book, VoiceEntry.nameWords(s, book.map { it.name }))
        val id = if (met.sure) met.ids.singleOrNull() else null
        return KhataMicDraft.agreed(s, book, parsed.amount, parsed.isGiven, id, null)
    }

    /** Nothing drafted in the chat, and the microphone fills in no amount. */
    private fun nothing(s: String) {
        assertTrue("[$s] chat drafted: ${read(s)}", drafts(read(s)).isEmpty())
        assertNull("[$s] the microphone filled in ${mic(s)}", mic(s).amount)
    }

    /** The same man in every script of the book. */
    private val same = listOf(setOf(1L, 7L, 8L, 9L), setOf(2L, 10L, 11L, 12L))

    /** One draft of [amount], [gave] for the man [id] (any of his scripts), in the chat and on the microphone. */
    private fun one(s: String, amount: Double, gave: Boolean, id: Long) {
        val d = drafts(read(s))
        val who = same.firstOrNull { id in it } ?: setOf(id)
        assertEquals("[$s] ${read(s)}", listOf(amount to gave), d.map { it.first to it.second })
        assertTrue("[$s] $d", d[0].third.isNotEmpty() && d[0].third.all { it in who })
        val m = mic(s)
        assertEquals("[$s] $m", amount, m.amount)
        assertEquals("[$s] $m", gave, m.isGiven)
    }

    // --- MUST: a balance in one clause, a promise or denial in another (BC-929, the regression of BC-898) ------------------------

    @Test fun `the twelve review sentences draft nothing`() {
        for (s in listOf("Zubair ka 1000 hai, wo nahi dega", "ज़ुबैर का 1000 है, वो नहीं देगा", "زبیر کا 1000 ہے، وہ نہیں دے گا",
            "Noman ka 1500 udhaar hai, wo nahi de raha", "Noman has 1500 due, will pay tomorrow", "Rafiq ka 2000 hai, kal dene ka kaha",
            "Waqas ke 700, abhi nahi diye", "Waqas ka 700 hai, abhi nahi diye", "Zubair ka 1000 khatam kar diya, ab wo nahi dega",
            "Zubair ka 1000 khatam kar diya, wo nahi dega", "Noman 1000 ka hai, nahi dega", "Zubair ka 1000, nahi dega")) nothing(s)
    }

    @Test fun `a balance beside a promise, denial, guess or condition drafts nothing in every script and with every joint`() {
        for (s in listOf(
            "Zubair ke 1000 baqi hain, wo nahi dega", "Zubair ka 1000 udhaar hai lekin wo nahi de raha", "Zubair ka 1000 hai par wo kal dega",
            "Zubair ka 1000 hai magar abhi nahi diye", "Zubair ka 1000 hai; agle hafte dega", "Zubair ka 1000 hai - wo nahi dega",
            "Zubair ke 1000 hain aur wo nahi dega", "Zubair ka 1000 baqi, shayad de de", "Zubair ka 1000 hai, agar de to likh lena",
            "Noman 800 ka hai, kal dega", "Imtiaz ka 900 hai, agar de to likhna", "Danish ka 800, shayad de de",
            "Zubair owes 1000, he won't pay", "Zubair's balance is 1000, but he will not pay", "Noman owes 800; he will pay next week",
            "ज़ुबैर के 1000 बाकी हैं, कल देगा", "नोमान का 800 उधार है लेकिन वो नहीं दे रहा", "नोमान के 800, अभी नहीं दिए",
            "زبیر کے ۱۰۰۰ باقی ہیں، کل دے گا", "نعمان کا ۸۰۰ ادھار ہے لیکن وہ نہیں دے رہا", "نعمان کے ۸۰۰، ابھی نہیں دیے",
            "জুবায়েরের ১০০০ টাকা বাকি, সে দেবে না", "জুবায়েরের ১০০০ টাকা বাকি, কাল দেবে", "নোমানের ৮০০ টাকা ধার আছে কিন্তু সে দিচ্ছে না",
            "নোমানের ৮০০ টাকা বাকি, এখনো দেয়নি")) nothing(s)
    }

    @Test fun `a figure with its own verb beside a promise still drafts`() {
        one("Zubair ne 500 diye, baqi kal dega", 500.0, false, 1L)
        one("ज़ुबैर ने 500 दिए, बाकी कल देगा", 500.0, false, 7L)
        one("زبیر نے ۵۰۰ دیے، باقی کل دے گا", 500.0, false, 8L)
        // Bengali: the chat's draft (this test book holds Zubair in four scripts, so the microphone's one man and the chat's choice of two
        // of them differ and it opens with no amount, the safe default).
        assertEquals(listOf(500.0 to false), drafts(read("জুবায়ের ৫০০ টাকা দিয়েছে, বাকি কাল দেবে")).map { it.first to it.second })
        one("Zubair ne 1000 diye, ab wo nahi dega", 1000.0, false, 1L)
    }

    @Test fun `the clause rule itself parts a balance from a payment`() {
        assertTrue(VoiceQuestion.promiseOnly("Zubair ka 1000 hai, wo nahi dega"))
        assertTrue(VoiceQuestion.promiseOnly("Noman has 1500 due, will pay tomorrow"))
        assertTrue(!VoiceQuestion.promiseOnly("Zubair ne 500 diye, baqi kal dega"))
        assertTrue(!VoiceQuestion.promiseOnly("Zubair ka 1000 hai"))
    }

    // --- SHOULD 1: the waiver words the review found missing (BC-928) -------------------------------------------------------------

    @Test fun `every waiver, discount and write-off the review listed drafts nothing`() {
        for (s in listOf("Rafiq ke 900 jaane do", "Noman ke 350 chhod dein", "Imtiaz ko 250 ki riayat di", "Danish ke 800 kam kar diye",
            "Let Danish off 400", "Zubair's 800, let it go", "Discounted 250 for Noman", "Waiving Rafiq's 900", "Cancelled Waqas's 500 debt",
            "Gave Imtiaz 300 concession", "Pardoned 1100 of Danish", "Zubair ka 1000 khatam kar diya", "Zubair ka 1000 khatam",
            "Zubair ka 1000 khatam ho gaya", "Zubair ka hisaab 1000 se khatam kar diya",
            "रफ़ीक़ के 300 छोड़ दिये", "इम्तियाज़ को 250 की रियायत दी", "दानिश के 700 छोड दिया", "नोमान को 400 का डिस्काउंट दिया",
            "رفیق کے 300 چھوڑ دیئے", "امتیاز کو 250 کی رعایت دی", "زبیر کو 400 ڈسکاؤنٹ دیا",
            "দানিশকে ৪০০ টাকা ডিসকাউন্ট দিলাম", "জুবায়েরের ৬০০ টাকা ছেড়ে দিলো")) nothing(s)
    }

    @Test fun `a closed amount is read in its own clause only, an apology is no waiver`() {
        one("Zubair ne 500 diye, hisaab khatam", 500.0, false, 1L)
        one("maaf kijiye, Zubair ne 500 diye", 500.0, false, 1L)
    }

    @Test fun `an apology's me is no side`() {
        one("Pardon me, gave Noman 300", 300.0, true, 2L)
        one("Excuse me, gave Noman 300", 300.0, true, 2L)
        one("Pardon me, Noman gave 300", 300.0, false, 2L)
    }

    @Test fun `a figure split by a space, or two figures joined by or, give nothing`() {
        nothing("Rafiq ko 12 00 diye")
        nothing("Rafiq ko 500 or 600 diye")
    }

    // --- SHOULD 2: English said verb-first with a grouped figure ------------------------------------------------------------------

    @Test fun `English verb-first figures with grouping commas draft again, a malformed grouping still does not`() {
        one("Gave Waqas 1,500", 1500.0, true, 4L)
        one("Paid Waqas 25,000", 25000.0, true, 4L)
        one("Paid Rafiq Rs 12,500", 12500.0, true, 3L)
        one("Paid Waqas 1,500 yesterday", 1500.0, true, 4L)
        nothing("Gave Waqas 1,20,00")
        nothing("Paid Waqas 12,00")
    }

    // --- SHOULD 3: the microphone's check holds a reading with no price ----------------------------------------------------------

    @Test fun `a reading with no price never agrees with an amount, however small`() {
        val s = "Zubair ko 2 bori di"
        val a = read(s)
        assertTrue("[$s] $a", a is Ask.Entry && !a.priced)
        // A figure under a paisa rounds to the unpriced reading's 0: it must still not agree.
        assertNull(KhataMicDraft.agreed(s, book, 0.004, true, 1L, null).amount)
    }
}
