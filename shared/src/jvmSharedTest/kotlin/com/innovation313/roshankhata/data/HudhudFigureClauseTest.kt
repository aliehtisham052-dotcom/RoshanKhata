package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * BC-897 and BC-902 (10 Dec 2026, an independent review of BC-895): the many-figures rule cut each figure's words "up to the next figure",
 * so the words that belong to the NEXT figure were read as the first one's — "Kamran paid 3000, balance 2000" drafted 2000 (the balance)
 * and "…remaining 2000" a second receipt; "Kamran ne 8000 ke bill mein 3000 diye" two receipts (Rs 11,000); "Kamran ne 3000 diye, baqi
 * 2000" nothing at all. Now each figure has its own clause (cut at a mark, a joining word, a balance word, "ab", a condition or a new
 * doer); a balance word marks the figure AFTER it, a "was/left" verb the figure BEFORE it; a bill's, account's or goods' sum with no verb
 * is a reference; several entries only when each figure has its own verb (or "aur" between); figures are compared by place. BC-902: a
 * price of each said with "wali" beside a count ("4500 rupay wali 2 bori") is a rate, never the amount. Shapes: G got, V gave, R a rate
 * with no amount, P his account with nothing drafted. Invented names and amounts.
 */
class HudhudFigureClauseTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Bilal", "Usman", "Tariq Butt").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private fun shape(a: Ask): String = when (a) {
        is Ask.Guessed -> shape(a.ask)
        is Ask.Entry -> (if (a.rate && a.amount == 0.0) "R" else (if (a.isGiven) "V" else "G") + a.amount.toLong()) + "@" + a.ids.joinToString(",")
        is Ask.Entries -> a.entries.joinToString("+") { shape(it) }
        is Ask.Parties -> "P" + a.ids.joinToString(",")
        else -> a.javaClass.simpleName
    }

    private fun check(cases: Map<String, String>) {
        for ((s, want) in cases) assertEquals(s, want, shape(read(s)))
    }

    @Test fun `a balance said after the payment marks the figure after it`() = check(mapOf(
        "Kamran paid 3000, balance 2000" to "G3000@1", "Received 3000 from Kamran, balance 2000" to "G3000@1",
        "کامران 3000 دے گیا، باقی 2000" to "G3000@1", "Kamran paid 3000, remaining 2000" to "G3000@1",
        "Kamran ne 3000 diye, baqi 2000" to "G3000@1", "Kamran se 3000 mile, baqi 2000" to "G3000@1",
        "कामरान 3000 दे गया, बाकी 2000" to "G3000@1", "কামরান 3000 টাকা দিল, বাকি 2000" to "G3000@1",
        "Kamran ko 3000 diye, total 8000" to "V3000@1", "Kamran ko 2000 ka maal diya, kul 8000 ho gaye" to "V2000@1",
        "Kamran ne 2000 diye ab 5000 bache" to "G2000@1", "कामरान ने 2000 दिए अब 5000 बचे" to "G2000@1",
        "Kamran ne 2000 diye uske 5000 reh gaye" to "G2000@1", "Bilal paid 1500, left 500" to "G1500@2",
        "بلال نے 1500 دیے، بقایا 500" to "G1500@2", "Bilal ne 1500 diye, bakaya 4000" to "G1500@2",
        "বিলাল 1500 টাকা দিয়েছে, বাকি 4000" to "G1500@2", "Got 3000 from Kamran, 2000 left" to "G3000@1",
        "Kamran ne 2000 diye, ab 6000 rehte hain" to "G2000@1", "कामरान ने 2000 दिए, कुल 8000 थे" to "G2000@1",
        "Kamran ne 2000 diye, pehle 7000 the ab 5000 reh gaye" to "G2000@1", "Kamran ne 5000 mein se 2000 diye" to "G2000@1",
        // With no comma, the balance word itself starts the next figure's clause.
        "Kamran ne 3000 diye baqi 2000" to "G3000@1", "बिलाल ने 1500 दिए बाकी 4000" to "G1500@2", "Bilal paid 1500 balance 500" to "G1500@2"
    ))

    @Test fun `a balance said before the payment is no amount`() = check(mapOf(
        "Kamran ka purana 14000 tha, aaj 2500 ka saman udhaar le gaya" to "V2500@1", "Kamran ka 10000 total hai, 4000 jama karaye" to "G4000@1",
        "Bilal ka balance 9000 hai, aaj usne 3000 diye" to "G3000@2", "بلال کا 9000 باقی تھا، اس نے 3000 دیے" to "G3000@2",
        "कामरान का 9000 बाकी था, उसने 3000 दिए" to "G3000@1", "Kamran's balance was 9000, he paid 3000" to "G3000@1"
    ))

    @Test fun `with a figure set aside, a way no doer or case word says drafts nothing`() = check(mapOf(
        "Kamran ka 10000 baqi tha, 4000 diye" to "P1", "Kamran kal 500 dega, aaj 300 diye" to "P1", "Kamran 9000 4000" to "P1"
    ))

    @Test fun `a bill or account sum the payment is set against is no second receipt`() = check(mapOf(
        "Kamran ne 8000 ke bill mein 3000 diye" to "G3000@1", "Kamran ne 8000 ke bill ke 3000 diye" to "G3000@1",
        "Kamran ne 5000 ke hisaab mein 2000 jama karaye" to "G2000@1", "कामरान ने 8000 के बिल में 3000 दिए" to "G3000@1",
        "کامران نے 8000 کے بل میں 3000 دیے" to "G3000@1", "Kamran paid 3000 against the 8000 bill" to "G3000@1",
        "Kamran ne 6000 ke maal ke 2000 diye" to "G2000@1"
    ))

    @Test fun `several entries only when each figure has its own verb`() = check(mapOf(
        "Kamran ko 500 aur 500 diye" to "V500@1+V500@1", "Kamran ne 500 ka maal liya aur 500 naqad diye" to "V500@1+G500@1",
        "Kamran ne 8000 ka maal liya 3000 diye" to "V8000@1+G3000@1", "Kamran 7000 ka maal le gaya 2000 de gaya" to "P1",
        "Kamran 500 300 diye" to "P1",
        // A figure with no verb of its own after a comma never takes the way said before the first figure.
        "Kamran ko diye 800, phir 300" to "P1", "Gave Kamran 800, then 300" to "P1", "diye Kamran ko 800, 300 bhi" to "P1"
    ))

    @Test fun `figures are compared by place, not by value`() = check(mapOf(
        "Kamran ne 500 diye, baqi 500" to "G500@1", "Kamran ne 500 diye, 500 wapas liye" to "G500@1+V500@1",
        "Kamran ko 500 diye, phir 500 aur diye" to "V500@1+V500@1", "कामरान को 650 दिए, फिर उसने 650 लौटाए" to "V650@1+G650@1",
        // The same value as a balance and as a payment: the balance set aside by its place, and no doer said, so nothing drafted.
        "Kamran ka 500 baqi tha, 500 diye" to "P1", "Kamran ka 700 total hai, 700 de diye" to "P1"
    ))

    @Test fun `a figure whose own clause is a promise, a denial or a condition is no entry`() = check(mapOf(
        "Kamran ne 500 diye aur 300 nahi diye" to "G500@1", "Kamran ne 500 diye, agar 300 aur diye to likhna" to "G500@1",
        "कामरान ने 500 दिए और 300 नहीं दिए" to "G500@1", "کامران نے 500 دیے اور 300 نہیں دیے" to "G500@1"
    ))

    @Test fun `a price of each said with wali beside a count is a rate, not the amount`() = check(mapOf(
        "Kamran ko 4500 rupay wali 2 bori di" to "R@1", "कामरान को 2 बोरी 4500 वाली दी" to "R@1", "Kamran ko 2 bag 1200 wale diye" to "R@1",
        "کامران کو 2 بوری 4500 والی دی" to "R@1",
        // No count said: the one bag's price is the amount (BC-825).
        "Kamran ko 4500 wali bori di" to "V4500@1"
    ))
}
