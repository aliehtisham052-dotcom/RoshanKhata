package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.desktop.gfx.Canvas
import com.innovation313.roshankhata.desktop.gfx.LinearGradient
import com.innovation313.roshankhata.desktop.gfx.Matrix
import com.innovation313.roshankhata.desktop.gfx.Paint
import com.innovation313.roshankhata.desktop.gfx.RectF
import com.innovation313.roshankhata.desktop.gfx.Text
import com.innovation313.roshankhata.desktop.invoice.Context
import com.innovation313.roshankhata.desktop.invoice.ProfileImages
import com.innovation313.roshankhata.desktop.poster.PosterDesigns
import com.innovation313.roshankhata.desktop.poster.PosterFields
import com.innovation313.roshankhata.desktop.poster.PosterKit
import com.innovation313.roshankhata.desktop.poster.PosterOccasion
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.BasicStroke
import java.awt.Shape
import java.awt.geom.AffineTransform
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Rectangle2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.util.Locale

/**
 * No line of a poster lies on another, on a seal or on a rule, and none leaves the picture (BC-2870, 23 Dec 2026).
 *
 * The rows of a foot stood at fixed distances. An Urdu shop's name in Nastaliq is far taller than those: its tail lay on
 * the phone number of the Eid ul-Adha and Thank-you posters. PosterFootTest passed all the while, because it holds the
 * arithmetic and the arithmetic knew no glyph. Here the canvas notes the OUTLINE of every line as it is drawn, so the
 * test judges the letters themselves: every design, nine languages, short and long names, names with tall strokes and deep
 * tails, one and two rows of address, one and two numbers, with and without the app's mark. Made-up names and numbers.
 */
class PosterInkTest {

    /** A canvas that keeps the outline of what is written, and of the seals and rules it is written among. */
    private class InkCanvas : Canvas(1080, 1920) {
        class Line(val text: String, val ink: Shape, val box: Rectangle2D)
        class Ruled(val what: String, val ink: Shape, val box: Rectangle2D, val seal: Boolean)

        val lines = ArrayList<Line>()
        val ruled = ArrayList<Ruled>()

        private fun placed(s: Shape): Shape { val m = Matrix(); getMatrix(m); return m.at.createTransformedShape(s) }

        override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
            super.drawText(text, x, y, paint)
            val l = Text.layout(text, paint) ?: return
            val left = when (paint.textAlign) {
                Paint.Align.LEFT -> x
                Paint.Align.CENTER -> x - l.advance / 2f
                Paint.Align.RIGHT -> x - l.advance
            }
            val ink = placed(l.getOutline(AffineTransform.getTranslateInstance(left.toDouble(), y.toDouble())))
            val box = ink.bounds2D
            // The neon word is drawn twice, its glow first: one line.
            if (box.isEmpty || lines.lastOrNull()?.let { it.text == text && it.box == box } == true) return
            lines += Line(text, ink, box)
        }

        private fun rule(what: String, s: Shape, paint: Paint) {
            // A pattern or a shade in the ground is not a rule: only what is seen as a line counts.
            if (paint.shader == null && (paint.alpha < 0x40 || paint.color and 0xFFFFFF == 0)) return
            if (paint.maskFilter != null) return
            val drawn = placed(BasicStroke(paint.strokeWidth.coerceAtLeast(1f)).createStrokedShape(s))
            ruled += Ruled(what, drawn, drawn.bounds2D, false)
        }

