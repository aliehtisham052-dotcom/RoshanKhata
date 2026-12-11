package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-933 (11 Dec 2026, the independent review of cc88bd9): money that came, said with "aa gaye" ("Asad ke 900 aa gaye, baqi parson"),
 * drafted the shop GIVING, and a balance said with "baqi gaya" ("Kamil ka 4000 baqi gaya") drafted money that never moved. VoiceEntry
 * read no side for "aa gaye" and the learnt sense's label picked one; "gaya" after a balance word counted as the figure's own verb.
 * Now money that came is the shop GETTING ([VoiceQuestion.compoundSide]) — nothing when a man is marked as the one it came to — and a
 * balance with "gaya" drafts nothing, in Hudhud's chat and on the Khata screen's microphone. Invented names and amounts; Roman Urdu,
 * Hindi, Urdu, Bengali, English.
 */
class HudhudCameBalanceGoneTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Zeeshan", "Asad", "Kamil", "Nadia").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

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

    /** Exactly one entry of [amount] for [id] on [gave], in the chat and on the microphone. */
    private fun right(s: String, amount: Double, gave: Boolean, id: Long) {
        assertEquals("[$s] ${read(s)}", listOf(Triple(amount, gave, listOf(id))), drafts(read(s)))
        val m = mic(s)
        assertEquals("[$s] microphone $m", amount, m.amount)
        assertEquals("[$s] microphone $m", gave, m.isGiven)
    }

    /** Nothing, or exactly the shop getting [amount] from Asad; never the giving side, in the chat or on the microphone. */
    private fun gotOrNothing(s: String, amount: Double) {
        val d = drafts(read(s))
        if (d.isNotEmpty()) assertEquals("[$s] $d", listOf(Triple(amount, false, listOf(2L))), d)
        val m = mic(s)
        if (m.amount != null) assertTrue("[$s] microphone $m", m.isGiven != true)
    }

    private fun nothing(s: String) {
        assertTrue("[$s] chat drafted: ${read(s)}", drafts(read(s)).isEmpty())
        assertNull("[$s] the microphone filled in ${mic(s)}", mic(s).amount)
    }

    @Test fun `money that came with aa gaye is the shop getting`() {
        for (s in listOf("Asad ke 900 aa gaye, baqi parson", "Asad ke 900 aa gaye", "Asad ka 900 aa gaya", "Asad se 900 aa gaye",
            "असद के 900 आ गए", "असद के 900 आ गए, बाकी परसों", "اسد کے 900 آ گئے", "اسد کے ۹۰۰ آ گئے، باقی پرسوں", "আসাদের ৯০০ টাকা এসে গেছে", "আসাদের থেকে ৯০০ টাকা এসে গেছে",
            "Asad ki 900 ki payment aa gayi")) right(s, 900.0, false, 2L)
        for (s in listOf("Asad's 900 came", "900 arrived from Asad")) gotOrNothing(s, 900.0)
    }

    @Test fun `money that came to a man marked drafts nothing`() {
        for (s in listOf("Asad ko 900 aa gaye", "असद को 900 आ गए", "اسد کو 900 آ گئے")) nothing(s)
    }

    @Test fun `a balance said with gaya drafts nothing in every script`() {
        for (s in listOf("Kamil ka 4000 baqi gaya", "Kamil ka 4000 baki gaya", "Kamil ka 4000 bakaya gaya", "Kamil ka 4000 balance gaya",
            "Kamil ke 4000 baqi reh gaye", "कामिल का 4000 बाकी गया", "کامل کا 4000 باقی گیا", "کامل کا ۴۰۰۰ باقی گیا", "কামিলের ৪০০০ টাকা বাকি গেল",
            "Kamil's 4000 remained due", "Kamil has 4000 due")) nothing(s)
    }

    @Test fun `money that moved beside a balance word still drafts`() {
        right("Kamil ne baqi 4000 diye", 4000.0, false, 3L)
        right("Kamil ko 4000 diye, baqi kal", 4000.0, true, 3L)
        right("Kamil 4000 le gaya", 4000.0, true, 3L)
        right("Kamil ne 4000 diye", 4000.0, false, 3L)
    }

    @Test fun `the compound reader says came is got`() {
        assertEquals(false, VoiceQuestion.compoundSide("Asad ke 900 aa gaye"))
        assertEquals(false, VoiceQuestion.compoundSide("আসাদের ৯০০ টাকা এসে গেছে"))
        assertNull(VoiceQuestion.compoundSide("Asad ko 900 aa gaye"))
        assertNull(VoiceQuestion.compoundSide("Kamil ka 4000 baqi gaya"))
    }
}
