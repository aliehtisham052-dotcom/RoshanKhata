package com.innovation313.roshankhata

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.innovation313.roshankhata.data.CardLanguage
import com.innovation313.roshankhata.data.CardPdf
import com.innovation313.roshankhata.ui.CardTemplates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * No word on a business card leaves its box or touches another (23 Dec 2026),
 * measured with the phone's own fonts on a real canvas: every design, every
 * language, ordinary, long, tall-stroked and mixed names, at the screen's
 * width and the print's. The computer's twin is CardInkTest, which also looks
 * at the pixels. All names are invented.
 */
@RunWith(AndroidJUnit4::class)
class CardInkOnDeviceTest {

    private class Shop(val label: String, val lang: CardLanguage, val name: String, val type: String, val owner: String, val address: String, val tagline: String)

    private fun shop(label: String, lang: CardLanguage, vararg s: String) = Shop(label, lang, s[0], s[1], s[2], s[3], s[4])

    private val ordinary = listOf(
        shop("ordinary", CardLanguage.ENGLISH, "Al-Noor Agri Store", "Fertiliser and seeds", "Ahmed Ali", "Main Bazaar, Sample Town", "Home delivery"),
        shop("ordinary", CardLanguage.URDU, "النور ایگری اسٹور", "کھاد اور بیج", "احمد علی", "مین بازار", "گھر تک ڈیلیوری"),
        shop("ordinary", CardLanguage.ROMAN_URDU, "Al-Noor Agri Store", "Khaad aur beej", "Ahmed Ali", "Main Bazaar", "Ghar tak delivery"),
        shop("ordinary", CardLanguage.SINDHI, "النور زرعي اسٽور", "ڀاڻ ۽ ٻج", "احمد علي", "مين بازار", "گهر تائين پهچ"),
        shop("ordinary", CardLanguage.ARABIC, "متجر النور الزراعي", "أسمدة وبذور", "أحمد علي", "السوق الرئيسي", "توصيل إلى المنزل"),
        shop("ordinary", CardLanguage.FARSI, "فروشگاه کشاورزی النور", "کود و بذر", "احمد علی", "بازار اصلی", "ارسال به خانه"),
        shop("ordinary", CardLanguage.HINDI, "अल-नूर एग्री स्टोर", "खाद और बीज", "अहमद अली", "मेन बाज़ार", "घर तक डिलीवरी"),
        shop("ordinary", CardLanguage.BENGALI, "আল-নূর এগ্রি স্টোর", "সার ও বীজ", "আহমেদ আলী", "মেইন বাজার", "বাড়িতে ডেলিভারি"),
        shop("ordinary", CardLanguage.INDONESIAN, "Toko Tani Al-Noor", "Pupuk dan benih", "Ahmed Ali", "Pasar Utama", "Antar ke rumah")
    )

    private val long = listOf(
        shop("long", CardLanguage.ENGLISH, "Al-Noor Pesticides and General Order Suppliers Samplepur", "Pesticides, Seeds, Fertiliser, Livestock Feed and Sprayers",
            "Chaudhry Muhammad Saleem Akhtar Sample", "Sample Town tehsil Samplepur district Sampleabad Punjab Pakistan", "Home delivery, every day from 8 in the morning to 10 at night"),
        shop("long", CardLanguage.URDU, "النور زرعی ادویات اینڈ جنرل آرڈر سپلائرز نمونہ پور", "کھاد، بیج، زرعی ادویات، خوراک اور سپرے مشینیں",
            "چوہدری محمد سلیم اختر نمونہ", "نمونہ ٹاؤن، گلی گلشن، گول چکر، تحصیل نمونہ پور، ضلع نمونہ آباد", "ہر روز صبح آٹھ سے رات دس بجے تک گھر تک ڈیلیوری"),
        shop("long", CardLanguage.ROMAN_URDU, "Gilgit Garments and Gifts Samplepur", "Garam kapre, gift aur khilone",
            "Chaudhry Gulzar Sample", "Gali Gulshan, Gol Chakkar, Sample Town, zila Sampleabad", "Ghar tak delivery, har roz"),
        shop("long", CardLanguage.SINDHI, "گلگت گارمينٽس ۽ گفٽس ڀٽائي بازار", "گرم ڪپڙا، گفٽ ۽ رانديڪا",
            "چوڌري گلزار ڀٽي نموني", "گهٽي گلشن، گول چڪر، نمونو ٽائون", "سڄي شهر ۾ گهر تائين پهچ"),
        shop("long", CardLanguage.ARABIC, "مؤسسة النور للأسمدة والبذور والمبيدات الزراعية", "أسمدة وبذور ومبيدات وأعلاف",
            "الأستاذ إبراهيم أحمد المثال", "شارع السوق الرئيسي، مدينة المثال، مقابل المسجد الكبير", "التوصيل إلى المنزل طوال أيام الأسبوع"),
        shop("long", CardLanguage.FARSI, "فروشگاه بزرگ کشاورزی و کود گلستان النور", "کود، بذر، سم و خوراک دام",
            "آقای گل‌محمد نمونه‌پور", "خیابان گلستان، کوچهٔ گلشن، شهر نمونه", "ارسال رایگان به خانه در همهٔ شهر"),
        shop("long", CardLanguage.HINDI, "श्री कृष्णा कीटनाशक एवं कृषि केंद्र सैंपलपुर", "कीटनाशक, बीज, खाद और पशु आहार",
            "चौधरी कुलदीप सिंह नमूना", "मेन बाज़ार, नमूना टाउन, ज़िला सैंपलाबाद", "पूरे शहर में घर तक डिलीवरी"),
        shop("long", CardLanguage.BENGALI, "আল-নূর কীটনাশক ও কৃষি সামগ্রী ভাণ্ডার নমুনাপুর", "কীটনাশক, বীজ, সার ও পশুখাদ্য",
            "চৌধুরী মুহাম্মদ সেলিম নমুনা", "মেইন বাজার, নমুনা টাউন, জেলা নমুনাবাদ", "সারা শহরে বাড়িতে ডেলিভারি"),
        shop("long", CardLanguage.INDONESIAN, "Toko Pertanian dan Pestisida Al-Noor Contohjaya", "Pestisida, benih, pupuk dan pakan ternak",
            "Bapak Muhammad Salim Contoh", "Jalan Pasar Utama nomor 10, Kota Contoh, Jawa Barat", "Antar ke rumah setiap hari")
    )

