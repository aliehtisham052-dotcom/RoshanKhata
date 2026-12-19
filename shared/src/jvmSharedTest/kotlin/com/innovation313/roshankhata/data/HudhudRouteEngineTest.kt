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

    private val book = listOf("Javed", "Sultan", "Kashif", "Owais", "جاوید", "سلطان", "কাশেম").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("DAP", "Zinc", "Potash", "ڊي اي پي", "زنک", "پوتاش", "ডিএপি", "زنك").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }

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
}
