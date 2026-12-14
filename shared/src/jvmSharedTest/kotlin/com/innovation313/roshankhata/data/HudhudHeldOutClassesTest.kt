package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The classes behind the held-out set's misses (14 Dec 2026, BC-1101..BC-1111). Each class is held here by INVENTED sentences of
 * the same kind — never the held-out set's own (that would leak the exam) — over a small made-up book, with the sense the app
 * ships. Every class has the sentences it must now read and the neighbours it must leave alone.
 */
class HudhudHeldOutClassesTest {

    init { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel()) { "sense.bin not found" }) }

    private val names = listOf(Hudhud.Name(1, "Kamran"), Hudhud.Name(2, "Rafiq Dar"), Hudhud.Name(3, "Naveed Traders"))
    private val goods = listOf(Hudhud.Name(101, "Cement"), Hudhud.Name(102, "سیمنٹ"), Hudhud.Name(103, "सीमेंट"), Hudhud.Name(104, "Basmati"),
        Hudhud.Name(105, "Tata Salt"))

    private fun ask(s: String): Hudhud.Ask = Hudhud.understand(s, names, emptyList(), null, goods).let { (it as? Hudhud.Ask.Guessed)?.ask ?: it }
    private fun each(vararg s: String, check: (String, Hudhud.Ask) -> Unit) = s.forEach { check(it, ask(it)) }

    @Test fun `what he is for is his abilities and what the app is for is the app (BC-1101)`() {
        each("tum kis liye ho", "aap kis kaam ke hain", "تم کس لیے ہو", "तुम किस काम के हो", "আপনি কিসের জন্য", "so what are you best at",
            "yaar tum kis maqsad ke liye ho") { s, a -> assertEquals(s, Hudhud.Ask.Abilities, a) }
        each("ye app kis liye bani hai", "یہ ایپ کس مقصد کی ہے", "यह ऐप किस लिए है", "এই অ্যাপ কোন কাজে", "what is this app used for",
            "aplikasi ini untuk apa") { s, a -> assertEquals(s, Hudhud.Ask.About(Hudhud.AboutTopic.APP), a) }
        // Any other word leaves it to the readers: never his abilities or the app's page.
        each("ye paisa kis liye hai", "Kamran kis kaam ka hai", "Cement kis kaam aata hai") { s, a ->
            assertNotEquals(s, Hudhud.Ask.Abilities, a); assertNotEquals(s, Hudhud.Ask.About(Hudhud.AboutTopic.APP), a)
        }
        // "Good at", "best at" with no "what" are praise, never the question (review, 15 Dec 2026).
        each("you are good at this", "you are the best at this", "you are really good at it") { s, a -> assertNotEquals(s, Hudhud.Ask.Abilities, a) }
    }

    @Test fun `whether he can speak or is listening is asked of him (BC-1102)`() {
        each("could you talk", "are you hearing me", "tum baat karte ho", "آپ بول سکتے ہیں کیا", "तुम सुन रहे हो क्या", "আপনি কি শুনছেন",
            "هل تتكلم", "می‌توانی حرف بزنی", "توهان ٻڌو ٿا", "kamu denger gak", "bhai tum bolte ho kya", "سامعني يا هدهد") { s, a ->
            assertEquals(s, Hudhud.Ask.Chat(Hudhud.Talk.CAN_TALK), a)
        }
        // Praise, the volume, a customer's own talking and a complaint are not this.
        // The bare stem is the order, and "do" (Urdu's "give") asks nothing of him (review, 15 Dec 2026).
        each("kya baat hai", "speak louder", "Kamran baat karta hai", "meri baat nahi suni", "bol do", "abhi bol", "sun to") { s, a ->
            assertNotEquals(s, Hudhud.Ask.Chat(Hudhud.Talk.CAN_TALK), a)
        }
    }

    @Test fun `who built him is the maker, by the builder's own noun or verb (BC-1103)`() {
        each("tumhara banane wala kaun hai", "আপনার নির্মাতা কে", "siapa yang bikin aplikasi ini", "who built you",
            "is app ka banane wala kaun hai") { s, a -> assertEquals(s, Hudhud.Ask.About(Hudhud.AboutTopic.MAKER), a) }
        each("Kamran ka banane wala kaun hai", "Cement banane wala kaun hai") { s, a ->
            assertNotEquals(s, Hudhud.Ask.About(Hudhud.AboutTopic.MAKER), a)
        }
    }

    @Test fun `bye as each script writes it is a goodbye (BC-1104)`() {
        each("باي باي", "بای", "বাই", "بائے") { s, a -> assertEquals(s, Hudhud.Ask.Chat(Hudhud.Talk.BYE), a) }
        // "Ta-ta" is also Tata, a brand on the shelf: never the goodbye's word (review, 15 Dec 2026).
        each("tata", "টাটা") { s, a -> assertNotEquals(s, Hudhud.Ask.Chat(Hudhud.Talk.BYE), a) }
        assertTrue(ask("tata").let { it is Hudhud.Ask.Goods && it.ids == listOf(105L) })
        // A sentence that asks the book is never a goodbye.
        each("باي سعر Cement", "tata Kamran ka hisaab") { s, a -> assertNotEquals(s, Hudhud.Ask.Chat(Hudhud.Talk.BYE), a) }
    }

    @Test fun `an act asked politely or as a question is that act (BC-1105)`() {
        each("ur ke dikhao", "zara ur jao", "Hudhud ur kar dikha na") { s, a -> assertEquals(s, Hudhud.Ask.Act(Hudhud.Move.FLY), a) }
        each("একটু নাচবে", "مهرباني ڪري نچ", "tum nacho to") { s, a -> assertEquals(s, Hudhud.Ask.Act(Hudhud.Move.DANCE), a) }
        each("هل تستطيع ان تقفز", "can you jump", "zara koodo", "ممكن تقفز") { s, a -> assertEquals(s, Hudhud.Ask.Act(Hudhud.Move.JUMP), a) }
        each("tum kya kar sakte ho", "can you tell me Kamran's balance") { s, a -> assertTrue(s, a !is Hudhud.Ask.Act) }
    }

    @Test fun `a product said to be finished asks what is left of it (BC-1106)`() {
        each("Cement hai ya khatam", "Basmati khatam ho gayi kya", "سیمنٹ ختم ہو گیا کیا", "सीमेंट खत्म हो गया क्या", "is Cement finished") { s, a ->
            assertTrue("$s -> $a", a is Hudhud.Ask.Goods && a.facet == Hudhud.GoodsFacet.STOCK)
        }
        // A price beside the word keeps the price; "kam" ("less"), a figure of its own or an order is not "finished" (review, 15 Dec 2026).
        each("Cement ka rate kam hua kya", "Cement pe munafa kam hai", "Cement kam bik raha hai", "Cement ka discount kam karo", "Cement kam do",
            "Cement ka khata khatam karo", "Cement delete karo khatam") { s, a ->
            assertTrue("$s -> $a", !(a is Hudhud.Ask.Goods && a.facet == Hudhud.GoodsFacet.STOCK))
        }
        assertTrue(ask("Cement pe munafa kam hai").let { it !is Hudhud.Ask.Goods })
    }

    @Test fun `number of a thing of the book is a count, never a phone number (BC-1107)`() {
        assertEquals(Hudhud.Ask.Count(Hudhud.Thing.CUSTOMERS), ask("number of customers"))
        assertEquals(Hudhud.Ask.Count(Hudhud.Thing.SUPPLIERS), ask("total number of suppliers in my book"))
        assertEquals(Hudhud.Ask.Count(Hudhud.Thing.PRODUCTS), ask("what is the number of products we have"))
        each("number of Kamran", "phone number of Rafiq Dar") { s, a -> assertTrue("$s -> $a", a !is Hudhud.Ask.Count) }
    }

    @Test fun `asking his own name is never telling it (BC-1108)`() {
        each("اسم من چیه", "منهنجو نالو ٻڌاءِ", "ادا منهنجو نالو ته ٻڌايو", "আমার নাম বলো") { s, a -> assertTrue("$s -> $a", a !is Hudhud.Ask.CallMe) }
        assertEquals("Kashif", (ask("mera naam Kashif hai") as? Hudhud.Ask.CallMe)?.name)
    }

    @Test fun `a product's buyers by their own noun (BC-1109)`() {
        each("فهرست خریداران سیمنٹ", "Cement ke khareedaron ki list dikhao", "daftar pembeli Cement", "सीमेंट के खरीदार") { s, a ->
            assertTrue("$s -> $a", a is Hudhud.Ask.Goods && a.facet == Hudhud.GoodsFacet.BUYERS)
        }
    }

    @Test fun `a payment expected is the day they may pay, never money collected (BC-1110)`() {
        each("کدام مشتریان این هفته پرداخت می‌کنند", "فردا از چه کسی انتظار پرداخت داریم", "এই সপ্তাহে কোন গ্রাহক পেমেন্ট করতে পারে", "কাল কোন কাস্টমার পেমেন্ট করবে",
            "سڀاڻي ڪير رقم ڏيڻ وارو آهي") { s, a -> assertEquals(s, Hudhud.Ask.WhenPays(emptyList()), a) }
        each("این هفته کدام مشتریان پرداخت کردند") { s, a -> assertTrue("$s -> $a", a !is Hudhud.Ask.WhenPays) }
    }

    @Test fun `a payment still to come in Farsi's present or Bengali's will-pay is never money received (BC-1133)`() {
        each("Kamran 500 پرداخت می‌کند", "Kamran 500 پرداخت میکند", "Kamran 500 پرداخت می‌کنند", "Kamran 500 পেমেন্ট করবে",
            "Kamran 500 পরিশোধ করবে", "Kamran 500 পেমেন্ট করতে পারে", "کامران 500 ڏيڻ وارو آهي") { s, a ->
            assertTrue("$s -> $a", a !is Hudhud.Ask.Entry && a !is Hudhud.Ask.DidYouMean)
            assertEquals(s, Hudhud.Ask.WhenPays(listOf(1L)), a)
        }
        // The shop's own "I pay" in the same tense is no entry either (it drafted "I got 500", the wrong side too).
        each("من به Kamran 500 پرداخت می‌کنم", "من به Kamran 500 می‌دهم") { s, a -> assertTrue("$s -> $a", a !is Hudhud.Ask.Entry && a !is Hudhud.Ask.DidYouMean) }
        // Their past still drafts what was received, and the shop's own past what it gave.
        each("من به Kamran 500 دادم", "من به Kamran 500 پرداخت کردم", "Kamran 500 پرداخت کردیم") { s, a ->
            assertTrue("$s -> $a", a is Hudhud.Ask.Entry && a.isGiven && a.amount == 500.0)
        }
        each("Kamran 500 پرداخت کرد", "Kamran 500 পেমেন্ট করেছে", "Kamran 500 পরিশোধ করেছে", "Kamran 500 داد") { s, a ->
            assertTrue("$s -> $a", a is Hudhud.Ask.Entry && !a.isGiven && a.amount == 500.0)
        }
    }

    @Test fun `a payment as a habit is never an entry, and Indonesian's sum before bayar is his payment (BC-1136)`() {
        each("Kamran 500 deta hai", "Kamran roz 500 deta hai", "Kamran har mahine 500 deta hai", "Kamran 500 leta hai", "کامران 500 دیتا ہے",
            "कामरान 500 देता है", "Kamran usually pays 500", "Kamran pays 500", "Kamran 500 ada karta hai", "Kamran 500 diya karta tha",
            ) { s, a ->
            assertTrue("$s -> $a", a !is Hudhud.Ask.Entry && a !is Hudhud.Ask.DidYouMean)
        }
        // Indonesian's tenseless "bayar" said of him is his payment (the reviewed set's "Ali Raza bayar lima ratus"), the sum before the
        // verb included ("Kamran 500 bayar" was the shop paying); the shop's own "saya bayar" is the shop paying.
        each("Kamran 500 bayar", "Kamran bayar 500", "Kamran 500 ribu bayar") { s, a -> assertTrue("$s -> $a", a is Hudhud.Ask.Entry && !a.isGiven) }
        assertTrue(ask("saya bayar Kamran 500").let { it is Hudhud.Ask.Entry && it.isGiven })
        // The past and the done still draft, each on its side.
        each("Kamran ne 500 diye", "Kamran ne 500 de diye", "کامران نے 500 دیے", "कामरान ने 500 दिए", "Kamran paid 500", "Kamran sudah bayar 500",
            "Kamran udah bayar 500", "Kamran telah membayar 500", "kemarin Kamran bayar 500", "Kamran ne 500 diye, wo har mahine deta hai") { s, a ->
            assertTrue("$s -> $a", a is Hudhud.Ask.Entry && !a.isGiven && a.amount == 500.0)
        }
        each("Kamran ko 500 diya", "maine Kamran ko 500 diye", "I gave Kamran 500") { s, a ->
            assertTrue("$s -> $a", a is Hudhud.Ask.Entry && a.isGiven && a.amount == 500.0)
        }
    }

    @Test fun `a doerless figure after his habit of giving is his giving (BC-1137)`() {
        each("Kamran har mahine deta hai, aaj 500 diye", "Kamran roz deta hai, aaj 500 diye", "कामरान हर महीने देता है, आज 500 दिए",
            "کامران ہر مہینے دیتا ہے، آج 500 دیے", "Kamran usually pays, today 500 paid") { s, a ->
            assertTrue("$s -> $a", a is Hudhud.Ask.Entry && !a.isGiven && a.ids == listOf(1L) && a.amount == 500.0)
        }
        // Taking both ways is said of either: nothing drafted.
        each("Kamran har mahine leta hai, aaj 500 liye") { s, a -> assertTrue("$s -> $a", a !is Hudhud.Ask.Entry && a !is Hudhud.Ask.DidYouMean) }
        // The figure clause's own doer, mark or goods, or the habit the other way round, keep the clause's own side.
        each("maine aaj 500 diye", "Kamran ko aaj 500 diye", "Kamran har mahine deta hai, maine aaj 500 diye", "Kamran ko har mahine deta hoon, aaj 500 diye",
            "Kamran har mahine leta hai, aaj 500 diye", "Kamran har mahine deta hai, aaj 500 ka maal diya") { s, a ->
            assertTrue("$s -> $a", a is Hudhud.Ask.Entry && a.isGiven)
        }
        each("Kamran har mahine deta hai, aaj usne 500 diye", "Kamran har mahine deta hai, aaj 500 de gaya", "Kamran har mahine deta hai, aaj 500 liye") { s, a ->
            assertTrue("$s -> $a", a is Hudhud.Ask.Entry && !a.isGiven)
        }
    }

    @Test fun `hi, are you okay, tell me about yourself and well done in more of their ways (BC-1112)`() {
        each("হাই", "हाय हुदहुद", "هاي") { s, a -> assertEquals(s, Hudhud.Ask.Hello, a) }
        each("are you okay", "are you fine", "چطور هستی", "kamu sehat") { s, a ->
            assertEquals(s, Hudhud.Ask.Chat(Hudhud.Talk.HOW_ARE_YOU), a)
        }
        each("tell me about yourself", "zara apne bare mein batao", "اپنے بارے میں بتاؤ", "who am I speaking to", "so who am I talking to here", "main kis se baat kar raha hun") { s, a ->
            assertEquals(s, Hudhud.Ask.Chat(Hudhud.Talk.WHO_ARE_YOU), a)
        }
        each("عمل جيد", "عمل ممتاز") { s, a -> assertEquals(s, Hudhud.Ask.Chat(Hudhud.Talk.PRAISE), a) }
        // "ممتاز" alone is also Mumtaz, a name written the same in Urdu: a question about him is never praise (review, 15 Dec 2026).
        each("ممتاز کا بیلنس", "ممتاز کا حساب دکھاؤ", "ممتاز صاحب کا بیلنس") { s, a ->
            assertNotEquals(s, Hudhud.Ask.Chat(Hudhud.Talk.PRAISE), a)
        }
        // The reflexive with the owner as its subject is about the owner, never "who are you".
        // (The Urdu-script "میں اپنے بارے میں بتاتا ہوں" is read so by the learnt sense on main too: not this rule's.)
        each("main apne baare mein batata hoon") { s, a ->
            assertNotEquals(s, Hudhud.Ask.Chat(Hudhud.Talk.WHO_ARE_YOU), a)
        }
        // The owner's own name and a customer told about are not these. (A customer's health, "Kamran theek hai kya", was small talk
        // before this change and still is: a fault found here, not this class's.)
        each("mera naam kya hai", "who am I") { s, a -> assertEquals(s, Hudhud.Ask.About(Hudhud.AboutTopic.OWNER_NAME), a) }
        each("Kamran ke baare mein batao") { s, a -> assertTrue("$s -> $a", a !is Hudhud.Ask.Chat) }
    }

    @Test fun `the day's returns in the plural (BC-1111)`() {
        each("kal ki wapsiyan kitni hain", "is hafte ki wapsiyan dikhao", "कल की वापसियां दिखाओ", "اس ہفتے کی واپسیاں دکھاؤ") { s, a ->
            assertTrue("$s -> $a", a is Hudhud.Ask.Returns)
        }
    }
}