    private val hard = listOf(
        // Many tall strokes, and marks that hang deep.
        shop("tall strokes", CardLanguage.URDU, "گلگت گارمنٹس اینڈ گفٹس", "گرم کپڑے، گفٹ اور کھلونے", "گلزار گجر", "گلی گلشن، گول چکر", "گلگت بھر میں گھر تک"),
        shop("deep ends", CardLanguage.URDU, "بیج گنج", "چھوٹے بیج", "حاجی رنج علی", "گنج بخش روڈ", "ہر پیج پر رعایت"),
        shop("mixed", CardLanguage.URDU, "النور Agri اینڈ Gifts سنٹر", "Seeds اور کھاد", "احمد Ali", "Shop 12، گلگت پلازہ", "24/7 گھر تک"),
        shop("mixed", CardLanguage.HINDI, "अल-नूर Agri केंद्र", "Seeds और खाद", "अहमद Ali", "Shop 12, नमूना प्लाज़ा", "24/7 डिलीवरी"),
        // A Latin name on an Urdu card, and Urdu words under it.
        shop("latin name", CardLanguage.URDU, "Al-Noor Agri Store", "کھاد اور بیج", "احمد علی", "مین بازار", "Home delivery"),
        shop("one word", CardLanguage.URDU, "گلستان", "", "", "", ""),
        shop("one word", CardLanguage.ENGLISH, "Gulistan", "", "", "", "")
    )

    private val everyone = ordinary + long + hard

    private fun data(s: Shop) = CardTemplates.CardData(
        name = s.name, type = s.type, owner = s.owner, phone = "0300 0000000",
        whatsapp = if (s.label == "long") "0300 7654321" else "0300 0000000",
        address = s.address, footer = "Roshan Khata", email = if (s.label == "one word") "" else "shop@example.com",
        web = if (s.label == "long") "facebook.com/sampleshop" else "",
        tagline = s.tagline, qrMessage = "Salam", rtl = s.lang.rtl, nastaliq = s.lang.nastaliq
    )

    @Before
    fun fonts() = CardTemplates.init(InstrumentationRegistry.getInstrumentation().targetContext)

    @Test
    fun no_word_leaves_its_box_or_touches_another() {
        val wrong = ArrayList<String>()
        for (w in intArrayOf(CardTemplates.W, CardPdf.PRINT_W)) for (s in everyone) for (t in CardTemplates.all) {
            val rec = t.ink(data(s), w, CardTemplates.H)
            assertTrue("${t.id} ${s.lang.code} ${s.label}: no words heard", rec.lines.isNotEmpty())
            for (f in rec.faults()) wrong += "${t.id} ${s.lang.code} ${s.label} w$w: ${f.what}"
        }
        assertTrue("${wrong.size} faults:\n" + wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test
    fun an_ordinary_english_card_is_not_tightened_and_every_shop_draws() {
        val bmp = Bitmap.createBitmap(CardTemplates.W, CardTemplates.H, Bitmap.Config.ARGB_8888)
        for (t in CardTemplates.all) {
            assertEquals("${t.id}", 0, t.step(data(ordinary.first { it.lang == CardLanguage.ENGLISH }), CardTemplates.W, CardTemplates.H).tight)
            for (s in everyone) t.draw(Canvas(bmp), data(s), CardTemplates.W, CardTemplates.H, -1f)
        }
        bmp.recycle()
    }
}
