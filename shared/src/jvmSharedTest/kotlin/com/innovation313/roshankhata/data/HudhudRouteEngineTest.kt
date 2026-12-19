package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-1349's route-engine batch (19 Dec 2026, docs/bc-1349-route-engine-analysis-19dec2026.md): rows the shipped sense reads right where the
 * RULES alone read a different money figure. Every sentence is read by the rules alone and under the shipped sense and must hold both ways
 * (lesson 163), with a control that keeps its old reading. Invented sentences, names and goods only; never the owner's own sentences.
 */
class HudhudRouteEngineTest {

    private val shipped = requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model is needed" }

    private val book = listOf("Javed", "Sultan", "Kashif", "Owais", "جاوید", "سلطان", "কাশেম", "Kamran Traders", "Naeem Khan", "Ali").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("DAP", "Zinc", "Potash", "ڊي اي پي", "زنک", "پوتاش", "ডিএপি", "زنك", "Paracetamol", "ইউরিয়া").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }

    private fun unwrap(a: Ask): Ask = when (a) {
        is Ask.Guessed -> unwrap(a.ask)
        is Ask.Now -> unwrap(a.ask)
        else -> a
    }

    private fun read(lang: String?, s: String): Ask =
        unwrap(Hudhud.understand(s, book, HudhudRealPages.forApp(lang ?: "ur-Latn"), lang, goods, null, emptyList()))

    private fun bothWays(check: (String) -> Unit) {
        try {
            HudhudSense.use(null); check("rules only")
            HudhudSense.use(shipped); check("shipped sense")
        } finally {
            HudhudSense.use(shipped)
        }
    }

    private fun holds(cases: List<Triple<String?, String, (Ask) -> Boolean>>) = bothWays { how ->
        for ((lang, s, ok) in cases) { val a = read(lang, s); assertTrue("$how: '$s' read as $a", ok(a)) }
    }

    private fun goodsFacet(f: Hudhud.GoodsFacet): (Ask) -> Boolean = { it is Ask.Goods && it.facet == f }
    private fun person(f: Hudhud.Facet): (Ask) -> Boolean = { it is Ask.Person && it.facet == f }

    // ------------------------------------------------------------------------------------------------ E4: a product's fact, not its price

    @Test fun `E4 who supplies a product and what is left of it, in Bengali, Indonesian, Arabic and Sindhi`() = holds(listOf(
        Triple("bn", "ডিএপি কে সাপ্লাই দেয়", goodsFacet(Hudhud.GoodsFacet.SUPPLIERS)),
        Triple("id", "perusahaan mana yang kasih Zinc harga paling murah", goodsFacet(Hudhud.GoodsFacet.SUPPLIERS)),
        Triple("ar", "زنك فاضل منه كام", goodsFacet(Hudhud.GoodsFacet.STOCK)),
        Triple("sd", "گودام ۾ پوتاش ڪيترو پيو آهي", goodsFacet(Hudhud.GoodsFacet.STOCK)),
        // Controls: the rate stays the price in every language.
        Triple("bn", "ডিএপি এর দাম কত", goodsFacet(Hudhud.GoodsFacet.PRICE)),
        Triple("id", "berapa harga Zinc", goodsFacet(Hudhud.GoodsFacet.PRICE)),
        Triple("ar", "كم سعر زنك", goodsFacet(Hudhud.GoodsFacet.PRICE)),
        Triple("ur-Latn", "Potash ka rate kya hai", goodsFacet(Hudhud.GoodsFacet.PRICE))
    ))

    // ------------------------------------------------------------------------------------------------ E2: a named man's fact in Farsi

    @Test fun `E2 a man's number, limit and village said in Farsi are his facts, not his balance`() = holds(listOf(
        Triple("fa", "شماره جاوید چنده", person(Hudhud.Facet.PHONE)),
        Triple("fa", "لیمیت سلطان چقدره", person(Hudhud.Facet.LIMIT)),
        Triple("fa", "جاوید از کدام روستاست", person(Hudhud.Facet.DETAILS)),
        Triple("fa", "تا چقدر میتونم به سلطان نسیه بدم") { a -> a is Ask.Limit && a.of == Hudhud.LimitAsk.ROOM },
        // Control: his balance stays his balance.
        Triple("fa", "جاوید چقدر بدهکاره") { a -> a is Ask.Parties }
    ))

    // ------------------------------------------------------------------------------------------------ E8: three single shapes

    @Test fun `E8 the biggest debtor in Farsi, the staff's salary day`() = holds(listOf(
        Triple("fa", "بزرگترین بدهکار مغازه کیست") { a -> a == Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST) },
        Triple("ur-Latn", "mulazimon ki salary kab deni hai") { a -> a == Ask.Status(Hudhud.StatusOf.STAFF) },
        // Control: what the shop owes in all stays its payables.
        Triple("ur-Latn", "mujhe kitne paise dene hain") { a -> a == Ask.Figure(VoiceQuestion.Kind.TO_GIVE) }
    ))

    // ------------------------------------------------------------------------------------------------ E3 + E7: plain words, orders, worries

    private fun page(key: String): (Ask) -> Boolean = { it == Ask.Help(key) }
    private val noMoney: (Ask) -> Boolean = { it !is Ask.Parties && it !is Ask.Goods && it !is Ask.Figure && it !is Ask.Person }

    @Test fun `E3 a short plain word names nobody and nothing by sound when the rules read alone`() = holds(listOf(
        Triple("ur-Latn", "visiting card par dukan ka logo lagao", page("screen_card")),
        Triple("ur-Latn", "invoice par apni muhar lagao", page("intro_documents")),
        Triple("ur-Latn", "agle mahine paise kam padenge kya", page("screen_cashflow")),
        Triple("ur-Latn", "kharif ki fasal ka udhaar kis kis par hai", page("screen_seasons")),
        Triple("id", "kabar baik kan", noMoney),
        Triple("bn", "স্ক্রিনে একটু উড়ে দেখাও", noMoney),
        // Farsi praise met "Ali" (any script) by its letters, under the shipped sense too ("great, thanks" was Ali's balance).
        Triple("fa", "خیلی عالی کار میکنی", noMoney),
        Triple("fa", "عالی بود ممنون", noMoney),
        Triple("fa", "علی چقدر بدهکاره", { a -> a is Ask.Parties && a.ids == listOf(10L) }),
        // Controls: a name or a product said in full is still that name or product.
        Triple("ur-Latn", "Kamran Traders ka hisaab", { a -> a is Ask.Parties && a.ids == listOf(8L) }),
        Triple("ur-Latn", "Paracetamol ka rate", goodsFacet(Hudhud.GoodsFacet.PRICE))
    ))

    @Test fun `E7 what is left to do is the day's summary, the to-get keeps its own words`() = holds(listOf(
        Triple("ur-Latn", "aaj kya kya karna baqi hai bhai", { a -> a == Ask.Today }),
        Triple("ur-Latn", "logon se kitne paise lene baqi hain", { a -> a == Ask.Figure(VoiceQuestion.Kind.TO_GET) })
    ))

    // ------------------------------------------------------------------------------------------------ E6: goods returned, cash in and out

    @Test fun `E6 goods given back and cash in and out in Bengali and Farsi`() = holds(listOf(
        Triple("bn", "কাল কোনো কাস্টমার মাল ফেরত দিয়েছে", { a -> a is Ask.Returns }),
        Triple("bn", "এই সপ্তাহে কত মাল ফেরত এলো", { a -> a is Ask.Returns }),
        Triple("bn", "আজ ক্যাশে কত টাকা এলো আর গেল", { a -> a is Ask.Cashbook }),
        Triple("fa", "دیروز ورودی و خروجی نقد چقدر بود", { a -> a is Ask.Cashbook }),
        // Control: money given back by a named man is his payment.
        Triple("bn", "কাশেম 500 টাকা ফেরত দিয়েছে", { a -> a is Ask.Entry && !a.isGiven && a.amount == 500.0 && a.ids == listOf(7L) })
    ))

    // ------------------------------------------------------------------------------------------------ E5: a span's count, the money that came

    @Test fun `E5 the counter's tickets over a span, what was collected, whether anything sold`() = holds(listOf(
        Triple("en", "how many counter tickets this month", { a -> a is Ask.Count && a.thing == Hudhud.Thing.TICKETS }),
        Triple("bn", "আজ কাউন্টারে টিকিট কয়টা হলো", { a -> a is Ask.Count && a.thing == Hudhud.Thing.TICKETS }),
        Triple("en", "how much did we collect yesterday", { a -> a is Ask.Collected }),
        Triple("bn", "গতকাল কিছু বিক্রি হলো কি না", { a -> a is Ask.Activity }),
        // Controls: the day's sales and the to-get keep their figures.
        Triple("ur-Latn", "aaj ki sale kitni hui", { a -> a == Ask.Figure(VoiceQuestion.Kind.SALES_TODAY) }),
        Triple("ur-Latn", "aaj kuch bika bhi ya nahi", { a -> a == Ask.Figure(VoiceQuestion.Kind.SALES_TODAY) }),
        Triple("en", "how much is still to collect from customers", { a -> a == Ask.Figure(VoiceQuestion.Kind.TO_GET) })
    ))
}