        override fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, paint: Paint) {
            super.drawLine(startX, startY, stopX, stopY, paint)
            if (startY == stopY) rule("the rule at ${startY.toInt()}", Line2D.Float(startX, startY, stopX, stopY), paint)
        }

        override fun drawRoundRect(rect: RectF, rx: Float, ry: Float, paint: Paint) {
            super.drawRoundRect(rect, rx, ry, paint)
            if (paint.style == Paint.Style.STROKE) rule("the frame ${rect.left.toInt()},${rect.top.toInt()}",
                RoundRectangle2D.Float(rect.left, rect.top, rect.width(), rect.height(), rx * 2, ry * 2), paint)
        }

        override fun drawCircle(cx: Float, cy: Float, radius: Float, paint: Paint) {
            super.drawCircle(cx, cy, radius, paint)
            // A seal's ring is the one large circle filled with a straight gradient.
            if (radius < 40f || paint.shader !is LinearGradient || paint.style != Paint.Style.FILL) return
            val s = placed(Ellipse2D.Float(cx - radius, cy - radius, radius * 2, radius * 2))
            ruled += Ruled("the seal", s, s.bounds2D, true)
        }

        private fun near(a: Shape, abox: Rectangle2D, b: Shape, bbox: Rectangle2D, gap: Float): Boolean {
            val grown = Rectangle2D.Double(abox.x - gap, abox.y - gap, abox.width + 2 * gap, abox.height + 2 * gap)
            val both = grown.createIntersection(bbox)
            if (both.width <= 0 || both.height <= 0) return false
            val w = both.width.toInt() + 2
            val h = both.height.toInt() + 2
            fun mask(s: Shape, grow: Float): BufferedImage = BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY).also {
                val g = it.createGraphics()
                g.translate(-both.x, -both.y)
                g.fill(s)
                if (grow > 0f) { g.stroke = BasicStroke(grow * 2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND); g.draw(s) }
                g.dispose()
            }
            val ma = mask(a, gap).raster
            val mb = mask(b, 0f).raster
            for (y in 0 until h) for (x in 0 until w) if (ma.getSample(x, y, 0) > 127 && mb.getSample(x, y, 0) > 127) return true
            return false
        }

        /** Every line that touches another, a seal or a rule, or leaves the picture. */
        fun faults(): List<String> {
            val out = ArrayList<String>()
            for ((i, a) in lines.withIndex()) {
                if (a.box.minX < EDGE || a.box.maxX > 1080 - EDGE || a.box.minY < EDGE || a.box.maxY > 1920 - EDGE)
                    out += "'${a.text}' leaves the picture (${a.box.minX.toInt()}..${a.box.maxX.toInt()}, ${a.box.minY.toInt()}..${a.box.maxY.toInt()})"
                for (b in lines.subList(i + 1, lines.size))
                    if (near(a.ink, a.box, b.ink, b.box, CLEAR)) out += "'${a.text}' touches '${b.text}'"
                for (r in ruled) {
                    // The shop's letters stand on their own seal.
                    if (r.seal && r.box.contains(a.box)) continue
                    if (near(a.ink, a.box, r.ink, r.box, if (r.seal) CLEAR else 1f)) out += "'${a.text}' touches ${r.what}"
                }
            }
            return out
        }
    }

    private companion object {
        /** The least air between two lines' ink, and between a line and the picture's edge. */
        const val CLEAR = 3f
        const val EDGE = 4.0
        const val CALL = "0300 1234567"
        const val OTHER = "0300 7654321"
    }

    private class Lang(val tag: String, val rtl: Boolean, val names: List<String>, val address: String, val long: String)

    private val languages = listOf(
        Lang("en", false, listOf("Al-Noor Traders", "Bilquis Jamil Quality Agri Chemicals and Seeds Store"), "Main Bazaar, Sample Town",
            "Shop 14, Block C, Main Boulevard Commercial Market, Sample Town, Sample District"),
        Lang("ur", true, listOf("النور ایگری اسٹور", "النور ٹریڈرز", "گجر ٹریکٹر گیلری", "علی کمپنی", "کھگہ گھی مرچ ایجنسی اینڈ ایگری کیمیکلز اسٹور لیاقت پوری"),
            "مین بازار", "دکان نمبر چودہ، بلاک سی، مین بلیوارڈ کمرشل مارکیٹ، نمونہ ٹاؤن، ضلع نمونہ"),
        Lang("ur-Latn", false, listOf("Al-Noor Agri Store", "Gujjar Tractor Gallery aur Zarai Dawaiyan Center"), "Main Bazaar", "Dukan number 14, Block C, Main Boulevard Commercial Market, Namoona Town"),
        Lang("sd", true, listOf("النور ٽريڊرز", "ڳوٺ ڀليڪار ٻج ۽ زرعي دوائن جو وڏو اسٽور"), "مين بازار", "دڪان نمبر چوڏهن، بلاڪ سي، مين بليوارڊ ڪمرشل مارڪيٽ، نمونو ٽائون"),
        Lang("hi", false, listOf("अल-नूर ट्रेडर्स", "श्री कृष्णा ट्रैक्टर्स एंड एग्री केमिकल्स स्टोर"), "मेन बाज़ार", "दुकान नंबर चौदह, ब्लॉक सी, मेन बुलेवार्ड कमर्शियल मार्केट, नमूना टाउन"),
        Lang("bn", false, listOf("আল-নূর ট্রেডার্স", "শ্রী কৃষ্ণ ট্রাক্টর্স অ্যান্ড এগ্রি কেমিক্যালস স্টোর"), "মেইন বাজার", "দোকান নম্বর চৌদ্দ, ব্লক সি, মেইন বুলেভার্ড কমার্শিয়াল মার্কেট, নমুনা টাউন"),
        Lang("fa", true, listOf("فروشگاه النور", "فروشگاه بزرگ کود و بذر گندم گلستان گرگان"), "بازار اصلی", "مغازه شماره چهارده، بلوک سی، بلوار اصلی، بازار تجاری، شهر نمونه"),
        Lang("ar", true, listOf("متجر النور", "مؤسسة النور الكبرى للبذور والأسمدة والمبيدات"), "السوق الرئيسي", "محل رقم أربعة عشر، المربع ج، الشارع الرئيسي، السوق التجاري، المدينة"),
        Lang("in", false, listOf("Toko Al-Noor", "Toko Pupuk dan Benih Gunung Jaya Sejahtera Abadi"), "Pasar Utama", "Toko nomor 14, Blok C, Pasar Komersial Jalan Utama, Kota Contoh")
    )

    private fun context(lang: Lang, trade: String = "agri"): Context {
        val tmp = Files.createTempDirectory("rk-ink").toFile()
        val settings = FileShopSettings(File(tmp, "s.properties"))
        settings.setBusinessName("Al-Noor Traders")
        settings.setTradeKey(trade)
        val locale = Locale.forLanguageTag(lang.tag)
        return Context(desktopWords(locale), settings, ProfileImages(tmp), lang.rtl, locale)
    }

    private class Foot(val phone: String?, val other: String, val address: String?, val email: String?, val mark: Boolean)

    private fun draw(ctx: Context, lang: Lang, o: PosterOccasion, name: String, foot: Foot, trade: String = "agri"): InkCanvas {
        val c = InkCanvas()
        val page = PosterKit.Page(
            ctx, c, ctx.locale, ctx.rtl,
            if (o.hasWords) o.titleIn(ctx, trade) else ctx.getString(W.poster_custom_title_hint),
            if (o.hasWords) o.messageIn(ctx, trade) else ctx.getString(W.poster_custom_msg_hint),
            name, foot.phone, foot.address, null, if (foot.mark) ctx.getString(W.made_with_app) else null,
            hero = null, heroOverlay = false,
            fields = PosterFields(eidDays = 3, ramazanHours = true, reason = PosterFields.Reason.EID.key, whatsappNumber = foot.other),
            email = foot.email, dialing = "92"
        )
        PosterDesigns.draw(o, page)
        return c
    }

    private fun feet(lang: Lang): List<Pair<String, Foot>> {
        val mail = "shop@example.com"
        return listOf(
            "a full foot" to Foot(CALL, "", lang.address, mail, true),
            "two rows of address" to Foot(CALL, "", lang.long, mail, true),
            "two numbers, no mark" to Foot(CALL, OTHER, lang.long, mail, false),
            "no address" to Foot(CALL, "", null, null, true),
            "no number" to Foot(null, "", lang.address, null, true)
        )
    }

    @Test
    fun `no line of any poster touches another or leaves the picture`() {
        val out = ArrayList<String>()
        for (lang in languages) {
            val ctx = context(lang)
            for (o in PosterOccasion.entries) for (name in lang.names) for ((what, foot) in feet(lang))
                for (f in draw(ctx, lang, o, name, foot).faults()) out += "${lang.tag} ${o.key}, $what, [$name]: $f"
        }
        assertTrue("${out.size} faults:\n" + out.joinToString("\n"), out.isEmpty())
    }

    /** One trade of each family of New stock's words: their headlines and lines are longer than "New stock has arrived!". */
    private val trades = listOf("clothing", "restaurant", "salon", "bakery")

    @Test
    fun `the words of every kind of shop stand clear on New stock`() {
        val out = ArrayList<String>()
        for (lang in languages) for (trade in trades) {
            val c = draw(context(lang, trade), lang, PosterOccasion.NEW_STOCK, lang.names[0], feet(lang)[0].second, trade)
            for (f in c.faults()) out += "${lang.tag} $trade: $f"
            // The gold call button starts at 1530: the line over it keeps its distance.
            val over = c.lines.filter { it.box.maxY < 1560 && it.box.minY > 1374 }
            for (l in over) if (l.box.maxY > 1530 - 20) out += "${lang.tag} $trade: '${l.text}' ends at ${l.box.maxY.toInt()}, on the call button"
        }
        assertTrue(out.joinToString("\n"), out.isEmpty())
    }

    /** Deep gold, as the foil's lower half is; the pale start of the foil is nearly white. */
    private fun deepGold(img: BufferedImage, box: Rectangle2D): Int {
        var n = 0
        for (y in box.minY.toInt()..box.maxY.toInt()) for (x in box.minX.toInt()..box.maxX.toInt()) {
            val p = img.getRGB(x, y)
            if ((p shr 16 and 255) > 170 && (p and 255) < 110) n++
        }
        return n
    }

    @Test
    fun `both lines of a two-line headline are gold, and neither is one short word`() {
        for (tag in listOf("ur-Latn", "in", "sd")) {
            val lang = languages.first { it.tag == tag }
            val ctx = context(lang, "clothing")
            val c = draw(ctx, lang, PosterOccasion.NEW_STOCK, lang.names[0], feet(lang)[0].second, "clothing")
            val title = PosterOccasion.NEW_STOCK.titleIn(ctx, "clothing")
            val head = c.lines.filter { it.text != title && it.text in title && it.box.minY > 340 && it.box.maxY < 620 }
            // Where the computer's own letters are narrow enough the whole headline stands on one line (Sindhi on Windows, CI 23 Dec): then that line is the gold one.
            val whole = c.lines.filter { it.text == title && it.box.minY > 340 && it.box.maxY < 620 }
            if (head.isEmpty() && whole.isNotEmpty()) {
                val one = c.picture(1080, 1920)
                assertTrue("$tag: '$title' has no gold", whole.any { deepGold(one, it.box) > 400 })
                continue
            }
            assertTrue("$tag: ${head.map { it.text }} of ${c.lines.map { it.text }}", head.size == 2)
            assertTrue("$tag: a lone word: ${head.map { it.text }}", head.all { it.text.contains(' ') })
            val img = c.picture(1080, 1920)
            for (l in head) assertTrue("$tag: '${l.text}' has no gold", deepGold(img, l.box) > 400)
        }
    }

    @Test
    fun `an Urdu headline keeps its mark close`() {
        val lang = languages.first { it.tag == "ur" }
        for (o in listOf(PosterOccasion.NEW_STOCK, PosterOccasion.THANKS)) {
            val c = draw(context(lang), lang, o, lang.names[0], feet(lang)[0].second)
            val at = c.lines.indexOfFirst { it.text == "!" }
            assertTrue("${o.key}: the mark is set by itself", at >= 0)
            val mark = c.lines[at].box
            val word = c.lines[at + 1].box
            assertTrue("${o.key}: ${word.minX - mark.maxX} between the word and its mark", word.minX - mark.maxX in 4.0..40.0)
        }
    }

    @Test
    fun `the closed sign's line keeps off the tube and the shop's letters keep inside their seal`() {
        val out = ArrayList<String>()
        for (lang in languages) {
            val ctx = context(lang)
            val c = draw(ctx, lang, PosterOccasion.CLOSED, lang.names[0], feet(lang)[0].second)
            val sign = c.ruled.filter { it.what.startsWith("the frame 126,276") }
            assertTrue(sign.isNotEmpty())
            val low = c.lines.filter { it.box.minY > 600 && it.box.maxY < 960 }.maxOf { it.box.maxY }
            if (low > sign.maxOf { it.box.maxY } - 36) out += "${lang.tag}: the sign's line ends at ${low.toInt()}, the sign at ${sign.maxOf { it.box.maxY }.toInt()}"
            for (name in lang.names) {
                val adha = draw(ctx, lang, PosterOccasion.EID_FITR, name, feet(lang)[0].second)
                val seal = adha.ruled.last { it.seal }.box
                val letters = adha.lines.first { seal.contains(it.box.centerX, it.box.centerY) && it.box.width < seal.width }.box
                val reach = Math.hypot(letters.width / 2, letters.height / 2)
                if (reach > seal.width / 2 * 0.86) out += "${lang.tag} [$name]: the letters reach ${reach.toInt()} in a seal of ${(seal.width / 2).toInt()}"
            }
        }
        assertTrue(out.joinToString("\n"), out.isEmpty())
    }
}
