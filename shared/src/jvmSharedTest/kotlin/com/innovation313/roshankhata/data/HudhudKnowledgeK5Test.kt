package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 60 K5 knowledge cards (16 Dec 2026, D15-22): each is in the table the app ships, is ACTIVE with the AI's checked-sources review
 * (never a person's, so the card says "general guidance"), is asked for by its own name in English, Urdu and Hindi, and the tax cards
 * carry the "tax" flag. K611 is a DRAFT until FBR's current notice is re-checked: it answers nothing. The 10 SCHOLAR cards and
 * K505/K506 are not in the table. Names and figures are invented.
 */
class HudhudKnowledgeK5Test {
    private class K5Q(val id: String, val en: String, val ur: String, val hi: String)

    private val questions = listOf(
        K5Q("K105", "assets and liabilities kya hai", "اثاثے اور واجبات کیا ہے", "संपत्ति और देनदारी क्या है"),
        K5Q("K106", "owner's equity kya hai", "مالک کا حصہ کیا ہے", "मालिक की इक्विटी क्या है"),
        K5Q("K107", "capital and drawings kya hai", "کیپٹل اور ڈرائنگز کیا ہے", "कैपिटल और ड्रॉइंग्स क्या है"),
        K5Q("K108", "cash basis and accrual basis kya hai", "کیش بنیاد اور ایکروئل بنیاد کیا ہے", "कैश बेसिस और एक्रुअल बेसिस क्या है"),
        K5Q("K109", "depreciation kya hai", "ڈیپریسی ایشن کیا ہے", "डेप्रिसिएशन क्या है"),
        K5Q("K110", "bank reconciliation kya hai", "بینک ریکنسلی ایشن کیا ہے", "बैंक रीकंसिलिएशन क्या है"),
        K5Q("K111", "supporting papers kya hai", "سپورٹنگ ڈاکومنٹس کیا ہے", "सपोर्टिंग डॉक्यूमेंट क्या है"),
        K5Q("K112", "revenue and profit kya hai", "ریونیو اور منافع کیا ہے", "रेवेन्यू और मुनाफा क्या है"),
        K5Q("K113", "profit report and balance sheet kya hai", "بیلنس شیٹ کیا ہے", "बैलेंस शीट क्या है"),
        K5Q("K207", "gross profit kya hai", "گراس پرافٹ کیا ہے", "ग्रॉस प्रॉफिट क्या है"),
        K5Q("K208", "net profit kya hai", "نیٹ پرافٹ کیا ہے", "नेट प्रॉफिट क्या है"),
        K5Q("K209", "cost of goods sold kya hai", "کاسٹ آف گڈز سولڈ کیا ہے", "कॉस्ट ऑफ़ गुड्स सोल्ड क्या है"),
        K5Q("K210", "landed cost kya hai", "لینڈڈ کاسٹ کیا ہے", "लैंडेड कॉस्ट क्या है"),
        K5Q("K211", "fixed cost kya hai", "فکسڈ کاسٹ کیا ہے", "फिक्स्ड कॉस्ट क्या है"),
        K5Q("K212", "variable cost kya hai", "ویری ایبل کاسٹ کیا ہے", "वेरिएबल कॉस्ट क्या है"),
        K5Q("K213", "break even sales kya hai", "بریک ایون سیلز کیا ہے", "ब्रेक ईवन सेल्स क्या है"),
        K5Q("K214", "trade discount kya hai", "ٹریڈ ڈسکاؤنٹ کیا ہے", "ट्रेड डिस्काउंट क्या है"),
        K5Q("K216", "selling price from margin kya hai", "مارجن سے قیمت فروخت کیا ہے", "मार्जिन से बिक्री मूल्य क्या है"),
        K5Q("K217", "net sales kya hai", "نیٹ سیلز کیا ہے", "नेट सेल्स क्या है"),
        K5Q("K218", "rounding a bill kya hai", "بل راؤنڈ آف کیا ہے", "बिल राउंड ऑफ़ क्या है"),
        K5Q("K304", "working capital kya hai", "ورکنگ کیپٹل کیا ہے", "वर्किंग कैपिटल क्या है"),
        K5Q("K305", "liquidity kya hai", "لیکوئیڈیٹی کیا ہے", "लिक्विडिटी क्या है"),
        K5Q("K306", "cash flow kya hai", "کیش فلو کیا ہے", "कैश फ्लो क्या है"),
        K5Q("K307", "cash flow plan kya hai", "کیش فلو پلان کیا ہے", "कैश फ्लो प्लान क्या है"),
        K5Q("K308", "average collection period kya hai", "ایوریج کلیکشن پیریڈ کیا ہے", "औसत वसूली अवधि क्या है"),
        K5Q("K309", "average days payable kya hai", "ایوریج ڈیز پے ایبل کیا ہے", "एवरेज डेज़ पेएबल क्या है"),
        K5Q("K310", "supplier payment terms kya hai", "پیمنٹ ٹرمز کیا ہے", "पेमेंट टर्म्स क्या है"),
        K5Q("K311", "seasonal cash planning kya hai", "موسمی کیش پلاننگ کیا ہے", "सीज़नल कैश प्लानिंग क्या है"),
        K5Q("K312", "setting money aside kya hai", "پیسے الگ رکھنا کیا ہے", "पैसे अलग रखना क्या है"),
        K5Q("K313", "capital spending kya hai", "کیپٹل اخراجات کیا ہے", "कैपिटल खर्च क्या है"),
        K5Q("K405", "stock turnover kya hai", "اسٹاک ٹرن اوور کیا ہے", "स्टॉक टर्नओवर क्या है"),
        K5Q("K406", "safety stock kya hai", "سیفٹی اسٹاک کیا ہے", "सेफ्टी स्टॉक क्या है"),
        K5Q("K407", "cycle counting kya hai", "سائیکل کاؤنٹنگ کیا ہے", "साइकिल काउंटिंग क्या है"),
        K5Q("K408", "shrinkage kya hai", "شرنکیج کیا ہے", "श्रिंकेज क्या है"),
        K5Q("K409", "fifo and average cost kya hai", "فیفو اور ایوریج کاسٹ کیا ہے", "फीफो और एवरेज कॉस्ट क्या है"),
        K5Q("K410", "abc analysis kya hai", "اے بی سی تجزیہ کیا ہے", "एबीसी विश्लेषण क्या है"),
        K5Q("K411", "carrying cost kya hai", "کیرنگ کاسٹ کیا ہے", "कैरिंग कॉस्ट क्या है"),
        K5Q("K412", "seasonal stock kya hai", "سیزنل اسٹاک کیا ہے", "सीज़नल स्टॉक क्या है"),
        K5Q("K413", "near expiry kya hai", "نیئر ایکسپائری کیا ہے", "नियर एक्सपायरी क्या है"),
        K5Q("K507", "advance from a customer kya hai", "گاہک کا ایڈوانس کیا ہے", "ग्राहक का एडवांस क्या है"),
        K5Q("K508", "part payment kya hai", "پارٹ پیمنٹ کیا ہے", "पार्ट पेमेंट क्या है"),
        K5Q("K509", "credit terms in writing kya hai", "ادھار کی شرائط کیا ہے", "उधार की शर्तें क्या है"),
        K5Q("K510", "post dated cheque kya hai", "پوسٹ ڈیٹڈ چیک کیا ہے", "पोस्ट डेटेड चेक क्या है"),
        K5Q("K511", "bounced cheque kya hai", "باؤنس چیک کیا ہے", "बाउंस चेक क्या है"),
        K5Q("K604", "ntn kya hai", "این ٹی این کیا ہے", "एनटीएन क्या है"),
        K5Q("K605", "strn kya hai", "ایس ٹی آر این کیا ہے", "एसटीआरएन क्या है"),
        K5Q("K606", "sales tax registration kya hai", "سیلز ٹیکس رجسٹریشن کیا ہے", "सेल्स टैक्स रजिस्ट्रेशन क्या है"),
        K5Q("K607", "tax invoice kya hai", "ٹیکس انوائس کیا ہے", "टैक्स इनवॉइस क्या है"),
        K5Q("K608", "credit note and debit note kya hai", "کریڈٹ نوٹ کیا ہے", "क्रेडिट नोट क्या है"),
        K5Q("K609", "keeping tax records kya hai", "ٹیکس ریکارڈ کیا ہے", "टैक्स रिकॉर्ड क्या है"),
        K5Q("K610", "sales tax return kya hai", "سیلز ٹیکس ریٹرن کیا ہے", "सेल्स टैक्स रिटर्न क्या है"),
        K5Q("K611", "tier one retailer kya hai", "ٹیر ون ریٹیلر کیا ہے", "टियर वन रिटेलर क्या है"),
        K5Q("K612", "active taxpayer list kya hai", "ایکٹو ٹیکس پیئر لسٹ کیا ہے", "एक्टिव टैक्सपेयर लिस्ट क्या है"),
        K5Q("K613", "sales tax without registration kya hai", "بغیر رجسٹریشن سیلز ٹیکس کیا ہے", "बिना रजिस्ट्रेशन सेल्स टैक्स क्या है"),
        K5Q("K804", "invoice and receipt kya hai", "انوائس اور رسید کیا ہے", "इनवॉइस और रसीद क्या है"),
        K5Q("K805", "quotation kya hai", "کوٹیشن کیا ہے", "कोटेशन क्या है"),
        K5Q("K806", "checking a delivery kya hai", "ڈیلیوری چیک کیا ہے", "डिलीवरी चेक क्या है"),
        K5Q("K807", "faulty goods kya hai", "خراب مال کی واپسی کیا ہے", "ख़राब माल की वापसी क्या है"),
        K5Q("K808", "loyalty points kya hai", "لائلٹی پوائنٹس کیا ہے", "लॉयल्टी पॉइंट्स क्या है"),
        K5Q("K809", "barcode kya hai", "بار کوڈ کیا ہے", "बारकोड क्या है")
    )

    private val taxCards = setOf("K604", "K605", "K606", "K607", "K608", "K609", "K610", "K611", "K612", "K613")
    private val pairs = mapOf("K105" to "assets aur liabilities mein farq", "K107" to "capital aur drawings mein farq", "K108" to "cash basis aur accrual basis mein farq", "K112" to "revenue aur profit mein farq", "K113" to "profit report aur balance sheet mein farq", "K409" to "fifo aur average cost mein farq", "K608" to "credit note aur debit note mein farq", "K804" to "invoice aur receipt mein farq")
    private val held = setOf("K215", "K512", "K513", "K514", "K515", "K704", "K705", "K706", "K707", "K708", "K810", "K505", "K506")
    private val review = "claude-review 16 Dec 2026 (sources checked)"

    @Test fun `the 60 cards are in the table and the 13 held back are not`() {
        assertEquals(60, questions.size)
        val ids = HudhudKnowledgeAtoms.ALL.map { it.id }
        assertEquals(90, ids.count { it[1] in '1'..'8' })
        assertEquals(ids.size, ids.toSet().size)
        for (q in questions) assertTrue(q.id, q.id in ids)
        for (h in held) assertFalse(h, h in ids)
    }

    @Test fun `each card has its source, the AI's review of 16 Dec, no person yet, and the tax cards the tax flag`() {
        for (q in questions) {
            val a = HudhudKnowledgeAtoms.ALL.first { it.id == q.id }
            assertTrue(q.id, a.sources.isNotEmpty() && a.sources.size == a.tiers.size && a.tiers.all { it in 1..4 })
            assertEquals(q.id, "2026-12-16", a.dateRead)
            assertFalse(q.id, a.reviewed)
            assertEquals(q.id, if (q.id in taxCards) "tax" else null, a.flag)
            if (q.id == "K611") {
                assertEquals(KnowStatus.DRAFT, a.status)
                assertEquals(KnowledgeAtom.PENDING, a.reviewedBy)
            } else {
                assertEquals(q.id, KnowStatus.ACTIVE, a.status)
                assertEquals(q.id, review, a.reviewedBy)
                assertEquals(q.id, "2026-12-16", a.reviewDate)
                assertEquals(q.id, KnowKind.GENERAL_GUIDANCE, a.kind)
            }
            assertEquals(q.id, q.id[1] - '0', a.module)
        }
    }

    @Test fun `each ACTIVE card answers its own name in English, Urdu and Hindi, and K611 answers nothing`() {
        for (q in questions) for (said in listOf(q.en, q.ur, q.hi)) {
            val got = HudhudKnowledge.read(said)
            if (q.id == "K611") assertNull("${q.id}: $said", got)
            else assertEquals("${q.id}: $said", Hudhud.Ask.Knowledge(KnowKind.GENERAL_GUIDANCE, atom = q.id), got)
        }
    }

    @Test fun `a card whose name is a pair answers its difference`() {
        for ((id, said) in pairs) assertEquals("$id: $said", id, HudhudKnowledge.read(said)?.atom)
    }

    @Test fun `a card that is not ACTIVE answers nothing`() {
        for (q in questions) {
            val table = HudhudKnowledgeAtoms.ALL.map { if (it.id == q.id) it.copy(status = KnowStatus.RETIRED) else it }
            HudhudKnowledge.withTable(table) { assertNull(q.id, HudhudKnowledge.read(q.en)) }
        }
    }

    @Test fun `a tax word with a rate is still refused, whatever the cards say`() {
        for (said in listOf("sales tax rate kitna hai", "tax invoice ka rate kitna hai"))
            assertEquals(said, KnowLimit.TAX_RATE, HudhudKnowledge.read(said)?.limit)
    }
}
