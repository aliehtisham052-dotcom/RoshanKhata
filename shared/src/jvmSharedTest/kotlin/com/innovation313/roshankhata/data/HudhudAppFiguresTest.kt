package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Module 9, how this app works out its own figures (22 Dec 2026, BC-2100). Released on 23 Dec 2026 after an AI's
 * review (never a person's: the card says so); most tests put a copy of the table with them ACTIVE in its place, so they hold whatever the status is. Names and goods are invented.
 */
class HudhudAppFiguresTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf("Kamran Traders", "Saleem Raza", "Tahir Mehmood").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Urea", "DAP").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }
    private fun read(said: String, lang: String = "ur-Latn") = Hudhud.understand(said, names, HudhudRealPages.forApp(lang), lang, goods, null)

    private val own = HudhudKnowledgeAtoms.ALL.filter { it.module == 9 }
    private val active = HudhudKnowledgeAtoms.ALL.map { if (it.module == 9) it.copy(status = KnowStatus.ACTIVE) else it }
    private fun <T> released(block: () -> T): T = HudhudKnowledge.withTable(active, block)

    private val questions = mapOf(
        "K901" to listOf("net balance kaise banta hai", "khalis baqaya kaise banta hai", "خالص بقایا کیسے بنتا ہے", "शुद्ध बकाया कैसे बनता है"),
        "K902" to listOf("lena hai aur dena hai mein farq", "what is the difference between to get and to give"),
        "K903" to listOf("kisi ka baqaya kaise banta hai", "how is a customer's balance worked out"),
        "K904" to listOf("chalta hua baqaya kya hota hai", "baqaya kaise badalta hai", "running balance ka matlab"),
        "K905" to listOf("munafa kaise banta hai", "munafa mein kya kya shamil hai", "profit kis hisaab se nikalta hai", "how is profit worked out", "منافع کیسے بنتا ہے", "मुनाफा कैसे बनता है"),
        "K906" to listOf("sales report ka munafa kaise banta hai", "gross profit aur net profit mein farq", "difference between gross profit and net profit"),
        "K907" to listOf("munafe ki jagah dash kyun hai", "why is profit shown as a dash", "منافع کی جگہ ڈیش کیوں ہے"),
        "K908" to listOf("munafe mein kaun sa kharch ginta hai", "which expenses are counted in profit"),
        "K909" to listOf("stock ki maliyat kaise banti hai", "how is stock value calculated", "اسٹاک کی مالیت کیسے بنتی ہے"),
        "K910" to listOf("stock kitne din chalega ye kaise nikalta hai"),
        "K911" to listOf("order ki miqdaar kaise nikalti hai", "how is the order quantity worked out"),
        "K912" to listOf("pending cheque ka matlab", "due cheque kya hota hai"),
        "K913" to listOf("cheque se baqaya kab badalta hai", "when does a cheque change the balance"),
        "K914" to listOf("qist plan kaise ginta hai", "how does an instalment plan work"),
        "K915" to listOf("plan kab due hota hai", "when is a plan due"),
        "K916" to listOf("purana udhaar kaise ginta hai"),
        "K917" to listOf("payment radar kaise kaam karta hai", "how does the payment radar work", "پیمنٹ ریڈار کیسے کام کرتا ہے"),
        "K918" to listOf("der se dene walon mein kaun ginta hai", "who is counted as a late payer"),
        "K919" to listOf("ek shakhs ka hissa kaise nikalta hai"),
        "K920" to listOf("galla kaise banta hai", "galle ka hisaab kaise banta hai"),
        "K921" to listOf("day close ka farq kaise nikalta hai"),
        "K922" to listOf("cashbook ka farq kaise nikalta hai"),
        "K923" to listOf("supplier ko dena kaise ginta hai"),
        "K924" to listOf("order aur bill mein farq", "difference between a purchase order and a bill"),
        "K925" to listOf("points kaise ginte hain", "how are loyalty points counted"),
        "K926" to listOf("wapsi ki raqam kaise banti hai"),
        "K927" to listOf("tankhwah kaise banti hai", "how is salary worked out"),
        "K928" to listOf("cash flow ka andaza kaise banta hai"),
        "K929" to listOf("mahine ka muqabla kaise banta hai"),
        "K930" to listOf("recycle bin ki entry total mein ginti hai", "are recycle bin entries counted"),
        "K931" to listOf("ghanti kya batati hai", "what does the bell tell"),
        "K932" to listOf("andaza aur hisaab mein farq", "andaza ka matlab")
    )

    @Test fun `every card names the Formula Book, waits for a person or was reviewed, and only then answers`() {
        assertEquals(32, own.size)
        assertEquals(own.map { it.id }.toSet(), questions.keys)
        for (a in own) {
            assertTrue(a.id, a.formulas.isNotEmpty() && a.sources.single().contains("Formula Book"))
            assertFalse("${a.id}: no person has read it", a.reviewed && a.reviewDate.isEmpty())
            if (a.reviewedBy == KnowledgeAtom.PENDING) {
                assertFalse(a.id, a.answers)
                assertNull(a.id, HudhudKnowledge.atom(a.id))
                for (q in questions.getValue(a.id)) assertTrue("${a.id}: $q", (HudhudKnowledge.read(q))?.atom != a.id)
            }
        }
    }

    @Test fun `each card is asked for in the shopkeeper's words, through the whole reader`() = released {
        val wrong = questions.flatMap { (id, list) -> list.mapNotNull { q ->
            val got = (read(q) as? Ask.Knowledge)?.atom
            if (got == id) null else "$id: $q -> $got"
        } }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    /** The book's own figures stay the book's: the cards change no reading but the ones above. */
    @Test fun `a figure, a name or a span is never read as an explanation`() {
        val asks = listOf(
            "munafa kitna hua", "is mahine ka munafa", "is mahine munafa kitna hua", "aaj ka munafa batao", "munafa kyun kam hua", "net balance", "net balance kitna hai",
            "Kamran Traders ka baqaya", "Kamran Traders ka baqaya kitna hai", "Kamran Traders se lena hai ya dena hai", "kul kitna lena hai", "kul kitna dena hai",
            "mujhe kitna milna hai", "supplier ko kitna dena hai", "galla kitna hai", "galle mein kitna cash hai", "stock ki maliyat kitni hai", "stock value", "Urea ka stock",
            "Urea kitne din chalegi", "pending cheque kitne hain", "cheque dikhao", "late payers", "kaun late hai", "purana udhaar dikhao", "is mahine ka muqabla dikhao",
            "Saleem Raza ko 500 diye", "Tahir Mehmood se 500 liye", "kis ko sab se zyada dena hai", "how much profit this month", "what is my net balance", "who owes me most",
            "tankhwah kitni baqi hai", "Saleem Raza ke points kitne hain", "aaj wapsi kitni hui", "منافع کتنا ہوا", "مجھے کتنا ملنا ہے", "मुनाफा कितना हुआ"
        )
        for (said in asks) {
            val before = read(said)
            assertEquals(said, before, released { read(said) })
            assertFalse(said, (before as? Ask.Knowledge)?.atom?.startsWith("K9") == true)
        }
    }

    @Test fun `the chips of the app's own cards are cards that answer, three at most, and a general card leads to the app's own`() {
        released {
            for (a in own) {
                val next = AnswerKnowledge.next(Ask.Knowledge(a.kind, atom = a.id)).map { (it as Ask.Knowledge).atom }
                assertTrue("${a.id} $next", next.size in 1..3 && a.id !in next && next.all { HudhudKnowledge.atom(it) != null })
            }
            assertEquals("K901", (AnswerKnowledge.next(Ask.Knowledge(KnowKind.GENERAL_GUIDANCE, atom = "K103")).first() as Ask.Knowledge).atom)
            assertEquals("K905", (AnswerKnowledge.next(Ask.Knowledge(KnowKind.GENERAL_GUIDANCE, atom = "K208")).first() as Ask.Knowledge).atom)
        }
        assertNotNull(AnswerKnowledge.next(Ask.Knowledge(KnowKind.GENERAL_GUIDANCE, atom = "K103")).firstOrNull())
    }

    /** The other knowledge cards read as they did once these are released: no general question is taken over. */
    @Test fun `releasing the cards moves no general card`() {
        for (said in listOf("margin kya hota hai", "net balance ka matlab", "gross profit kya hai", "stock cover kaise nikalein", "ageing kya hoti hai", "cash aur munafa mein farq",
            "bounced cheque kya hai", "loyalty points kya hai", "credit limit kya hoti hai", "fifo aur fefo mein farq")) {
            assertEquals(said, read(said), released { read(said) })
        }
    }
}
