package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The owner's rulings of 20 Dec 2026 (D100, D101, D102), one question at a time, each with an invented example:
 * - D100: a loan or interest asked about as a CHOICE ("bank se 5 lakh loan lun to kya sahi hai") is refused plainly ([KnowLimit.LOAN]);
 *   a loan that is the book's (given, taken, "how much is left", a named man's) is never refused.
 * - D101: "aaj gala kitna hua" is the drawer's cash with the day's sales beside it; "gala mein kitna hai" is the drawer alone.
 * - D102: a bare "sale batao" is today's sales and this month's together; a span the sentence names keeps its own.
 * Invented names and figures only.
 */
class HudhudOwnerRulingsTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf("Ali Raza", "Bashir Ahmad", "Tariq Butt", "Naeem Khan", "Saleem Bhai", "Kamran Traders")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Urea", "DAP", "Sugar", "Paracetamol", "Atta", "Ghee").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }
    private val pages by lazy { HudhudRealPages.topics(listOf("values-b+ur+Latn", "values", "values-ur")) }
    private fun read(said: String) = Hudhud.understand(said, names, pages, null, goods, null)

    @Test fun `a loan asked about as a choice is refused`() {
        for (s in listOf("bank se 5 lakh loan lun to kya sahi hai", "loan lena chahiye kya", "dukan ke liye loan kahan se milega",
            "mujhe bank se qarz chahiye", "should I take a bank loan", "kya bank ka sood wala loan lena theek hai")) {
            val l = HudhudKnowledge.limitOf(s)
            assert(l == KnowLimit.LOAN || l == KnowLimit.RULING) { "'$s' read $l" }
        }
        assertEquals(KnowLimit.LOAN, HudhudKnowledge.limitOf("bank se 5 lakh loan lun to kya sahi hai"))
        assertEquals(Hudhud.Ask.Knowledge(KnowKind.UNSUPPORTED, limit = KnowLimit.LOAN), read("bank se 5 lakh loan lun to kya sahi hai"))
    }

    @Test fun `a loan that is the books own is never refused`() {
        val ali = { w: String -> w == "ali" }
        assertNull(HudhudKnowledge.limitOf("Ali ko 500 loan diya", isPerson = ali))
        assertNull(HudhudKnowledge.limitOf("Ali ka loan wapas aa gaya", isPerson = ali))
        assertNull(HudhudKnowledge.limitOf("kitna loan baqi hai"))
        assertNull(HudhudKnowledge.limitOf("how much loan is left"))
        assertNull(HudhudKnowledge.limitOf("loan ki qist ada kar di"))
        assertNull(HudhudKnowledge.limitOf("udhaar lena theek hai"))
        assertNull(HudhudKnowledge.limitOf("qarz baqi kitna hai"))
    }

    @Test fun `the till said in the past of the day is the drawer with the sales beside it`() {
        assertEquals(Hudhud.Ask.Both(Hudhud.Ask.Drawer, Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)), read("aaj gala kitna hua"))
        assertEquals(Hudhud.Ask.Drawer, read("gale mein kitna hai"))
        assertEquals(Hudhud.Ask.Drawer, read("aaj galla kitna hai"))
    }

    @Test fun `a bare sale batao is today and this month together, a named span keeps its own`() {
        val both = Hudhud.Ask.Both(Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_MONTH))
        assertEquals(both, read("sale batao"))
        assertEquals(Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), read("aaj ki sale batao"))
        assertEquals(Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_MONTH), read("is mahine ki sale batao"))
    }
}
