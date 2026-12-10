package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.AboutTopic
import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * BC-734 / BC-735 (the 4 Dec 2026 variants of the owner's sentences, Opus triage): the side of "dene walon" (the people who give the
 * shop), a loss said in Urdu script or Devanagari, a request to change an entry, and the owner's own wrong number. Through
 * Hudhud.understand; invented names.
 */
class HudhudVariantFixesTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Javed Gondal"))
    private fun read(s: String): Ask = Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())
    private fun plain(a: Ask): Ask = (a as? Ask.Guessed)?.ask ?: a

    @Test fun `those who are to give the shop are the receivable never the shops own payable`() {
        for (s in listOf("Mera udhaar dene walon ke naam batao", "Aaj paise dene walon ke naam batao", "Mujhe paise dene wale kaun hain"))
            assertEquals(s, Ask.Figure(VoiceQuestion.Kind.TO_GET), plain(read(s)))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.NOT_PAID), plain(read("Abhi tak na dene walon ke naam batao")))
    }

    @Test fun `a loss said in another script is the profit question`() {
        for (s in listOf("यार हमें आज कितना लॉस हुआ है", "یار ہمیں آج کتنا لاس ہوا ہے"))
            assertNotEquals(s, Ask.Figure(VoiceQuestion.Kind.TO_GIVE), plain(read(s)))
    }

    @Test fun `cancelling or moving an entry is told where and never opens an entry`() {
        for (s in listOf("Aaj ki 500 ki entry cancel kar do", "Is entry ko Ali Raza se Javed Gondal ke khate mein move kar do",
            "Bhaijaan meherbani karke aaj ki 500 rupay wali entry Ali Raza ke khate se move kar dein"))
            assertEquals(s, Ask.About(AboutTopic.ENTRY_CHANGE), plain(read(s)))
        for (s in listOf("Ali Raza ko 500 diye", "Ali Raza ki entry dikhao")) assertNotEquals(s, Ask.About(AboutTopic.ENTRY_CHANGE), plain(read(s)))
    }

    @Test fun `my own number written wrong is the shop phone`() {
        assertEquals(Ask.Shop(Hudhud.ShopFacet.PHONE), plain(read("mera personal number galat likha hai")))
    }

    /** BC-736: "who did I buy it from" is the product's suppliers, never its buyers (the side the money flows). */
    @Test fun `who I bought a product from is the suppliers side`() {
        val goods = listOf(Hudhud.Name(100, "Urea"))
for (s in listOf("Who did I buy Urea from this year", "Where did I order the most Urea from", "Who did I buy Urea from",
            "Jis se maine zyada Urea liya uska naam bata do")) {
            val a = plain(Hudhud.understand(s, names, emptyList(), null, goods, null, emptyList())).let { if (it is Ask.Now) plain(it.ask) else it }
            assertEquals(s, Hudhud.GoodsFacet.SUPPLIERS, (a as? Ask.Goods)?.facet)
        }
    }

    @Test fun `changing the quantity of an entry is told where`() {
        assertEquals(Ask.About(AboutTopic.ENTRY_CHANGE), plain(read("Kya aap Ali Raza wali entry mein 20 bag se kam karke 10 bag kar sakte hain")))
    }
}
