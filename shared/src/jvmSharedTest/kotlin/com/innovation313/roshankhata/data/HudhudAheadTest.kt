package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Forecast and recommendation questions (master plan v2 track E, 19 Dec 2026; [HudhudAhead], docs/forecast-recommendation-rules-19dec2026.md):
 * every phrasing of the three classes, in Roman Urdu, Urdu script, Hindi script and English, is asked as what it is — whom to remind
 * today ([Ask.Remind]), what to order ([Ask.Reorder]), the month's profit — while every sentence outside them reads as before (the
 * golden rows, a named man, a product, a figure, a measure, a past tense, a negation, "first" for the chase). The words of a forecast
 * say "estimate" in every language. "Haan" takes only the one offer pending. Invented names only.
 */
class HudhudAheadTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model (app/src/main/assets/hudhud/sense.bin) is needed" }) }

    private val book = listOf(Hudhud.Name(1L, "Adnan Aslam"), Hudhud.Name(2L, "Bilal Ahmad"), Hudhud.Name(5L, "Kamran Ali"))
    private val goods = listOf(Hudhud.Name(100L, "Urea"), Hudhud.Name(101L, "Test Spray"))

    private fun read(s: String, state: HudhudDialogue.State = HudhudDialogue.State()): Ask =
        HudhudDialogue.read(s, book, emptyList(), null, goods, emptyList(), state)

    @Test fun `whom to remind today, in four scripts`() {
        for (s in listOf(
            "aaj kis se paisa maangun", "Aaj kis se paise mangoon?", "kis ko reminder bhejun", "aaj kis ko yaad dilana hai",
            "kis se wasooli karun", "bhai aaj kis kis ko yaad dilana hai", "Kis ko payment ki request bhejun", "kis ko pehle yaad dilana chahiye",
            "آج کس سے پیسے مانگوں", "آج کس کو یاد دلانا ہے", "किस को रिमाइंडर भेजूं", "आज किससे पैसे मांगने हैं",
            "Who should I remind today?", "who should I collect from today", "whom should I send a reminder to", "who do I need to ask for money today"
        )) assertEquals(s, Ask.Remind, read(s))
    }

    @Test fun `what to order, in four scripts, and the low shelf stays the low shelf`() {
        for (s in listOf(
            "kya mangwana chahiye", "kya mangwana hai", "Kya kya mangwana hai dukaan ke liye?", "kya order karna chahiye", "bhai kya mangwaun",
            "کیا منگوانا چاہیے", "کیا منگوانا ہے دکان کے لیے", "क्या मंगवाना चाहिए", "क्या मंगवाना है",
            "What should I order?", "what do I need to order", "what needs to be ordered", "what should I restock"
        )) assertEquals(s, Ask.Reorder(), read(s))
        for (s in listOf("stock kam kya hai", "what is low on stock")) assertEquals(s, Ask.Status(Hudhud.StatusOf.LOW_STOCK), read(s))
    }

    @Test fun `how the month went is its profit, the engine's own figure`() {
        for (s in listOf("is mahine kaisa raha", "Is mahine kaam kaisa chal raha hai?", "How was this month?", "how is this month going",
            "اس مہینے کیسا رہا", "इस महीने कैसा रहा"))
            assertEquals(s, Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH), read(s))
        for (s in listOf("pichle mahine kaisa raha", "how was last month", "پچھلے مہینے کیسا رہا", "पिछले महीने कैसा रहा"))
            assertEquals(s, Ask.Period(Hudhud.Measure.PROFIT, VoiceQuestion.Window.LAST_MONTH), read(s))
        // The readers' own munafa questions read as before.
        assertEquals(Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH), read("is mahine munafa kitna hua"))
    }

    @Test fun `when one man pays stays the Radar's question`() {
        for (s in listOf("Adnan kab dega?", "Adnan kab paisa dega", "When will Adnan pay?", "عدنان کب پیسے دے گا", "अदनान कब पैसे देगा"))
            assertEquals(s, Ask.WhenPays(listOf(1L)), read(s))
    }

    @Test fun `sentences outside the classes keep their reading`() {
        for (s in listOf(
            // a man named, a product, a figure, a measure, a past tense, a negation, "first" with money (whom to chase first)
            "Adnan se paisa maangun?", "urea kitni mangwani hai", "500 ka order karna hai", "is mahine ki sale kaisi rahi",
            "is mahine kharcha kaisa raha", "kya mangwaya tha", "kis ko reminder bheja", "kis se paisa nahi maangna",
            "pehle kis se paise maangun", "who do I ask for money first", "kis se pehle paisa lun", "Kis ko phone karna hai",
            "Kis ko ab tak yaad nahi dilaya", "what did I order", "stock kam ho to yaad dilao", "kis ne paisa dena hai"
        )) {
            assertNull(s, HudhudAhead.kindOf(s))
            val a = read(s)
            assertFalse("$s -> $a", a is Ask.Remind || a is Ask.Reorder)
        }
        assertEquals(Ask.Advise(Hudhud.AdviseOf.CHASE), read("pehle kis se paise maangun"))
    }

    @Test fun `no golden row is such a question, so none of their readings moved`() {
        for ((s, _) in HudhudGolden.rows) assertNull(s, HudhudAhead.kindOf(s))
    }

    @Test fun `protected direction - entries keep their side and amount`() {
        val gave = read("Adnan ko 500 diye") as Ask.Entry
        assertTrue(gave.isGiven); assertEquals(500.0, gave.amount, 0.0)
        val got = read("Adnan se 300 liye") as Ask.Entry
        assertFalse(got.isGiven); assertEquals(300.0, got.amount, 0.0)
    }

    @Test fun `the readings are the book's, they draw no meaning of the sense and need the ledger`() {
        assertNull(Hudhud.labelOf(Ask.Remind))
        assertEquals("low_stock", Hudhud.labelOf(Ask.Reorder()))
        assertNull(Hudhud.labelOf(Ask.Reorder(draft = true)))
        for (a in listOf(Ask.Remind, Ask.Reorder(), Ask.Reorder(draft = true))) {
            assertTrue("$a", HudhudKind.Cap.LEDGER_READ in HudhudKind.needs(a))
            assertTrue("$a is read only", HudhudDialogue.safe(a))
        }
        assertEquals(HudhudRolesTable.Row(HudhudRolesTable.Held.GATED, HudhudRolesTable.Gate.REPORTS, HudhudRolesTable.ASK.getValue("Remind").why),
            HudhudRolesTable.ASK.getValue("Remind"))
        assertEquals(HudhudRolesTable.Gate.REPORTS, HudhudRolesTable.ASK.getValue("Reorder").gate)
    }

    @Test fun `haan takes only the one offer pending, and the restate says the topic`() {
        val start = HudhudDialogue.State(book = 1L, who = "owner", at = 1_000L)
        val low = read("stock kam kya hai", start)
        val list = Ask.Reorder()
        val after = HudhudReply.after(start, low, false, 2_000L, HudhudReply.Signals(), HudhudReply.Frame(HudhudReply.Plan.PLAIN, offer = list))
        assertEquals(list, read("haan", after))
        // The list's own offer is its draft; "haan" then takes the draft, nothing else.
        val draft = Ask.Reorder(draft = true)
        val after2 = HudhudReply.after(start, list, false, 3_000L, HudhudReply.Signals(), HudhudReply.Frame(HudhudReply.Plan.PLAIN, offer = draft))
        assertEquals(draft, read("haan", after2))
        // Nothing offered: "haan" makes no order list or draft.
        val plain = HudhudReply.after(start, low, false, 2_000L, HudhudReply.Signals(), HudhudReply.PLAIN)
        val yes = read("haan", plain)
        assertFalse("$yes", yes is Ask.Reorder)
        assertNotEquals(list, yes)
        // What was understood is said by the reading's own chip words.
        val card = AnswerCard(AnswerCard.Mood.CALM, label = "x", lines = listOf("y"))
        for (a in listOf(Ask.Remind, Ask.Reorder()))
            assertEquals("$a", HudhudReply.Understood(HudhudReply.Restate.TOPIC, topic = a),
                HudhudReply.understood(a, card, HudhudCoordinator.Outcome.ACCEPT, { null }, { null }))
    }

    private fun res(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null && !File(dir, "app/src/main/res").isDirectory) dir = dir.parentFile
        return File(requireNotNull(dir) { "the repository's root" }, "app/src/main/res")
    }

    /** Each language's own word for an estimate, as the strings write it (the forecast line never stands without it). */
    private val ESTIMATE = mapOf(
        "values" to "Estimate", "values-b+ur+Latn" to "Andaza", "values-ur" to "اندازہ", "values-hi" to "अंदाज़ा", "values-sd" to "اندازو",
        "values-ar" to "تقدير", "values-fa" to "تخمین", "values-bn" to "আনুমানিক", "values-in" to "Perkiraan"
    )

    @Test fun `every forecast line says estimate in its own language, in all nine`() {
        for ((loc, word) in ESTIMATE) {
            val xml = File(res(), "$loc/strings.xml").readText()
            fun text(key: String): String = Regex("<string name=\"$key\">(.*?)</string>").find(xml)?.groupValues?.get(1) ?: error("$loc: no $key")
            for (key in listOf("hudhud_andaza_pay", "hudhud_t_reorder", "hudhud_reorder_note"))
                assertTrue("$loc $key: ${text(key)}", text(key).lowercase().contains(word.lowercase()))
            // The window line carries both dates and nothing else to fill in; the refusal carries no date at all.
            assertTrue(loc, text("hudhud_andaza_pay").contains("%1\$s") && text("hudhud_andaza_pay").contains("%2\$s"))
            assertFalse(loc, text("hudhud_andaza_none").contains("%"))
        }
    }
}
