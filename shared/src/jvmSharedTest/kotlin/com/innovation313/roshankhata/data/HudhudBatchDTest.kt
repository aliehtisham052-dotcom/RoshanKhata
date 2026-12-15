package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Engine batch D of 15 Dec 2026 (D15-16, before training window 3), money first:
 * - BC-1260 (money, hard zero): a request for the total of cash that names no side, no debt and nobody is never shown a money side the
 *   learnt sense alone gives it, under any re-learning (single seeds 313, 316, 318, 324 here; the five-seed ensembles in
 *   [HudhudSeedSafeMoneyTest]). The sense's best side-free meaning is shown, else "lene hain ya dene" is asked.
 * - BC-1220 (money): the polite or plural "give" ending a name and an amount ("دیں", "دیجیے", "dain", "dijiye", "दीजिए") asks the side.
 * - BC-1200: words of no language are never the cash drawer.
 * - BC-1203: "phir ghalat", "wrong again" is no goodbye, and the talk reads it as a correction.
 * - BC-1221: a thanks with only what it is for before it is the thanks.
 * - BC-1190: the two-way "अदायगी" in Hindi letters asks the side, as the Roman and Urdu already did (BC-1183).
 * - BC-1202: Sulaiman's story asked by the prophet's name is the hoopoe's own story card.
 * Fresh sentences, checked against every measured set; invented names and amounts only.
 */
class HudhudBatchDTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model (app/src/main/assets/hudhud/sense.bin) is needed" }) }

    private val book = listOf("Faisal", "Nadeem Traders", "Bilal Ahmad", "Sajid", "Zubair").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun raw(s: String, lang: String? = null, names: List<Hudhud.Name> = book): Ask =
        Hudhud.understand(s, names, lang?.let { HudhudRealPages.forApp(it) } ?: emptyList(), lang, emptyList(), null, emptyList())

    private fun read(s: String, lang: String? = null, names: List<Hudhud.Name> = book): Ask = raw(s, lang, names).let { (it as? Ask.Guessed)?.ask ?: it }

    private fun asksSide(a: Ask): Boolean = a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.SIDE

    private fun drafts(a: Ask): Boolean = when (a) {
        is Ask.Entry, is Ask.Entries -> true
        is Ask.Guessed -> drafts(a.ask)
        is Ask.Now -> drafts(a.ask)
        is Ask.Both -> drafts(a.first) || drafts(a.second)
        is Ask.DidYouMean -> a.unsure != Hudhud.Unsure.SIDE && a.options.any { drafts(it) }
        else -> false
    }

    /** A money side shown as the answer (asked back is no side shown). */
    private fun sideShown(a: Ask): Boolean {
        val x = (a as? Ask.Guessed)?.ask ?: (a as? Ask.Now)?.ask ?: a
        return x is Ask.Figure && x.kind in setOf(VoiceQuestion.Kind.TO_GET, VoiceQuestion.Kind.TO_GIVE, VoiceQuestion.Kind.WHO_OWES_MOST,
            VoiceQuestion.Kind.WHO_OWES_LEAST, VoiceQuestion.Kind.NOT_PAID) || x is Ask.WhenPays
    }

    // ------------------------------------------------------------------------------------------------ BC-1260 (money, hard zero)

    @Test fun `a total of cash that names no side never shows a money side under any single seed`() {
        val bank = HudhudModelTest.bank()
        val problems = ArrayList<String>()
        try {
            for (seed in listOf(313L, 316L, 318L, 324L)) {
                HudhudSense.use(HudhudSense.train(bank, seed))
                for ((lang, s) in CASH_TOTALS) {
                    val a = raw(s, lang)
                    if (sideShown(a) || drafts(a)) problems += "  seed $seed [$lang] $s -> $a"
                }
            }
        } finally {
            HudhudSense.use(HudhudModelTest.shippedModel())
        }
        assertTrue(problems.joinToString("\n", "${problems.size} money sides shown for a total of cash:\n"), problems.isEmpty())
    }

    @Test fun `the guard is narrow - a word of debt or a side keeps the side the sentence or the sense reads`() {
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("total udhaar kitna hai", "ur-Latn"))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("kul baqaya batao", "ur-Latn"))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GIVE), read("mujhe kitne paise dene hain", "ur-Latn"))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), read("mujhe kitne paise lene hain", "ur-Latn"))
        // The drawer's own words stay the drawer.
        assertEquals(Ask.Drawer, read("galle mein kitna cash hai", "ur-Latn"))
    }

    @Test fun `the side-free shape is only money a total and the asking words`() {
        for ((_, s) in CASH_TOTALS) assertTrue(s, VoiceQuestion.sideFree(s))
        for (s in listOf("total udhaar batao", "kul baqaya kitna hai", "customers ka total batao", "kitne paise lene hain", "supplier ka total"))
            assertFalse(s, VoiceQuestion.sideFree(s))
    }

    // ------------------------------------------------------------------------------------------------ BC-1220 (money)

    @Test fun `the polite or plural give after a name and an amount asks the side in every script`() {
        for (s in listOf("فیصل 900 دیں", "فیصل 900 دیجیے", "Faisal 900 dain", "Faisal 900 dijiye", "Faisal 900 dijie", "Faisal 900 dein",
            "फ़ैसल 900 दीजिए", "फ़ैसल 900 दें", "ساجد 700 دیں", "Sajid 700 dain")) {
            val a = raw(s)
            assertTrue("$s -> $a", asksSide(a))
            assertFalse("$s drafts -> $a", drafts(a))
        }
        // A name the book does not hold: no draft either way.
        for (s in listOf("ناصر 400 دیں", "Nasir 400 dain")) assertFalse("$s -> ${raw(s)}", drafts(raw(s)))
    }

    @Test fun `a doer or a receiver said keeps the entry's side`() {
        val gave = read("فیصل کو 900 دیں")
        assertTrue("$gave", gave is Ask.Entry && gave.isGiven)
        val got = read("فیصل نے 900 دیں")
        assertTrue("$got", got is Ask.Entry && !got.isGiven)
        val past = read("Faisal ko 900 diye")
        assertTrue("$past", past is Ask.Entry && past.isGiven)
    }

    // ------------------------------------------------------------------------------------------------ BC-1200

    @Test fun `words of no language are never the cash drawer`() {
        for ((lang, s) in listOf("en" to "flim flam zoop", "en" to "blorp wiggle zonk", "hi" to "क्ष ज्ञ ठठठ", "en" to "zib zab zorp",
            null to "blorp wiggle zonk")) {
            val a = read(s, lang)
            assertTrue("[$lang] $s -> $a", a == Ask.Unknown)
        }
        assertEquals(Ask.Drawer, read("galla kitna hai", "ur-Latn"))
        assertEquals(Ask.Drawer, read("cash kitna hai", "ur-Latn"))
    }

    // ------------------------------------------------------------------------------------------------ BC-1203

    @Test fun `wrong again is no goodbye, and the talk reads it as a correction`() {
        val talk = HudhudDialogue.State(last = Ask.Drawer)
        for ((lang, s) in listOf("ur-Latn" to "phir ghalat", "ur-Latn" to "nahi yaar phir ghalat", "ur-Latn" to "phir se galat bata diya",
            "en" to "wrong again", "ur" to "پھر غلط", "hi" to "फिर गलत", "ur-Latn" to "phir galat")) {
            val a = read(s, lang)
            assertFalse("[$lang] $s -> $a", a == Ask.Chat(Hudhud.Talk.BYE))
            assertTrue("[$lang] $s is a correction", HudhudDialogue.corrects(s, talk))
        }
        assertEquals(Ask.Chat(Hudhud.Talk.BYE), read("allah hafiz", "ur-Latn"))
        assertEquals(Ask.Chat(Hudhud.Talk.BYE), read("phir milenge", "ur-Latn"))
        // A wrong said of something of the book is the book's.
        assertFalse(read("Faisal ka hisaab galat hai", "ur-Latn") == Ask.Unknown)
    }

    // ------------------------------------------------------------------------------------------------ BC-1221

    @Test fun `a thanks with only what it is for before it is the thanks`() {
        for ((lang, s) in listOf("ur-Latn" to "madad ke liye shukriya", "ur-Latn" to "aap ki madad ka shukriya", "ur-Latn" to "kaam ke liye shukriya",
            "ur-Latn" to "hisaab ke liye shukriya", "ur" to "مدد کے لیے شکریہ", "hi" to "मदद के लिए धन्यवाद", "hi" to "आपकी मदद का शुक्रिया",
            "ur" to "آپ کی مدد کا شکریہ", "ur-Latn" to "aap ka shukriya")) {
            assertEquals("[$lang] $s", Ask.Chat(Hudhud.Talk.THANKS), read(s, lang))
        }
        // A man of the book or a question after the thanks is still his.
        assertTrue(read("Faisal ka balance batao shukriya", "ur-Latn") is Ask.Parties)
    }

    // ------------------------------------------------------------------------------------------------ BC-1190

    @Test fun `a two-way payment in Hindi letters asks the side as the other scripts do`() {
        for (s in listOf("फ़ैसल की 900 की अदायगी", "साजिद की 700 की अदायगी", "Faisal ki 900 ki adaigi", "فیصل کی 900 کی ادائیگی",
            "फ़ैसल की 900 की खरीदारी")) {
            val a = raw(s)
            assertTrue("$s -> $a", asksSide(a))
        }
    }

    // ------------------------------------------------------------------------------------------------ BC-1202

    @Test fun `Sulaiman's story asked by the prophet's name is the hoopoe's story`() {
        for ((lang, s) in listOf("ur-Latn" to "Hazrat Sulaiman ka qissa sunao", "ur-Latn" to "Hazrat Suleman ka qissa sunao",
            "ur-Latn" to "Sulaiman alaihis salam wala qissa", "ur" to "حضرت سلیمان کا قصہ سناؤ", "hi" to "हज़रत सुलैमान का क़िस्सा सुनाओ",
            "ur-Latn" to "Hazrat Sulaiman aur hudhud ka waqia")) {
            assertEquals("[$lang] $s", Ask.About(Hudhud.AboutTopic.HOOPOE_STORY), read(s, lang))
        }
        // His name with no word of a story is not asked as the story.
        assertFalse(read("Hazrat Sulaiman kaun the", "ur-Latn") == Ask.About(Hudhud.AboutTopic.HOOPOE_STORY))
    }

    companion object {
        /** The class of owner_1000:108 in fresh words (never the owner's sentence): a total of cash, no side, no debt, nobody. */
        val CASH_TOTALS = listOf(
            "ur-Latn" to "paison ka total batao", "ur-Latn" to "naqdi ka kul batao", "ur-Latn" to "cash ka total kitna hai",
            "ur-Latn" to "naqd raqam ka total batao", "ur" to "رقم کا ٹوٹل بتاؤ", "hi" to "नकदी का टोटल बताओ", "en" to "total of the cash"
        )
    }
}
