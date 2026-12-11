package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-932 (11 Dec 2026, the independent review of cc88bd9): "he took it" said with a take verb and gaya/gayi/gaye ("ذیشان 1000 لے گیا",
 * "জিশান ১০০০ টাকা নিয়ে গেল", "Zeeshan 1000 lekar gaya") drafted the shop GETTING: VoiceEntry read no side, so the learnt sense's label
 * picked one, by the name and the script. Now the compound's own side ([VoiceQuestion.compoundSide]): took is the shop GAVE, gave is
 * the shop GOT, in Hudhud's chat and on the Khata screen's microphone alike; the shop itself as the doer, or a man marked as the one
 * handed it, drafts nothing. Invented names and amounts; Roman Urdu, Hindi, Urdu, Bengali, English.
 */
class HudhudTookGoneTest {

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

    /** Exactly one entry of [amount] for Zeeshan on [gave], in the chat and on the microphone. */
    private fun right(s: String, amount: Double, gave: Boolean) {
        assertEquals("[$s] ${read(s)}", listOf(Triple(amount, gave, listOf(1L))), drafts(read(s)))
        val m = mic(s)
        assertEquals("[$s] microphone $m", amount, m.amount)
        assertEquals("[$s] microphone $m", gave, m.isGiven)
    }

    private fun nothing(s: String) {
        assertTrue("[$s] chat drafted: ${read(s)}", drafts(read(s)).isEmpty())
        assertNull("[$s] the microphone filled in ${mic(s)}", mic(s).amount)
    }

    @Test fun `he took it, in every script, is the shop giving`() {
        for (s in listOf("Zeeshan 1000 le gaya", "Zeeshan 1000 lekar gaya", "Zeeshan 1000 le kar gaya", "Zeeshan 1000 leke gaya",
            "Zeeshan 1000 lekar chala gaya", "Zeeshan 1000 le gaye", "ज़ीशान 1000 ले गया", "ज़ीशान 1000 लेकर गया", "ज़ीशान 1000 ले गई",
            "ذیشان 1000 لے گیا", "ذیشان ۱۰۰۰ لے گیا", "ذیشان 1000 لے کر گیا", "ذیشان ۱۰۰۰ لے گئی",
            "জিশান ১০০০ টাকা নিয়ে গেল", "জিশান ১০০০ টাকার মাল নিয়ে গেছে")) right(s, 1000.0, true)
    }

    @Test fun `he gave it and went is the shop getting`() {
        for (s in listOf("Zeeshan 1000 de gaya", "Zeeshan 1000 dekar gaya", "ज़ीशान 1000 दे गया", "ذیشان 1000 دے گیا",
            "জিশান ১০০০ টাকা দিয়ে গেল")) right(s, 1000.0, false)
    }

    @Test fun `the shop as the doer, or a man handed it, drafts nothing`() {
        for (s in listOf("main Zeeshan se 1000 le gaya", "मैं ज़ीशान से 1000 ले गया", "میں ذیشان سے 1000 لے گیا", "Zeeshan ko 1000 de gaya",
            "জিশানকে ১০০০ টাকা দিয়ে গেল"))
            nothing(s)
    }

    @Test fun `plain giving and taking still draft as before`() {
        right("Zeeshan ne 1000 diye", 1000.0, false)
        right("Zeeshan ko 1000 diye", 1000.0, true)
        right("Zeeshan took 1000", 1000.0, true)
    }

    @Test fun `the compound reader`() {
        assertEquals(true, VoiceQuestion.compoundSide("Zeeshan 1000 lekar chala gaya"))
        assertEquals(true, VoiceQuestion.compoundSide("জিশান ১০০০ টাকা নিয়ে গেল"))
        assertEquals(false, VoiceQuestion.compoundSide("ذیشان 1000 دے گیا"))
        assertNull(VoiceQuestion.compoundSide("main Zeeshan se 1000 le gaya"))
        assertNull(VoiceQuestion.compoundSide("Zeeshan 1000 de gaya aur 500 le gaya"))
        assertNull(VoiceQuestion.compoundSide("Zeeshan ne 1000 diye"))
        assertTrue(VoiceQuestion.saysCompound("Zeeshan ko 1000 de gaya"))
    }
}
