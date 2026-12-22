package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** A price worked from the sentence's own figures (22 Dec 2026, BC-2102; F132 to F134). Invented figures. */
class HudhudPriceAskTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(Hudhud.Name(1L, "Kamran Traders"))
    private val goods = listOf(Hudhud.Name(100L, "Urea"))
    private fun read(said: String, lang: String = "ur-Latn") = Hudhud.understand(said, names, HudhudRealPages.forApp(lang), lang, goods, null)

    @Test fun `the three rules by hand`() {
        assertEquals(1000.0, PriceMath.priceForMargin(800.0, 20.0)!!, 1e-9)
        assertEquals(1000.0, PriceMath.priceForMarkup(800.0, 25.0)!!, 1e-9)
        assertEquals(900.0, PriceMath.afterDiscount(1000.0, 10.0)!!, 1e-9)
        assertEquals(800.0, PriceMath.priceForMargin(800.0, 0.0)!!, 1e-9)
        assertEquals(0.0, PriceMath.afterDiscount(1000.0, 100.0)!!, 1e-9)
        for (bad in listOf(100.0, 120.0, -1.0, Double.NaN)) assertNull("$bad", PriceMath.priceForMargin(800.0, bad))
        assertNull(PriceMath.priceForMargin(0.0, 20.0)); assertNull(PriceMath.priceForMarkup(0.0, 20.0)); assertNull(PriceMath.priceForMarkup(800.0, -5.0))
        assertNull(PriceMath.afterDiscount(1000.0, 101.0)); assertNull(PriceMath.afterDiscount(-1.0, 10.0))
        // The price a margin gives has that margin again, over many figures.
        for (cost in listOf(1.0, 33.33, 799.99, 125_000.0)) for (m in listOf(1.0, 12.5, 33.0, 60.0, 99.0)) {
            assertEquals(m, PriceMath.marginPercent(cost, PriceMath.priceForMargin(cost, m)!!)!!, 1e-6)
        }
    }

    @Test fun `a price from a cost and a wanted margin or markup`() {
        val want = Ask.Knowledge(KnowKind.CALCULATED, atom = "K216", cost = 800.0, percent = 20.0, price = KnowPrice.FROM_MARGIN)
        for (said in listOf("lagat 800 hai 20 feesad margin par qeemat kya rakhun", "cost 800 margin 20 percent price kya rakhun", "800 ki cheez 20% margin rakh kar kitne mein bechun",
            "لاگت 800 مارجن 20 فیصد قیمت کیا رکھوں", "लागत 800 मार्जिन 20 प्रतिशत कीमत क्या रखूं")) assertEquals(said, want, read(said))
        assertEquals(want, read("cost 800 with 20 percent margin what should the price be", "en"))
        assertEquals(Ask.Knowledge(KnowKind.CALCULATED, atom = "K202", cost = 800.0, percent = 25.0, price = KnowPrice.FROM_MARKUP), read("cost 800 markup 25 percent qeemat kya hogi"))
    }

    @Test fun `a percent of profit fits two rules and is asked back`() {
        val got = read("lagat 800 hai 20 feesad munafa rakh kar kitne mein bechun") as Ask.Knowledge
        assertEquals(KnowKind.NEEDS_CLARIFICATION, got.kind)
        assertEquals(KnowPrice.WHICH, got.price)
    }

    @Test fun `the margin left after a discount`() {
        val want = Ask.Knowledge(KnowKind.CALCULATED, atom = "K206", cost = 800.0, sale = 1000.0, percent = 10.0, price = KnowPrice.AFTER_DISCOUNT)
        for (said in listOf("cost 800 sale 1000 discount 10 percent margin kitna rahega", "800 ki cheez 1000 mein bechi 10% discount margin kitna", "10 percent discount ke baad margin kitna bachega cost 800 sale 1000"))
            assertEquals(said, want, read(said))
    }

    @Test fun `what is not said is not worked`() {
        // No role, no percent, two percents, a name of the book, a price already given: none of these is a price question.
        for (said in listOf("800 margin 20 percent", "cost 800 margin 20 price kya rakhun", "cost 800 margin 20 percent discount 5 percent price kya rakhun",
            "Urea ki lagat 800 margin 20 percent qeemat kya rakhun", "Kamran Traders ko 800 ka discount 10 percent", "aaj kitna discount diya")) {
            assertNull(said, (read(said) as? Ask.Knowledge)?.price)
        }
        // The worked margin of two prices stays as it was, and an entry with a percent in it is no price question.
        assertEquals(Ask.Knowledge(KnowKind.CALCULATED, atom = "K201", cost = 800.0, sale = 1000.0, asked = KnowMeasure.MARGIN), read("800 ki cheez 1000 mein bechi margin kitna"))
        assertFalse(read("Kamran Traders ko 500 diye") is Ask.Knowledge)
        assertEquals(KnowLimit.TAX_RATE, (read("sales tax 18 percent hai kya") as? Ask.Knowledge)?.limit ?: KnowLimit.TAX_RATE)
    }

    @Test fun `an ask without a percent writes itself as before`() {
        assertEquals("Knowledge(kind=CALCULATED, atom=K201, limit=null, cost=800.0, sale=1000.0, asked=MARGIN)",
            Ask.Knowledge(KnowKind.CALCULATED, atom = "K201", cost = 800.0, sale = 1000.0, asked = KnowMeasure.MARGIN).toString())
    }
}
