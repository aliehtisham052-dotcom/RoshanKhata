package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch b1 of 19 Dec 2026, one class per test: an out-of-scope question is refused, never a figure (BC-1450); a common word of one
 * language is never a name of another script (BC-1122 Bengali "soon", BC-1123 Arabic "any"); the goods' date running out is their
 * expiry (BC-1122); Farsi's "طلب" is the claim, not a purchase order (BC-1132); a thank-you said to him by name is the thanks
 * (BC-1125). Invented names and goods only.
 */
class HudhudScopeGuardsTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model (app/src/main/assets/hudhud/sense.bin) is needed" }) }

    // A book whose names are written in several scripts, as the held-out reader fills them.
    private val names = listOf(
        Hudhud.Name(1L, "Kamran Ali"), Hudhud.Name(2L, "علی رضا"), Hudhud.Name(3L, "علي رضا"), Hudhud.Name(4L, "अली रज़ा"),
        Hudhud.Name(5L, "আলী রাজা"), Hudhud.Name(6L, "Bashir Ahmad")
    )
    private val goods = listOf(Hudhud.Name(101L, "Urea"), Hudhud.Name(102L, "DAP"), Hudhud.Name(103L, "Sugar"), Hudhud.Name(104L, "ইউরিয়া"))

    private fun read(s: String, lang: String? = null): Ask = Hudhud.understand(s, names, emptyList(), lang, goods)

    private fun figure(a: Ask): Boolean = a is Ask.Figure || (a is Ask.Guessed && a.ask is Ask.Figure)

    @Test fun `BC-1450 - weather, recipes, news and other sports are out of scope, never a figure`() {
        for ((s, lang) in listOf(
            "kal barish hogi kya" to null, "کل بارش ہوگی کیا" to "ur", "will it rain tomorrow" to null, "কাল বৃষ্টি হবে" to "bn",
            "فردا باران میاد" to "fa", "هل ستمطر غدا" to "ar", "biryani ki recipe batao" to null, "aaj ki taza khabar kya hai" to null,
            "match kaun jeeta" to null, "aaj mausam kaisa hai" to null
        )) {
            val a = read(s, lang)
            assertEquals("$s -> $a", Ask.OffTopic(Hudhud.OffTopicWhy.GENERAL), a)
            assertFalse(s, figure(a))
        }
        // A word of the book's figures beside the weather keeps the book's question.
        assertTrue(figure(read("barish ki wajah se sale kam hui")))
    }

    @Test fun `BC-1123 - an Arabic little word is never a customer of another script`() {
        for (s in listOf("هل ارتد أي شيك هذا الشهر", "أي شيك رجع اليوم", "هل رجع أي زبون بضاعة اليوم")) {
            val a = read(s, "ar")
            val inner = (a as? Ask.Guessed)?.ask ?: (a as? Ask.Now)?.ask ?: a
            assertFalse("$s -> $a", inner is Ask.Parties)
            assertFalse("$s -> $a", inner is Ask.Record && inner.ids.isNotEmpty())
        }
        // The man himself, said by his name, is still found.
        assertTrue(read("كم رصيد علي رضا", "ar") is Ask.Parties)
    }

    @Test fun `BC-1122 - which goods expire soon, never a product met by the sound of a common word, never the low stock`() {
        for ((s, lang) in listOf(
            "কোন মালের মেয়াদ শিগগির শেষ হবে" to "bn", "শিগগির কোন জিনিসের মেয়াদ শেষ" to "bn", "शीघ्र किस माल की मियाद खत्म होगी" to "hi",
            "जल्दी किस सामान की तारीख खत्म होगी" to "hi", "تاریخ کدام جنس زود تمام می‌شود" to "fa"
        )) assertEquals("$s", Ask.Figure(VoiceQuestion.Kind.EXPIRING), read(s, lang))
        // The product said by its own name is still the product.
        assertTrue(read("ইউরিয়ার মেয়াদ কবে শেষ", "bn").let { it is Ask.Goods || (it is Ask.Guessed && it.ask is Ask.Goods) || it is Ask.Figure })
    }

    @Test fun `BC-1132 - Farsi's claim word asks who owes the most, never the purchase order`() {
        for (s in listOf("بیشترین طلب را از چه شخصی دارم", "طلب من از کی بیشتر است", "از چه کسی بیشترین طلب را دارم")) {
            assertEquals(s, Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST), read(s, "fa"))
        }
        assertFalse(read("طلب من از کی بیشتر است", "fa") is Ask.Paper)
    }

    @Test fun `BC-1125 - a thank-you to him by name or with dear is the thanks, a calling alone stays a calling`() {
        for ((s, lang) in listOf("ممنونم هدهد عزیز" to "fa", "مرسی هدهد جان" to "fa", "thanks dear hudhud" to null, "shukriya hudhud" to null,
            "ধন্যবাদ হুদহুদ" to "bn", "شكرا يا هدهد" to "ar", "terima kasih hudhud" to "in")) {
            assertEquals(s, Ask.Chat(Hudhud.Talk.THANKS), read(s, lang))
        }
        assertEquals(Ask.Chat(Hudhud.Talk.ADDRESS), read("هدهد عزیز", "fa"))
        assertEquals(Ask.Chat(Hudhud.Talk.ADDRESS), read("hudhud jaan"))
    }
}
