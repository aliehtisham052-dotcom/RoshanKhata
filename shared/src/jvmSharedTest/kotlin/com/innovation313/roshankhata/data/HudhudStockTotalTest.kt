package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * BC-737 (the 4 Dec 2026 variants, Opus triage, critical): "Humare paas ka total stock batao" was read as the money the shop has to
 * give. The whole shelf is the in-stock count; one product, running short and the stock's money value are other questions.
 */
class HudhudStockTotalTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(Hudhud.Name(1, "Ali Raza"))
    private val goods = listOf(Hudhud.Name(100, "Urea"))
    private fun read(s: String): Ask {
        val a = Hudhud.understand(s, names, emptyList(), null, goods, null, emptyList())
        val b = (a as? Ask.Guessed)?.ask ?: a
        return (b as? Ask.Now)?.ask ?: b
    }

    @Test fun `the whole shelf is the in stock count and never a money figure`() {
        for (s in listOf("Humare paas ka total stock batao", "Total stock kitna hai", "Humare paas kitna maal hai", "Kul stock batao",
            "हमारे पास का टोटल स्टॉक बताओ", "ہمارے پاس کتنا مال ہے", "How much stock do we have"))
            assertEquals(s, Ask.Count(Hudhud.Thing.PRODUCTS, null), read(s))
    }

    @Test fun `one product or running short or the stock value is another question`() {
        assertNotEquals(Ask.Count(Hudhud.Thing.PRODUCTS, null), read("Urea ka stock kitna hai"))
        assertEquals(Ask.Status(Hudhud.StatusOf.LOW_STOCK), read("Kaun sa stock kam ho raha hai"))
        assertNotEquals(Ask.Count(Hudhud.Thing.PRODUCTS, null), read("Total stock ki value kitni hai"))
        assertNotEquals(Ask.Count(Hudhud.Thing.PRODUCTS, null), read("Ali Raza ko 500 ka maal diya"))
    }
}

