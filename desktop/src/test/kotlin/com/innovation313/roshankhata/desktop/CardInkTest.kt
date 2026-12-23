package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.CardLanguage
import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.desktop.card.CardInk
import com.innovation313.roshankhata.desktop.card.CardTemplates
import com.innovation313.roshankhata.desktop.gfx.Canvas
import com.innovation313.roshankhata.desktop.gfx.Paint
import com.innovation313.roshankhata.desktop.gfx.Matrix
import com.innovation313.roshankhata.desktop.invoice.Context
import com.innovation313.roshankhata.desktop.invoice.ProfileImages
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * No word on a printed card leaves its box, touches another word or stands on
 * its own colour (23 Dec 2026): all twenty-four designs, all nine languages,
 * ordinary, long, tall-stroked, mixed and nearly empty shops, at the screen's
 * width and the print's. All names are invented.
 *
 * Two proofs. The card's own recorder says where each line's ink lands
 * ([CardInk.Recorder.faults]). And, not trusting it, the card is painted and
 * looked at: every pixel of every word must differ from what lies under it.
 */
class CardInkTest {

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
    fun fonts() {
        val tmp = Files.createTempDirectory("rk-ink").toFile()
        CardTemplates.init(Context(desktopWords(Locale.ENGLISH), FileShopSettings(File(tmp, "s.properties")), ProfileImages(tmp), false))
    }

    @Test
    fun `no word leaves its box or touches another, on any design in any language`() {
        val wrong = ArrayList<String>()
        for (w in intArrayOf(CardTemplates.W, 1225)) for (s in everyone) for (t in CardTemplates.all) {
            val rec = t.ink(data(s), w, CardTemplates.H)
            assertTrue("${t.id} ${s.lang.code} ${s.label}: the recorder heard no words", rec.lines.isNotEmpty())
            for (f in rec.faults()) wrong += "${t.id} ${s.lang.code} ${s.label} w$w: ${f.what}"
        }
        assertTrue("${wrong.size} faults:\n" + wrong.joinToString("\n"), wrong.isEmpty())
    }

