// WS5 (2 Dec 2026, the offline-chatbot programme's guard tests). Every API this file calls, read in the sources first:
//   Hudhud.understand(heard, names, topics, language, goods, before, staff): Ask      Hudhud.kt:506-509
//   Hudhud.Name(id, name)                                                             Hudhud.kt:435
//   Hudhud.Ask.Parties / Person / Goods(ids, facet, window) / Entry / Entries          Hudhud.kt:35 / 107 / 110 / 63-70 / 76
//   Hudhud.Ask.WhenPays / NeedName(facet) / DidYouMean(options, unsure) / Figure      Hudhud.kt:79 / 170 / 152 / 32
//   Hudhud.Ask.Unknown, Hudhud.Unsure.SIDE                                            Hudhud.kt:94, 314
//   Hudhud.Facet / GoodsFacet                                                          Hudhud.kt:365 / 369
//   VoiceQuestion.Kind.TO_GET / TO_GIVE, VoiceQuestion.Window.THIS_MONTH              VoiceQuestion.kt:19
//   HudhudCoordinator.outcomeOf(ask, card, text, certainty = null): Verdict            HudhudCoordinator.kt:83-88
//   HudhudCoordinator.Outcome, Verdict(outcome, why, weak)                            HudhudCoordinator.kt:32, 38
//   AnswerCard(mood, ...) with every other field defaulted; AnswerCard.Mood.CALM        AnswerCard.kt:12-
//   HudhudSense.use(model) (internal); HudhudModelTest.shippedModel()                  HudhudSense.kt:121; HudhudModelTest.kt:80
// Every expected value was MEASURED on 2 Dec 2026 by compiling the shared engine with Gradle's own Kotlin compiler (lesson 93,
// scripts/shared_harness) and running this very file; CI's :shared:desktopTest is its first run under Gradle.
package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudCoordinator.Outcome
import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.Hudhud.Facet
import com.innovation313.roshankhata.data.Hudhud.GoodsFacet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Today's guard decisions per entity group (docs/parallel-plan-all-meanings-01dec2026.md row WS5): what the reader does when the
 * PERSON, the PRODUCT or the AMOUNT of a sentence is not one plain thing. These are the decisions a learnt meaning must never
 * undo: a model may pick the meaning, but who, which item, how much and which way stay the rules' (the skill map's section 2,
 * point 6). Not repeated here: the DAO's amount refusal (BookAmountGuardTest), the plain money sentences' side, amount and person
 * (HudhudSentenceWritesNothingTest), the gates (HudhudRolesMatrixTest, HudhudPartyBalanceGateTest).
 *
 * The Coordinator's verdict is asked only where it is decided by the reading alone (NeedName, DidYouMean with a side, Unknown):
 * the card is then irrelevant, so an empty card is passed. Invented names and products only (lesson 80).
 */
class HudhudGroupGuardsTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val language = "ur-Latn"

    /** Two customers share the first name Ali; Bashir is alone. */
    private val names = listOf(Hudhud.Name(6, "Ali Raza"), Hudhud.Name(7, "Ali Khan"), Hudhud.Name(8, "Bashir Ahmad"))

    /** Two products share the word DAP; Urea is alone. */
    private val goods = listOf(Hudhud.Name(100, "Urea"), Hudhud.Name(101, "DAP Fertiliser"), Hudhud.Name(102, "DAP Special"))

    private fun read(s: String): Ask = Hudhud.understand(s, names, emptyList(), language, goods = goods)

    private val noCard = AnswerCard(AnswerCard.Mood.CALM)

    private fun verdict(a: Ask): HudhudCoordinator.Verdict = HudhudCoordinator.outcomeOf(a, noCard, { it })

    /** The reading's kind and its ids, sorted (the order of a choice is the name search's, not a decision). */
    private fun shape(a: Ask): String = when (a) {
        is Ask.Parties -> "Parties" + a.ids.sorted()
        is Ask.Person -> "Person:" + a.facet + a.ids.sorted()
        is Ask.WhenPays -> "WhenPays" + a.ids.sorted()
        is Ask.Goods -> "Goods:" + a.facet + ":" + a.window + a.ids.sorted()
        is Ask.Entry -> "Entry:" + a.amount + ":" + (if (a.isGiven) "gave" else "got") + a.ids.sorted()
        // Which man asked (BC-930): the one entry, offered to its men.
        is Ask.DidYouMean -> if (a.unsure == Hudhud.Unsure.PERSON) "Which:" + shape((a.options.first() as Ask.Entry).copy(ids = a.men)) else a.toString()
        else -> a.toString()
    }

    private fun expectShapes(cases: List<Pair<String, String>>) {
        val wrong = cases.mapNotNull { (s, want) -> shape(read(s)).let { got -> if (got == want) null else "\"$s\": expected $want, read $got" } }
        assertEquals("guard decisions that changed", emptyList<String>(), wrong)
    }

    // ------------------------------------------------------------------------------------------------ PERSON

    @Test
    fun `person - a first name two customers share is a choice of both, for every fact asked`() = expectShapes(listOf(
        "Ali ka balance" to "Parties[6, 7]",
        "Ali bhai ka hisaab" to "Parties[6, 7]",
        "Ali ka number" to "Person:PHONE[6, 7]",
        "Ali ka phone number" to "Person:PHONE[6, 7]",
        "Ali ki limit" to "Person:LIMIT[6, 7]",
        "Ali ka note" to "Person:NOTE[6, 7]",
        "Ali kab dega" to "WhenPays[6, 7]",
        "Ali ki payment kab aayi" to "WhenPays[6, 7]"
    ))

    @Test
    fun `person - the full name, or a part only one man has, is that one man`() = expectShapes(listOf(
        "Ali Raza ka balance" to "Parties[6]",
        "Ali Raza ka balance kitna hai" to "Parties[6]",
        "Ali Khan ka number" to "Person:PHONE[7]",
        "Ali Raza kab dega" to "WhenPays[6]",
        "Raza ka balance" to "Parties[6]",
        "Ahmad ka number" to "Person:PHONE[8]",
        "Bashir ka number" to "Person:PHONE[8]",
        "Bashir Ahmad ka number" to "Person:PHONE[8]"
    ))

    @Test
    fun `person - a fact asked of nobody asks whose, and the Coordinator calls it a question back`() {
        val a = read("number batao")
        assertEquals(Ask.NeedName(Facet.PHONE), a)
        val v = verdict(a)
        assertEquals(Outcome.CLARIFY, v.outcome)
        assertEquals("whose", v.why)
    }

    // ------------------------------------------------------------------------------------------------ PRODUCT

    @Test
    fun `product - a word two products share is a choice of both, for price, stock, sold and suppliers`() = expectShapes(listOf(
        "DAP ki qeemat" to "Goods:PRICE:null[101, 102]",
        "DAP ki qeemat kya hai" to "Goods:PRICE:null[101, 102]",
        "DAP ka stock" to "Goods:STOCK:null[101, 102]",
        "DAP kitni bechi" to "Goods:SOLD:THIS_MONTH[101, 102]",
        "DAP kis se li" to "Goods:SUPPLIERS:null[101, 102]"
    ))

    @Test
    fun `product - the full name, or a product alone in its word, is that one product`() = expectShapes(listOf(
        "DAP Special ki qeemat" to "Goods:PRICE:null[102]",
        "DAP Fertiliser ka stock" to "Goods:STOCK:null[101]",
        "Urea ki qeemat" to "Goods:PRICE:null[100]",
        "Urea ka rate" to "Goods:PRICE:null[100]",
        "Urea ka stock" to "Goods:STOCK:null[100]",
        "Urea kitni bechi" to "Goods:SOLD:THIS_MONTH[100]",
        "Urea kis se li" to "Goods:SUPPLIERS:null[100]"
    ))

    @Test
    fun `product - a price asked of no product names no product and is refused as not understood`() {
        // Today: not understood (REFUSE), never a product guessed. A "which item?" question back (NeedGoods, CLARIFY which_item) would
        // be kinder; that is a proposal for the front door, not today's behaviour. If it changes to NeedGoods, update this pin.
        for (s in listOf("qeemat batao", "rate batao", "qeemat kya hai")) {
            val a = read(s)
            assertEquals("\"$s\"", Ask.Unknown, a)
            val v = verdict(a)
            assertEquals("\"$s\"", Outcome.REFUSE, v.outcome)
            assertEquals("\"$s\"", "not_understood", v.why)
        }
        // "stock batao" is the shop's low-stock list, not one product's stock: no product id is read.
        assertEquals(Ask.Status(Hudhud.StatusOf.LOW_STOCK), read("stock batao"))
    }

    // ------------------------------------------------------------------------------------------------ AMOUNT (and side)

    @Test
    fun `amount - a shared first name in an entry asks which man before any draft, never one picked`() {
        // BC-930 (the owner's decision of 12 Dec 2026; until 14 Dec this was ONE entry offering both): both men offered, nothing drafted
        // until one is tapped, and the Coordinator calls it a question back.
        expectShapes(listOf("Ali ko 500 diye" to "Which:Entry:500.0:gave[6, 7]"))
        val v = verdict(read("Ali ko 500 diye"))
        assertEquals(Outcome.CLARIFY, v.outcome)
        assertEquals("person", v.why)
        // No side said: the side is asked first (D44.1), each way still offering both men.
        val a = read("Ali 500")
        assertTrue("\"Ali 500\" asks the side: $a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.SIDE)
        assertEquals(listOf("Entry:500.0:gave[6, 7]", "Entry:500.0:got[6, 7]"), (a as Ask.DidYouMean).options.map { shape(it) })
    }

    @Test
    fun `amount - spoken figures, a day and two entries keep each amount, side and person`() {
        expectShapes(listOf(
            "Ali Raza ko 1500 diye" to "Entry:1500.0:gave[6]",
            "Ali Raza ko paanch sau diye" to "Entry:500.0:gave[6]",
            "Bashir se 500 liye" to "Entry:500.0:got[8]"
        ))
        val day = read("Ali Raza ko kal 500 diye") as Ask.Entry
        assertEquals("Entry:500.0:gave[6]", shape(day))
        assertEquals("the day said is kept: yesterday", 1, day.day?.daysBack)
        val two = read("Ali Raza ko 500 diye aur Bashir se 200 liye") as Ask.Entries
        assertEquals(listOf("Entry:500.0:gave[6]", "Entry:200.0:got[8]"), two.entries.map { shape(it) })
    }

    @Test
    fun `amount - money denied or still owed is the man's account, never an entry`() = expectShapes(listOf(
        "Ali Raza ne 500 nahi diye" to "Parties[6]",
        "Ali Raza se 500 lene hain" to "Parties[6]",
        "Ali Raza ke 500 ka kya bana" to "Parties[6]"
    ))

    @Test
    fun `amount - an amount asked after with nobody asks which way first`() {
        for (s in listOf("500 ka kya bana", "kitna qarz baqi hai")) {
            val a = read(s)
            assertEquals("\"$s\"",
                Ask.DidYouMean(listOf(Ask.Figure(VoiceQuestion.Kind.TO_GET), Ask.Figure(VoiceQuestion.Kind.TO_GIVE)), Hudhud.Unsure.SIDE), a)
            val v = verdict(a)
            assertEquals("\"$s\"", Outcome.CLARIFY, v.outcome)
            assertEquals("\"$s\"", "side", v.why)
        }
    }

    @Test
    fun `amount - an amount with a side but no name drafts on nobody, and a bare amount is not understood`() {
        expectShapes(listOf(
            "500 diye" to "Entry:500.0:gave[]",
            "500 mile" to "Entry:500.0:got[]"
        ))
        for (s in listOf("500", "500 rupay")) assertEquals("\"$s\"", Ask.Unknown, read(s))
    }

    @Test
    fun `amount - a name and an amount with no verb asks which way first (D44 point 1)`() {
        // Pinned until 2 Dec 2026 as "drafted as I gave" (the sense's label picked the side; Hudhud.kt askFor). The owner's D44.1
        // (docs/decisions-02dec2026.md): "Ali Raza 500" asks "diye ya liye?" first, never a side picked alone — a wrong side is a
        // D40 hard zero. Both ways are offered as taps on the same man and amount; nothing is written, no form opens until a tap.
        for ((s, ids) in listOf("Ali Raza 500" to listOf(6L), "Ali Raza 500 rupay" to listOf(6L), "Bashir 500" to listOf(8L),
            "500 Ali Raza" to listOf(6L))) {
            val a = read(s)
            assertTrue("\"$s\" asks the side: $a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.SIDE)
            a as Ask.DidYouMean
            assertEquals("\"$s\"", listOf("Entry:500.0:gave$ids", "Entry:500.0:got$ids"), a.options.map { shape(it) })
            val v = verdict(a)
            assertEquals("\"$s\"", Outcome.CLARIFY, v.outcome)
            assertEquals("\"$s\"", "side", v.why)
        }
        val gave = (read("Bashir 500") as Ask.DidYouMean).options.first() as Ask.Entry
        assertTrue("the offer carries the name words said", gave.nameWords == listOf("bashir"))
        // A side said in words stays a draft on its side (the control).
        expectShapes(listOf("Ali Raza ko 500 diye" to "Entry:500.0:gave[6]", "Ali Raza se 500 liye" to "Entry:500.0:got[6]"))
    }
}
