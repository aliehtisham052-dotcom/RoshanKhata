package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.VoiceQuestion.Window
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** The three small sums read from a shopkeeper's words (22 Dec 2026, BC-2101), and what must never be read as one. Invented names. */
class HudhudSmallSumsTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf("Kamran Traders", "Saleem Raza").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Urea", "DAP").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }
    private fun read(said: String, lang: String = "ur-Latn") = Hudhud.understand(said, names, HudhudRealPages.forApp(lang), lang, goods, null)

    @Test fun `what the expenses went on`() {
        for ((said, w) in listOf("is mahine kharch kis cheez par zyada hua" to Window.THIS_MONTH, "kharcha kis par hua" to Window.THIS_MONTH,
            "pichle mahine sab se zyada kharcha kis cheez ka tha" to Window.LAST_MONTH,
            "خرچ کس چیز پر ہوا" to Window.THIS_MONTH, "इस महीने खर्च किस चीज़ पर हुआ" to Window.THIS_MONTH))
            assertEquals(said, Ask.Cashbook(w, spent = true), read(said))
        // A kind said is that kind's own sum (23 Dec 2026).
        assertEquals(Ask.Cashbook(Window.THIS_MONTH, spent = true, kind = "bijli"), read("bijli ka kharch kitna gaya"))
        assertEquals(Ask.Cashbook(Window.THIS_MONTH, spent = true), read("which expense was highest this month", "en"))
    }

    @Test fun `the average sale`() {
        fun want(w: Window) = Ask.Counter(Hudhud.CounterFacet.BIGGEST, w, average = true)
        assertEquals(want(Window.TODAY), read("aaj average bill kitna"))
        assertEquals(want(Window.THIS_MONTH), read("is mahine ausat bikri kitni"))
        assertEquals(want(Window.TODAY), read("average bill today", "en"))
        assertEquals(want(Window.TODAY), read("آج اوسط بل کتنا ہے"))
    }

    @Test fun `one product's margin, never the whole shop's profit`() {
        val want = Ask.Goods(listOf(100L), Hudhud.GoodsFacet.COST, margin = true)
        for (said in listOf("Urea ka margin kya hai", "Urea par kitna munafa hota hai", "Urea mein kitna bachta hai", "Urea par margin kitna hai")) assertEquals(said, want, read(said))
        assertEquals(want, read("what is the margin on Urea", "en"))
    }

    @Test fun `none of the three is read from another question`() {
        for (said in listOf("is mahine munafa kitna hua", "kharch kyun barha", "aaj ka kharcha 500 chai", "bijli ka bill 3000 diya", "Kamran Traders ka baqaya", "Kamran Traders ko 500 diye",
            "aaj kitne bill bane", "aaj ka sab se bada bill", "Urea ka rate", "Urea ka stock", "Urea ki lagat kya hai", "Urea par munafa kam hai", "is mahine Urea par kitna munafa hua", "Urea bik kar kitna munafa hua",
            "average cost kya hai", "average collection period kya hai", "staff ka kharcha kitna hai", "kis ko sab se zyada dena hai", "sab se zyada kis se lena hai")) {
            val got = read(said)
            assertFalse("$said -> $got", (got as? Ask.Goods)?.margin == true || (got as? Ask.Cashbook)?.spent == true || (got as? Ask.Counter)?.average == true)
        }
    }

    @Test fun `a follow-up over other days keeps the question`() {
        val first = read("is mahine kharch kis cheez par zyada hua")
        val next = Hudhud.understand("aur pichle mahine?", names, HudhudRealPages.forApp("ur-Latn"), "ur-Latn", goods, first)
        assertEquals(Ask.Cashbook(Window.LAST_MONTH, spent = true), next)
    }
}