    /** What the two builds the owner's cards were seen on had wrong, each by its own number. */
    @Test
    fun `the cards that were wrong on paper are right`() {
        val seen = mapOf(
            CardLanguage.URDU to listOf(11, 101, 113, 117, 103, 108, 120, 107, 114, 116, 118, 119),
            CardLanguage.HINDI to listOf(102, 117, 119), CardLanguage.BENGALI to listOf(102, 117, 119),
            CardLanguage.ROMAN_URDU to listOf(11, 112)
        )
        val wrong = ArrayList<String>()
        for ((lang, ids) in seen) for (id in ids) {
            val d = data(ordinary.first { it.lang == lang })
            val t = CardTemplates.byId(id)
            t.ink(d, CardTemplates.W, CardTemplates.H).faults().forEach { wrong += "$id ${lang.code}: ${it.what}" }
            pale(t, d).forEach { wrong += "$id ${lang.code}: $it" }
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test
    fun `every word stands out from what is under it, pixel by pixel`() {
        val wrong = ArrayList<String>()
        for (s in everyone) for (t in CardTemplates.all) pale(t, data(s)).forEach { wrong += "${t.id} ${s.lang.code} ${s.label}: $it" }
        assertTrue("${wrong.size} faults:\n" + wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test
    fun `a card that fits is drawn as it was designed, its contact lines 22 percent larger`() {
        for (s in ordinary) for (t in CardTemplates.all) {
            val fit = t.step(data(s), CardTemplates.W, CardTemplates.H)
            val which = "${t.id} ${s.lang.code}"
            if (s.lang.latin) assertEquals("$which was tightened", 0, fit.tight)
            // Two cards are too full for all of it: English on Glass, whose address would go onto a second line, and Urdu on Auto.
            val most = if (which == "104 en" || which == "117 ur") 2 else 0
            assertTrue("$which gave back ${fit.given} of ${CardInk.GIVES} parts", fit.given <= most)
        }
    }

    /** The owner's yes of 23 Dec 2026: every design, and never at the price of a word. */
    @Test
    fun `the owner's name and the contact lines are larger on every design, and no line loses its end for it`() {
        val before = mapOf(103 to 24f, 104 to 32f)
        for (s in ordinary.take(2)) for (t in CardTemplates.all) {
            val c = Sizes()
            t.draw(c, data(s), CardTemplates.W, CardTemplates.H, -1f)
            val was = before[t.id] ?: 27f
            val mail = c.of["shop@example.com"] ?: error("${t.id}: no email line")
            assertTrue("${t.id} ${s.lang.code}: the email is $mail px, was $was", mail >= was * 1.1f)
        }
        for (s in long) for (t in CardTemplates.all) {
            val said = t.ink(data(s), CardTemplates.W, CardTemplates.H).lines.map { it.words }
            for (whole in listOf("0300 0000000", "0300 7654321", "shop@example.com", "facebook.com/sampleshop"))
                assertTrue("${t.id} ${s.lang.code}: '$whole' is not whole", whole in said)
        }
    }

    @Test
    fun `the small trade line is large enough to read in every script`() {
        // 22 px is the cards' own smallest readable size (MIN_READABLE); Nastaliq on the salon card was 20.7 before.
        for (s in ordinary.filter { !it.lang.latin }) for (t in CardTemplates.all) {
            val c = Sizes()
            t.draw(c, data(s), CardTemplates.W, CardTemplates.H, -1f)
            val size = c.of[s.type] ?: error("${t.id} ${s.lang.code}: the trade line is not drawn")
            assertTrue("${t.id} ${s.lang.code}: the trade line is $size px", size >= 21.9f)
        }
    }

    @Test
    fun `the arithmetic of a line's place`() {
        val latin = CardInk.Span(-20f, 5f)
        val tall = CardInk.Span(-60f, 25f)
        assertEquals("two short lines keep the design's gap", 142f, CardInk.below(100f, latin, latin, 42f), 0f)
        assertEquals("a tall line goes as far down as its ink asks", 100f + 5f + 7f + 60f, CardInk.below(100f, latin, tall, 42f), 0f)
        assertEquals(100f + 25f + 7f + 60f, CardInk.below(100f, tall, tall, 42f), 0f)
        val y = CardInk.centred(tall, 0f, 100f)
        assertEquals("as much above the ink as below it", y + tall.top, 100f - (y + tall.bottom), 0.001f)
        assertEquals(1f, CardInk.nameScale(0), 0f)
        assertEquals(1f, CardInk.rowScale(4), 0f)
        assertEquals("the contact lines stand 22% larger", 1.22f, CardInk.DRAWN.rowScale, 0.0001f)
        assertEquals("and can give all of that back", 1f, CardInk.Fit(0, CardInk.GIVES).rowScale, 0f)
        // A card on which nothing ever touches keeps it all; one that is tight at any size is laid out by the least tightening.
        assertEquals("0/0", CardInk.fit { 0f }.let { "${it.tight}/${it.given}" })
        assertEquals("3/2", CardInk.fit { if (it.tight >= 3 && it.given >= 2) 0f else 9f }.let { "${it.tight}/${it.given}" })
        assertEquals("a fault no layout mends costs no size", "0/0", CardInk.fit { 5f }.let { "${it.tight}/${it.given}" })
        for (k in 1..CardInk.STEPS) {
            assertTrue(CardInk.nameScale(k) <= CardInk.nameScale(k - 1) && CardInk.nameScale(k) >= 0.42f)
            assertTrue(CardInk.rowScale(k) <= CardInk.rowScale(k - 1) && CardInk.rowScale(k) >= 0.8f)
        }
    }

    @Test
    fun `two cards drawn at the same time do not turn each other round`() {
        // The preview draws on one thread while the moving picture is made on another.
        val t = CardTemplates.byId(101)
        val english = data(ordinary[0])
        val urdu = data(ordinary[1])
        fun lines(d: CardTemplates.CardData) = Apart(CardTemplates.W, CardTemplates.H)
            .also { t.draw(it, d, CardTemplates.W, CardTemplates.H, 0.3f) }.said.map { "${it.text} ${it.x} ${it.y} ${it.at.scaleX}" }
        val want = lines(english)
        val go = java.util.concurrent.atomic.AtomicBoolean(true)
        val other = kotlin.concurrent.thread { while (go.get()) lines(urdu) }
        try { repeat(400) { assertEquals(want, lines(english)) } } finally { go.set(false); other.join() }
    }

    /** The size each line was really set in. */
    private class Sizes : Canvas(CardTemplates.W, CardTemplates.H) {
        val of = HashMap<String, Float>()
        override fun drawText(text: String, x: Float, y: Float, paint: Paint) { of[text] = paint.textSize }
    }

    /** The card without its words, and each line of words on its own. */
    private class Apart(w: Int, h: Int) : Canvas(w, h) {
        class Said(val text: String, val x: Float, val y: Float, val paint: Paint, val at: AffineTransform)
        val said = ArrayList<Said>()
        override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
            val m = Matrix()
            getMatrix(m)
            said += Said(text, x, y, Paint(paint), AffineTransform(m.at))
        }
    }

    /** Words, or parts of them, that cannot be told from the card under them. */
    private fun pale(t: CardTemplates.Template, d: CardTemplates.CardData): List<String> {
        val w = CardTemplates.W
        val h = CardTemplates.H
        val apart = Apart(w, h)
        t.draw(apart, d, w, h, -1f)
        val under = apart.picture(w, h)
        val out = ArrayList<String>()
        val mask = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val seen = IntArray(w * h)
        val ground = under.getRGB(0, 0, w, h, null, 0, w)
        for (s in apart.said) {
            // The footer's faint credit and the hardware card's great initial are art, not reading.
            if (s.text == d.footer || (t.id == 114 && s.paint.textSize > 100f)) continue
            val c = Canvas(w, h)
            val solid = Paint(s.paint).apply { color = -0x1000000 }
            c.drawText(s.text, s.x, s.y, solid)
            val g = mask.createGraphics()
            g.composite = java.awt.AlphaComposite.Clear
            g.fillRect(0, 0, w, h)
            g.composite = java.awt.AlphaComposite.SrcOver
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.transform(s.at)
            c.replay(g)
            g.dispose()
            mask.getRGB(0, 0, w, h, seen, 0, w)
            var ink = 0
            var lost = 0
            for (i in seen.indices) if (seen[i] ushr 24 > 200) {
                ink++
                if (ratio(s.paint.color, ground[i]) < 2.3) lost++
            }
            if (ink == 0) out += "'${s.text}' is off the card"
            else if (lost > max(6, ink / 200)) out += "'${s.text}' cannot be told from the card under ${100 * lost / ink}% of it"
        }
        return out
    }

    private fun ratio(a: Int, b: Int): Double {
        fun light(c: Int): Double {
            fun part(v: Int) = (v / 255.0).let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
            return 0.2126 * part((c shr 16) and 255) + 0.7152 * part((c shr 8) and 255) + 0.0722 * part(c and 255)
        }
        val x = light(a)
        val y = light(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }
}
