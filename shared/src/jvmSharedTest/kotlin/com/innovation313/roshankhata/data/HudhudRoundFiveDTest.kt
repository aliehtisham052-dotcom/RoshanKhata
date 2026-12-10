package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The round-5d review of 619f28e (10 Dec 2026): BC-929 was incomplete when the balance's clause says "gaya" ("Tahir ka 1000 reh gaya,
 * wo nahi dega" drafted got 1000; "Tahir 1000 le gaya, wo nahi dega" drafted got 1000, the wrong side). Exactly the right draft or
 * none, in Hudhud's chat and on the Khata screen's microphone. Invented names and amounts; Roman Urdu, English, Hindi, Urdu, Bengali.
 */
class HudhudRoundFiveDTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Tahir", "Kashif", "Haroon", "Adeel").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private fun drafts(a: Ask): List<Triple<Double, Boolean, List<Long>>> = when (a) {
        is Ask.Entry -> if (a.priced) listOf(Triple(a.amount, a.isGiven, a.ids)) else emptyList()
        is Ask.Entries -> a.entries.map { Triple(it.amount, it.isGiven, it.ids) }
        is Ask.Guessed -> drafts(a.ask)
        is Ask.DidYouMean -> a.options.filterIsInstance<Ask.Entry>().filter { it.priced }.map { Triple(it.amount, it.isGiven, it.ids) }
        else -> emptyList()
    }

    private fun mic(s: String): KhataMicDraft.Draft {
        val parsed = VoiceEntry.parse(s, book.map { it.name }, null)
        val met = SpokenParties.met(s, book, VoiceEntry.nameWords(s, book.map { it.name }))
        val id = if (met.sure) met.ids.singleOrNull() else null
        return KhataMicDraft.agreed(s, book, parsed.amount, parsed.isGiven, id, null)
    }

    private fun nothing(s: String) {
        assertTrue("[$s] chat drafted: ${read(s)}", drafts(read(s)).isEmpty())
        assertNull("[$s] the microphone filled in ${mic(s)}", mic(s).amount)
    }

    /** Nothing, or exactly [amount] [gave] for Tahir: never the other side. */
    private fun noneOrRight(s: String, amount: Double, gave: Boolean) {
        val d = drafts(read(s))
        if (d.isNotEmpty()) assertEquals("[$s] $d", listOf(Triple(amount, gave, listOf(1L))), d)
    }

    private fun one(s: String, amount: Double, gave: Boolean) =
        assertEquals("[$s] ${read(s)}", listOf(Triple(amount, gave, listOf(1L))), drafts(read(s)))

    @Test fun `the review's balance left, become or grown beside a promise or denial drafts nothing`() {
        for (s in listOf("Tahir ka 1000 reh gaya, wo nahi dega", "Tahir ka 1000 ho gaya, wo nahi dega", "Tahir ka 1000 chadh gaya, abhi nahi diye",
            "ताहिर का 1000 रह गया, वो नहीं देगा", "طاہر کا 1000 رہ گیا، وہ نہیں دے گا")) nothing(s)
    }

    @Test fun `a balance said with a gaya compound drafts nothing in every script, with or without a promise`() {
        for (s in listOf("Tahir ka 1000 reh gaya", "Tahir ke 1000 bach gaye, kal dega", "Tahir ka 1000 baqi reh gaya, nahi dega",
            "Tahir ka 1000 rah gaya lekin wo nahi de raha", "Tahir ke 1000 nikal gaye, wo kal dega", "Tahir ke 1000 kat gaye, abhi nahi diye",
            "Tahir ka bill 1000 ban gaya, wo kal dega", "Tahir ka bakaya 1000 rah gaya",
            "ताहिर का 1000 हो गया, कल देगा", "ताहिर के 1000 बच गए", "ताहिर का 1000 चढ़ गया, अभी नहीं दिए",
            "طاہر کا ۱۰۰۰ ہو گیا، کل دے گا", "طاہر کے ۱۰۰۰ بچ گئے",
            "তাহিরের ১০০০ টাকা থেকে গেল, সে দেবে না", "তাহিরের ১০০০ টাকা বাকি রয়ে গেল",
            "Tahir's 1000 is left, he won't pay", "Tahir's balance became 1000, he will pay tomorrow")) nothing(s)
    }

    @Test fun `le gaya beside a promise never drafts the got side`() {
        for (s in listOf("Tahir 1000 le gaya, wo nahi dega", "ताहिर 1000 ले गया, वो नहीं देगा", "طاہر ۱۰۰۰ لے گیا، وہ نہیں دے گا"))
            noneOrRight(s, 1000.0, true)
    }

    @Test fun `money that moved with de gaya, le gaya or diye still drafts`() {
        one("Tahir 1000 de gaya, baqi kal dega", 1000.0, false)
        one("ताहिर 1000 दे गया, बाकी कल देगा", 1000.0, false)
        one("Tahir 1000 de gaya", 1000.0, false)
        one("Tahir 1000 le gaya", 1000.0, true)
        one("Tahir ne 1000 diye, ab wo nahi dega", 1000.0, false)
    }

    @Test fun `his money received with mil is never drafted as the shop giving`() {
        for (s in listOf("Tahir ke 1000 mil gaye", "Tahir ke 1000 mil gaye, baqi kal")) noneOrRight(s, 1000.0, false)
        one("Tahir ko 500 mil gaye mujhse", 500.0, true)
    }

    @Test fun `a figure with no verb and no promise beside it still drafts`() {
        // The clause rule holds a verbless figure only beside a promise or denial: these are the shop's credit and goods.
        one("Tahir ko 500 udhaar", 500.0, true)
        one("Tahir ko 500 ka maal", 500.0, true)
        one("Tahir ko 500 bheje", 500.0, true)
    }

    @Test fun `the clause readers part a balance from money that moved`() {
        assertTrue(VoiceQuestion.balanceCompound("Tahir ka 1000 reh gaya"))
        assertTrue(!VoiceQuestion.movesMoney("Tahir ka 1000 reh gaya"))
        assertTrue(VoiceQuestion.movesMoney("Tahir 1000 le gaya"))
        assertTrue(VoiceQuestion.movesMoney("Tahir ke 1000 jama ho gaye"))
        assertEquals(true, VoiceQuestion.goneSide("Tahir 1000 le gaya"))
        assertEquals(false, VoiceQuestion.goneSide("Tahir 1000 de gaya"))
    }
}
