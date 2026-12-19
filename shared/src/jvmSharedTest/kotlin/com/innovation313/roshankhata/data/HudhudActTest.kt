package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudAct.Act
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The act of a turn (S17, [HudhudAct], 19 Dec 2026): one row per act, the act's cue words in the languages that have them
 * (signals.tsv CAN and OPINION; sd/ar/fa/bn/in not native-verified, D17), and the check and balance against the meaning — a request or
 * "can I" cue never turns a figure asked. The act is a label beside the reading; the reading is the test's input, never changed.
 */
class HudhudActTest {

    private fun act(heard: String, ask: Hudhud.Ask, lang: String? = "ur-Latn", correction: Boolean = false): Act =
        HudhudAct.of(heard, ask, HudhudReply.found(heard, lang), correction)

    private val figure = Hudhud.Ask.Figure(VoiceQuestion.Kind.TO_GET)

    @Test fun `one row per act`() {
        assertEquals(Act.ASK_FIGURE, act("Kamran ka baqaya kitna hai?", Hudhud.Ask.Parties(listOf(1L))))
        assertEquals(Act.ASK_YESNO, act("Kya Adnan Aslam ka khata hai?", Hudhud.Ask.Exists(emptyList(), "Adnan Aslam")))
        assertEquals(Act.ASK_HOWTO, act("Cheque kaise likhte hain?", Hudhud.Ask.Help("intro_cheques")))
        assertEquals(Act.ASK_CAN, act("Kya customer ko hisaab bhej sakte hain, ye ho sakta hai?", Hudhud.Ask.Help("faq_khata_link")))
        assertEquals(Act.ASK_ADVICE, act("Kis se paisay wapas maangun pehle?", Hudhud.Ask.Advise(Hudhud.AdviseOf.CHASE)))
        assertEquals(Act.REQUEST_ACTION, act("Ali Raza ko 500 diye", Hudhud.Ask.Entry(500.0, true, listOf(1L), listOf("ali", "raza"))))
        assertEquals(Act.SUGGEST_OR_TELL, act("Mujhe lagta hai stock kam hai", Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK)))
        assertEquals(Act.CORRECT, act("Nahi, mera matlab Rashid ka nahi", Hudhud.Ask.Unknown, correction = true))
        assertEquals(Act.COMPARE, act("Is mahine aur pichle mahine ka farq?", Hudhud.Ask.Trend(VoiceQuestion.Window.THIS_MONTH)))
        assertEquals(Act.SOCIAL, act("Shukriya", Hudhud.Ask.Chat(Hudhud.Talk.THANKS)))
        // Every act is reachable from the table above.
        val seen = setOf(Act.ASK_FIGURE, Act.ASK_YESNO, Act.ASK_HOWTO, Act.ASK_CAN, Act.ASK_ADVICE, Act.REQUEST_ACTION, Act.SUGGEST_OR_TELL,
            Act.CORRECT, Act.COMPARE, Act.SOCIAL)
        assertEquals(Act.values().toSet(), seen)
    }

    @Test fun `the can cue in every language that has it`() {
        val help = Hudhud.Ask.Help("faq_khata_link")
        for ((lang, s) in listOf(
            "en" to "is it possible to send the statement on whatsapp", "ur-Latn" to "kya statement bhejna mumkin hai",
            "ur" to "کیا حساب بھیجنا ممکن ہے", "hi" to "क्या हिसाब भेजना संभव है", "sd" to "ڇا حساب موڪلڻ ممڪن آهي",
            "bn" to "হিসাব পাঠানো কি সম্ভব", "ar" to "هل يمكن إرسال الحساب", "fa" to "امکان دارد حساب را بفرستم",
            "in" to "bisakah kirim tagihan lewat whatsapp"
        )) assertEquals("$lang: $s", Act.ASK_CAN, act(s, help, lang))
    }

    @Test fun `the opinion cue in every language that has it`() {
        val low = Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK)
        for ((lang, s) in listOf(
            "en" to "i think the stock is low", "ur-Latn" to "mera khayal hai stock kam hai", "ur" to "مجھے لگتا ہے اسٹاک کم ہے",
            "hi" to "मुझे लगता है स्टॉक कम है", "sd" to "منهنجو خيال آهي اسٽاڪ گهٽ آهي", "bn" to "আমার মনে হয় মাল কম",
            "ar" to "أعتقد أن المخزون قليل", "fa" to "به نظرم موجودی کم است", "in" to "saya rasa stok menipis"
        )) assertEquals("$lang: $s", Act.SUGGEST_OR_TELL, act(s, low, lang))
    }

    @Test fun `the meaning decides when the cue and the reading disagree`() {
        // "bata do" is asking, and a figure asked stays a figure asked.
        assertEquals(Act.ASK_FIGURE, act("baqaya bata do", figure))
        // A "can" cue with a figure: the figure, not a "can I".
        assertEquals(Act.ASK_FIGURE, act("kya Ali ka baqaya dekh sakte hain, ho sakta hai?", Hudhud.Ask.Parties(listOf(1L))))
        // "kitna lagta hai" (what does it cost) is no opinion: bare "lagta hai" is not a cue.
        assertEquals(Act.ASK_FIGURE, act("Urea kitne ka lagta hai", Hudhud.Ask.Goods(listOf(100L), Hudhud.GoodsFacet.PRICE)))
        // A thanks with nothing placed is small talk.
        assertEquals(Act.SOCIAL, act("shukriya", Hudhud.Ask.Unknown))
        // An order said to words not placed is a request ("kar do").
        assertEquals(Act.REQUEST_ACTION, act("is ko band kar do", Hudhud.Ask.Unknown))
    }

    @Test fun `the act rides on the signals and never changes the reading`() {
        val s = HudhudReply.signals("mera khayal hai stock kam hai", Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK), HudhudDialogue.State(), false, "ur-Latn")
        assertEquals(Act.SUGGEST_OR_TELL, s.act)
        assertTrue(HudhudReply.Signal.OPINION in s.said)
    }
}
