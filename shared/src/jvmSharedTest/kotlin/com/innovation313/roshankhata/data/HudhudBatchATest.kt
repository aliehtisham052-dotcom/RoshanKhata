package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch A of 15 Dec 2026: BC-1134 (a return said as a noun drafted opposite sides by script), BC-1135 (a customer named "ممتاز"
 * never found across scripts), BC-1150 (a stock rule took a money question once the sense was unsure), the owner's D15-06 (the
 * cashbook over a long span) and D15-08 (no crop word as a customer's alias). Invented names and amounts only.
 */
class HudhudBatchATest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model (app/src/main/assets/hudhud/sense.bin) is needed" }) }

    private val book = listOf("Kamran", "Saleem Raza", "Tahir").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Urea", "DAP").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }

    private fun read(s: String, names: List<Hudhud.Name> = book): Ask {
        val a = Hudhud.understand(s, names, emptyList(), null, goods, null, emptyList())
        return (a as? Ask.Guessed)?.ask ?: a
    }

    private fun entry(s: String, names: List<Hudhud.Name> = book): Ask.Entry {
        val a = read(s, names)
        assertTrue("$s -> $a", a is Ask.Entry)
        return a as Ask.Entry
    }

    // ------------------------------------------------------------------------------------------------ BC-1134

    @Test fun `a man's return or recovery said as a noun after his ki is money got in every script`() {
        for (s in listOf("کامران کی 500 کی واپسی", "کامران کی 500 کی واپسیاں", "کامران کی 500 کی واپسی ہوئی", "Kamran ki 500 ki wapsi",
            "Kamran ki 500 ki wapsiyan", "कामरान की 500 की वापसी", "کامران کی 500 کی وصولی", "کامران کی 500 کی وصولی ہوئی",
            "Kamran ki 500 ki wasooli")) {
            val e = entry(s)
            assertFalse("$s drafted 'I gave'", e.isGiven)
            assertEquals(s, 500.0, e.amount, 0.0)
            assertEquals(s, listOf(1L), e.ids)
        }
    }

    @Test fun `the noun beside a doer or a receiver reads as before, and nobody named drafts nothing`() {
        // The earlier try (the nouns in VoiceEntry.GOT) turned these; the possessive frame alone is read.
        assertFalse(entry("Kamran ne 500 ki wapsi ki").isGiven)
        assertTrue(entry("Kamran ko 500 wapsi kiye").isGiven)
        assertTrue(entry("کامران کو 500 واپسی کیے").isGiven)
        assertFalse(entry("کامران نے 500 کی واپسی کی").isGiven)
        assertFalse("nobody named: no draft", read("supplier ko 500 ki wapsi") is Ask.Entry)
        // A noun that runs either way is not in the frame: the reading is the one it was.
        assertTrue(entry("کامران کی 500 کی چیز").isGiven)
    }

    // ------------------------------------------------------------------------------------------------ BC-1135

    @Test fun `a letter written twice is read twice too, so Mumtaz meets its Urdu spelling both ways`() {
        assertEquals("ممتاز", HudhudNameBridge.arabicLettersTwice("ممتاز"))
        assertNull(HudhudNameBridge.arabicLettersTwice("علی"))
        assertTrue(HudhudNameBridge.meetsLetters(HudhudNameBridge.arabicLettersTwice("ممتاز")!!, HudhudNameBridge.latinLetters("Mumtaz")))
        assertFalse(HudhudNameBridge.meetsLetters(HudhudNameBridge.arabicLetters("ممتاز"), HudhudNameBridge.latinLetters("Mumtaz")))
        // A doubling read once still meets as before: "اللہ" is the one "l" of Abdullah.
        assertTrue(HudhudNameBridge.meets("عبداللہ", "Abdullah"))
        val latin = book + Hudhud.Name(9L, "Mumtaz")
        assertEquals(Ask.Parties(listOf(9L)), read("ممتاز کا بیلنس", latin))
        assertEquals(Ask.Parties(listOf(9L)), read("مُمتاز کا بیلنس", latin))
        assertEquals(listOf(9L), entry("ممتاز کو 500 دیے", latin).ids)
        assertTrue(entry("ممتاز کو 500 دیے", latin).isGiven)
        assertEquals(listOf(9L), entry("ممتاز نے 300 دیے", latin).ids)
        val urdu = book + Hudhud.Name(9L, "ممتاز")
        assertEquals(Ask.Parties(listOf(9L)), read("Mumtaz ka balance", urdu))
        assertEquals(Ask.Parties(listOf(9L)), read("ممتاز کا بیلنس", urdu))
        assertEquals(listOf(9L), entry("Mumtaz ko 500 diye", urdu).ids)
        // With no Mumtaz in the book the word is praise, as before.
        assertEquals(Ask.Chat(Hudhud.Talk.PRAISE), read("ممتاز"))
        assertEquals(Ask.Chat(Hudhud.Talk.PRAISE), read("عمل ممتاز"))
    }

    // ------------------------------------------------------------------------------------------------ BC-1150

    private val stuck = listOf("how much money is stuck outside", "how much money is stuck", "money stuck outside",
        "how much of my money is held up outside", "how much money is held up")

    @Test fun `a money question is never the low stock by the rules, with the sense or without it`() {
        val shipped = HudhudModelTest.shippedModel()
        try {
            HudhudSense.use(null)
            for (s in stuck) assertFalse("$s (no sense) -> ${read(s)}", read(s) == Ask.Status(Hudhud.StatusOf.LOW_STOCK))
            // A word of stock said as itself keeps the shelf.
            for (s in listOf("how much stock is stuck", "low stock", "kaunsa maal kam hai"))
                assertEquals(s, Ask.Status(Hudhud.StatusOf.LOW_STOCK), read(s))
        } finally {
            HudhudSense.use(shipped)
        }
    }

    @Test fun `the stuck money stays the shop's to get under every shuffle of the same bank`() {
        val bank = HudhudModelTest.bank()
        val problems = ArrayList<String>()
        try {
            for ((seed, model) in listOf(HudhudSense.SEED to HudhudModelTest.shippedModel()) + HudhudModelTest.otherSenses(bank)) {
                HudhudSense.use(model)
                // The shop's to get, or nothing read ("money stuck outside", three words, is not understood under one shuffle): never the shelf.
                for (s in stuck) {
                    val a = read(s)
                    if (a != Ask.Figure(VoiceQuestion.Kind.TO_GET) && a != Ask.Unknown) problems += "  seed $seed: $s -> $a"
                }
                for (s in stuck.dropLast(3)) if (read(s) != Ask.Figure(VoiceQuestion.Kind.TO_GET)) problems += "  seed $seed: $s -> ${read(s)}"
                for (s in listOf("how much stock is stuck", "kaunsa maal kam hai"))
                    if (read(s) != Ask.Status(Hudhud.StatusOf.LOW_STOCK)) problems += "  seed $seed: $s -> ${read(s)}"
            }
        } finally {
            HudhudSense.use(HudhudModelTest.shippedModel())
        }
        assertTrue(problems.joinToString("\n", "${problems.size} readings moved:\n"), problems.isEmpty())
    }

    // ------------------------------------------------------------------------------------------------ D15-06

    @Test fun `the cashbook goes through over any span, its card adding up a long one`() {
        for (w in VoiceQuestion.Window.values()) assertEquals(Ask.Cashbook(w), Hudhud.keepWithinReach(Ask.Cashbook(w)))
        assertEquals(Ask.Cashbook(VoiceQuestion.Window.THIS_YEAR), read("cashbook this year"))
        assertEquals(Ask.Cashbook(VoiceQuestion.Window.THIS_YEAR), read("is saal ka cashbook"))
        assertEquals(Ask.Cashbook(VoiceQuestion.Window.LAST_YEAR), read("cashbook pichle saal"))
        assertEquals(Ask.Cashbook(VoiceQuestion.Window.ALL_TIME), read("cashbook all time"))
        // A span he has no figure for offers the spans the sums can give, never another in its place.
        val limit = read("cashbook last 3 months")
        assertTrue("$limit", limit is Ask.SpanLimit && limit.long && limit.options.all { it is Ask.Cashbook })
        // The rows' readers are still held to the short spans.
        assertTrue(Hudhud.keepWithinReach(Ask.Collected(VoiceQuestion.Window.THIS_YEAR)) is Ask.SpanLimit)
        assertTrue(Hudhud.keepWithinReach(Ask.Returns(VoiceQuestion.Window.ALL_TIME)) is Ask.SpanLimit)
    }

    // ------------------------------------------------------------------------------------------------ D15-08

    private fun add(said: String, kind: AliasKind = AliasKind.PARTY, target: Long = 1L) =
        AliasBook.add(emptyList(), kind, target, said, 1_000L, book, goods, gate = { s, k -> HudhudAliasGate.quick(s, k) }).second

    @Test fun `a crop or the field is never a customer's alias, in three scripts`() {
        for (w in listOf("fasal", "fasl", "فصل", "फसल", "fasal wala", "gandum", "گندم", "गेहूं", "kapas wala", "کپاس والا", "धान",
            "crop", "kapas", "makai", "sarson", "ganna"))
            assertTrue("'$w' was kept", add(w) is AliasBook.Result.OrdinaryWord)
        assertTrue(HudhudAliasGate.check("fasal", AliasKind.PARTY, full = false).let { !it.safe })
        // A man's own name word is his ("kapas" of Kapas Khan), and a shop word is kept as before.
        assertFalse(AliasBook.cropWords("kapas", Hudhud.Name(7L, "Kapas Khan")))
        assertTrue(AliasBook.cropWords("kapas"))
        assertTrue(add("pappu") is AliasBook.Result.Added)
        assertTrue(add("lala") is AliasBook.Result.Added)
    }

    @Test fun `a crop alias kept by an older list names nobody`() {
        val planted = Alias(1L, AliasKind.PARTY, 1L, "fasal", "fasal", "Kamran", 0L, 0L, 0L, true)
        for (s in listOf("fasal ka balance", "fasal achi hui to 6000 de dega", "fasal ko 500 diye")) {
            assertEquals(s, Hudhud.understand(s, book, emptyList(), null, goods, null, emptyList()),
                Hudhud.understand(s, book, emptyList(), null, goods, null, emptyList(), listOf(planted)))
        }
    }
}
