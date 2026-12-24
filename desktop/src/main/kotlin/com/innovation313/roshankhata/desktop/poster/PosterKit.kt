// GENERATED from app/src/main/java/com/innovation313/roshankhata/ui/PosterKit.kt
// by scripts/gen_desktop_poster.py. Do not edit: change the phone's file and re-run.
package com.innovation313.roshankhata.desktop.poster

import com.innovation313.roshankhata.desktop.invoice.Context
import com.innovation313.roshankhata.desktop.gfx.Bitmap
import com.innovation313.roshankhata.desktop.gfx.Canvas
import com.innovation313.roshankhata.desktop.gfx.LinearGradient
import com.innovation313.roshankhata.desktop.gfx.Paint
import com.innovation313.roshankhata.desktop.gfx.Path
import com.innovation313.roshankhata.desktop.gfx.RadialGradient
import com.innovation313.roshankhata.desktop.gfx.Rect
import com.innovation313.roshankhata.desktop.gfx.RectF
import com.innovation313.roshankhata.desktop.gfx.Shader
import com.innovation313.roshankhata.desktop.gfx.Typeface
import com.innovation313.roshankhata.desktop.gfx.Layout
import com.innovation313.roshankhata.desktop.gfx.StaticLayout
import com.innovation313.roshankhata.desktop.gfx.TextDirectionHeuristics
import com.innovation313.roshankhata.desktop.gfx.TextPaint
import com.innovation313.roshankhata.desktop.invoice.InvoiceFonts
import com.innovation313.roshankhata.desktop.poster.PosterFields
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The pieces every premium poster is built from (11 Oct): the right face for
 * each language, lines centred on their ink, gold foil, glass panels, the
 * shop's seal, the gold call button and the address line.
 *
 * Language: in Urdu (Arabic script) the type is Noto Nastaliq Urdu, and a
 * greeting may be set in Aref Ruqaa calligraphy when every letter of it is in
 * that font; other Arabic-script languages use the phone's own Arabic face;
 * Latin text uses Playfair Display for display lines and Manrope/Sora for the
 * rest. A phone number is always printed in 0–9 so it can be dialled as read.
 */
object PosterKit {

    const val W = 1080f
    const val H = 1920f

    const val GOLD = 0xFFF3CF6A.toInt()
    const val GOLD_DEEP = 0xFFA8751C.toInt()
    const val GOLD_PALE = 0xFFFFF8D6.toInt()

    /** Everything a design draws from. [shopName] is already the one for this language. */
    class Page(
        val context: Context,
        val c: Canvas,
        val locale: Locale,
        val rtl: Boolean,
        val title: String,
        val message: String,
        val shopName: String,
        val phone: String?,
        val address: String?,
        val logo: Bitmap?,
        val mark: String?,
        val hero: Bitmap?,
        val heroOverlay: Boolean,
        /** What the owner chose on the poster screen (see PosterFields). */
        val fields: PosterFields = PosterFields(),
        /** The owner's own photo of the stock, for New stock. */
        val photo: Bitmap? = null,
        /**
         * True when the motion layer (PosterMotion) is drawn over this picture —
         * the live preview and the video — so parts it draws moving (the flag,
         * the confetti) are left to it; false for the shared still, which
         * draws them at rest itself.
         */
        val animated: Boolean = false,
        /** The shop's email, when the owner shows it (12 Oct). */
        val email: String? = null,
        /** The phone number is on WhatsApp too: the call button carries a chat mark. */
        val whatsapp: Boolean = false,
        /** The shop's calling code (ShopCountry.dialing): the numbers print in the app's one shape (PosterContact.shown). */
        val dialing: String = ""
    ) {
        /** Set as the message is drawn: it was longer than its panel at the smallest size and ends in an ellipsis. */
        var messageCut = false
        /** The same for the heading and for the address (BC-3256). */
        var titleCut = false
        var addressCut = false

        val urdu = urduScript(locale)
        /** The numbers this poster shows: the call number and, when the owner gave one, a WhatsApp number of its own. */
        val contact: PosterContact.Contact = PosterContact.of(phone, whatsapp, fields.whatsappNumber, dialing)
        /**
         * Draw the hero in [rect], or its flat stand-in, unless the live 3D view covers the place. The flat one is
         * drawn in the numbers of [from], the place its design first gave it: a hero moved or grown by [PosterBody]
         * is the same drawing carried to its new place.
         */
        fun drawHero(rect: RectF, from: RectF = rect, flat: (Canvas) -> Unit) {
            when {
                hero != null -> c.drawBitmap(hero, null, rect, Paint(Paint.FILTER_BITMAP_FLAG))
                !heroOverlay -> within(c, from, rect) { flat(c) }
            }
        }
    }

    /** Draw what was laid out for [from] so that it lands in [to]. */
    fun within(c: Canvas, from: RectF, to: RectF, draw: () -> Unit) {
        c.save()
        c.translate(to.left, to.top)
        c.scale(to.width() / from.width(), to.height() / from.height())
        c.translate(-from.left, -from.top)
        draw()
        c.restore()
    }

    fun rect(b: PosterBody.Box) = RectF(b.left, b.top, b.right, b.bottom)

    /** How the words fitted, and what the live preview animates on top (see PosterMotion). */
    data class Out(
        val titleSize: Float,
        val titleLines: Int,
        val messageSize: Float,
        val messageLines: Int,
        val motion: PosterMotion.Spec = PosterMotion.Spec(),
        /** Where this picture has its 3D hero (PosterBody may have moved or grown it); null: the design's own place. */
        val hero: RectF? = null
    )

    /** True when the poster's words are Urdu in Arabic script (not Roman Urdu). */
    fun urduScript(locale: Locale) = locale.language == "ur" && locale.script != "Latn"

    fun hasArabic(s: String) = s.any { it in '؀'..'ۿ' || it in 'ݐ'..'ݿ' || it in 'ﭐ'..'﻿' }

    /**
     * Whether a text may be letter-spaced. Tracking opens a gap inside a word whose letters join (Urdu, Sindhi, Arabic
     * and Farsi) and cuts the headline line that Devanagari and Bengali hang their letters from: the Hindi kicker read
     * "अ भी-अ भी आ या" and the closed sign "बं द" (13 Nov). Only Latin words are tracked.
     */
    fun canTrack(s: String): Boolean = !hasArabic(s) && s.none { it in '\u0900'..'\u09FF' }

    fun initials(name: String): String {
        val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        // A name with no letter at all (signs, figures, an emoji) has none to stand for it.
        val first = words.firstOrNull { w -> w.any { it.isLetter() } } ?: return "★"
        // Arabic script has no capitals to stand for a name: the first word whole (the seal shrinks it to fit).
        // It was cut at four letters, which is no word: "النور" stood on the seal as "النو" (19 Nov 2026).
        if (hasArabic(first)) return if (first.length <= 9) first else first.take(1)
        // The app's one rule for the rest, letters only: an emoji at the name's start was cut in half (22 Dec 2026).
        return com.innovation313.roshankhata.ui.Format.initials(name)
    }

    /** A paint in the right face for [text]: Nastaliq for Urdu, the phone's for other Arabic script, Playfair/Manrope for Latin. */
    fun textPaint(context: Context, text: String, size: Float, colour: Int, bold: Boolean, locale: Locale, urdu: Boolean): TextPaint {
        val tf = when {
            hasArabic(text) && urdu -> InvoiceFonts.nastaliq(context).let { if (bold) InvoiceFonts.bold(it) else it }
            hasArabic(text) -> if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            bold && size >= 100f -> Typeface.create(InvoiceFonts.playfairDisplay(context), Typeface.BOLD)
            bold -> InvoiceFonts.manropeBold(context)
            else -> InvoiceFonts.manrope(context)
        }
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf; textSize = size; color = colour; textLocale = locale
        }
    }

    /**
     * A greeting's display face: Aref Ruqaa calligraphy for Arabic-script text
     * whose every letter it has (عید مبارک, رمضان مبارک, شکریہ — checked against
     * the font file), else what [textPaint] gives. Latin greetings get Playfair.
     */
    fun greetingPaint(context: Context, text: String, size: Float, colour: Int, locale: Locale, urdu: Boolean): TextPaint {
        if (hasArabic(text)) {
            if (text.all { it.isWhitespace() || it in RUQAA }) return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = InvoiceFonts.arefRuqaa(context); textSize = size; color = colour; textLocale = locale
            }
            return textPaint(context, text, size, colour, true, locale, urdu)
        }
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(InvoiceFonts.playfairDisplay(context), Typeface.BOLD)
            textSize = size; color = colour; textLocale = locale
        }
    }

    /**
     * Every character aref_ruqaa_bold.ttf draws in Arabic (U+0600–06FF) and
     * ASCII, read from its cmap (11 Oct). Paint.hasGlyph cannot answer this:
     * it counts the phone's fallback fonts too.
     */
    private val RUQAA: Set<Char> = "\u060C\u061B\u061F\u0621\u0622\u0623\u0624\u0625\u0626\u0627\u0628\u0629\u062A\u062B\u062C\u062D\u062E\u062F\u0630\u0631\u0632\u0633\u0634\u0635\u0636\u0637\u0638\u0639\u063A\u0640\u0641\u0642\u0643\u0644\u0645\u0646\u0647\u0648\u0649\u064A\u064B\u064C\u064D\u064E\u064F\u0650\u0651\u0652\u0653\u0654\u0655\u0656\u0657\u0658\u065A\u0660\u0661\u0662\u0663\u0664\u0665\u0666\u0667\u0668\u0669\u066A\u066E\u066F\u0670\u0671\u0674\u0679\u067E\u0686\u0688\u068E\u0691\u0695\u0698\u06A0\u06A1\u06A4\u06A9\u06AC\u06AF\u06B5\u06BA\u06BB\u06BD\u06BE\u06C0\u06C1\u06C6\u06CC\u06CE\u06CF\u06D2\u06D3\u06D4\u06D5\u06E1\u06F0\u06F1\u06F2\u06F3\u06F4\u06F5\u06F6\u06F7\u06F8\u06F9\u0020\u0021\u0023\u0025\u0026\u0027\u0028\u0029\u002A\u002B\u002C\u002D\u002E\u002F\u0030\u0031\u0032\u0033\u0034\u0035\u0036\u0037\u0038\u0039\u003A\u003B\u003C\u003D\u003E\u003F\u0040\u0041\u0042\u0043\u0044\u0045\u0046\u0047\u0048\u0049\u004A\u004B\u004C\u004D\u004E\u004F\u0050\u0051\u0052\u0053\u0054\u0055\u0056\u0057\u0058\u0059\u005A\u005B\u005D\u005E\u005F\u0060\u0061\u0062\u0063\u0064\u0065\u0066\u0067\u0068\u0069\u006A\u006B\u006C\u006D\u006E\u006F\u0070\u0071\u0072\u0073\u0074\u0075\u0076\u0077\u0078\u0079\u007A\u007B\u007C\u007D\u007E".toSet()

    /** Shrink [p] until [text] is no wider than [width], not below [floor]. */
    fun fitWidth(p: Paint, text: String, width: Float, floor: Float = 22f) {
        while (p.measureText(text) > width && p.textSize > floor) p.textSize -= 2f
    }

    /**
     * Draw one line so its INK is centred on [cy]. Nastaliq's line box is far
     * taller than its letters, so centring the box would set Urdu visibly low.
     */
    fun inkLine(c: Canvas, text: String, p: Paint, x: Float, cy: Float) {
        c.drawText(text, x, inkBaseline(text, p, cy), p)
    }

    fun inkBaseline(text: String, p: Paint, cy: Float): Float {
        val b = Rect()
        p.getTextBounds(text, 0, text.length, b)
        return cy - (b.top + b.bottom) / 2f
    }

    /** Half the height of [text]'s own ink in [p]: what a row centred by [inkLine] reaches above and below its centre. */
    fun inkHalf(text: String, p: Paint): Float {
        val b = Rect()
        p.getTextBounds(text, 0, text.length, b)
        return (b.bottom - b.top) / 2f
    }

    /** Shrink [p] until [text]'s ink is no taller than [height], for a line in a band of its own (a tag, a table's row). */
    fun fitInk(p: Paint, text: String, height: Float, floor: Float = 20f) {
        while (2f * inkHalf(text, p) > height && p.textSize > floor) p.textSize -= 1f
    }

    /**
     * Lay rows out by [place] with the shop's name as it is, then, while they do not all find room ([fits]), with the name a
     * step smaller each time, never under [floor] of the size it began with (BC-2870).
     */
    fun <T> nameThatFits(np: Paint, place: () -> T, floor: Float = NAME_FLOOR, fits: (T) -> Boolean): T {
        val least = np.textSize * floor
        var made = place()
        while (!fits(made) && np.textSize - 2f >= least) { np.textSize -= 2f; made = place() }
        return made
    }

    private const val NAME_FLOOR = 0.6f

    /** Shrink [p] until [text], centred in a seal, keeps inside a circle of [radius]: "گجر" is not wide but taller than the ring. */
    fun fitCircle(p: Paint, text: String, radius: Float, floor: Float = 10f) {
        val b = Rect()
        while (p.textSize > floor) {
            p.getTextBounds(text, 0, text.length, b)
            val w = (b.right - b.left) / 2f
            val h = (b.bottom - b.top) / 2f
            if (w * w + h * h <= radius * radius) return
            p.textSize -= 2f
        }
    }

    fun block(text: String, p: TextPaint, width: Int, rtl: Boolean, spacing: Float = 1.05f,
              align: Layout.Alignment = Layout.Alignment.ALIGN_CENTER): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, p, max(1, width))
            .setAlignment(align)
            .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .setIncludePad(false)
            .setLineSpacing(0f, spacing)
            .build()

    /**
     * [made], set again in the narrowest box that keeps its number of lines, so a heading of two lines does not end
     * in one orphan word ("our shop is now at its new" / "place"). The layout is [StaticLayout.width] wide: the caller
     * puts it against the reading side's edge (or in the middle) of the room it had.
     */
    fun balanced(made: StaticLayout, text: String, p: TextPaint, rtl: Boolean, spacing: Float,
                 align: Layout.Alignment): StaticLayout {
        if (made.lineCount < 2) return made
        var best = made
        var w = made.width
        while (w > made.width * 0.55f) {
            w -= max(8, made.width / 40)
            val l = block(text, p, w, rtl, spacing, align)
            if (l.lineCount != made.lineCount) break
            best = l
        }
        return best
    }

    /**
     * A wrapped block shrunk until it is at most [maxLines] lines. Still longer at [floor], it keeps what fits those
     * lines and ends in an ellipsis, and [onCut] is told (22 Dec 2026): it used to run on over whatever stood below.
     */
    fun fitBlock(text: String, p: TextPaint, width: Int, rtl: Boolean, maxLines: Int, floor: Float,
                 spacing: Float = 1.05f, onCut: () -> Unit = {}): StaticLayout {
        var l = block(text, p, width, rtl, spacing)
        while (l.lineCount > maxLines && p.textSize > floor) {
            p.textSize -= 2f
            l = block(text, p, width, rtl, spacing)
        }
        if (l.lineCount <= maxLines) return l
        onCut()
        var fits = 0
        var tooLong = text.length
        while (tooLong - fits > 1) {
            val mid = (fits + tooLong) / 2
            if (block(shortened(text, mid), p, width, rtl, spacing).lineCount <= maxLines) fits = mid else tooLong = mid
        }
        return block(shortened(text, fits), p, width, rtl, spacing)
    }

    /** The first [n] letters of [text] and an ellipsis: back to a whole word where one is near, never half an emoji. */
    fun shortened(text: String, n: Int): String {
        var end = n.coerceIn(0, text.length)
        if (end in 1 until text.length && text[end - 1].isHighSurrogate()) end--
        val space = text.lastIndexOf(' ', end)
        if (end < text.length && space > 0 && space > end - 12) end = space
        return text.substring(0, end).trimEnd() + "\u2026"
    }

    fun put(c: Canvas, l: StaticLayout, x: Float, top: Float) {
        c.save(); c.translate(x, top); l.draw(c); c.restore()
    }

    /** Gold foil across a band from [top] to [bottom]. */
    fun foil(top: Float, bottom: Float, light: Int = GOLD_PALE, mid: Int = GOLD, dark: Int = GOLD_DEEP): Shader =
        LinearGradient(0f, top, 0f, bottom, intArrayOf(light, mid, dark), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)

    /**
     * A greeting in gold foil, one line centred on [cy] (two if it must wrap, each its own run of foil and neither a
     * lone word), shrunk to fit [width]. Returns the paint it used and what the live
     * preview sweeps a glint across.
     */
    fun foilHeadline(page: Page, text: String, start: Float, floor: Float, cy: Float, width: Float = 960f,
                     greeting: Boolean = true, shadow: Int = 0x80000000.toInt(),
                     light: Int = GOLD_PALE, mid: Int = GOLD, dark: Int = GOLD_DEEP, maxInk: Float = 0f): Pair<TextPaint, PosterMotion.Glint> {
        val head = text.ifBlank { " " }
        val p = if (greeting) greetingPaint(page.context, head, start, mid, page.locale, page.urdu)
            else textPaint(page.context, head, start, mid, true, page.locale, page.urdu)
        p.textAlign = Paint.Align.CENTER
        fitWidth(p, head, width, floor)
        // A line of its own above: a tall stroke (the گ and ک of Nastaliq) must not climb into it.
        if (maxInk > 0f) fitInk(p, head, maxInk, floor)
        val c = page.c
        if (p.measureText(head) <= width) {
            val b = Rect(); p.getTextBounds(head, 0, head.length, b)
            val base = cy - (b.top + b.bottom) / 2f
            p.shader = foil(base + b.top, base + b.bottom, light, mid, dark)
            p.setShadowLayer(30f, 0f, 12f, shadow)
            tightMark(head, p, b)?.let { (word, wordX, markX) ->
                // The mark of exclamation drawn by itself, close to its word.
                p.textAlign = Paint.Align.LEFT
                c.drawText("!", markX, base, p)
                c.drawText(word, wordX, base, p)
                p.setShadowLayer(0f, 0f, 0f, 0)
                val wb = Rect(); p.getTextBounds(word, 0, word.length, wb)
                return p to PosterMotion.Glint(RectF(wordX + wb.left, base + b.top, wordX + wb.right, base + b.bottom), word, TextPaint(p), wordX, base, null)
            }
            c.drawText(head, W / 2, base, p)
            p.setShadowLayer(0f, 0f, 0f, 0)
            return p to PosterMotion.Glint(RectF(W / 2 - p.measureText(head) / 2, base + b.top, W / 2 + p.measureText(head) / 2, base + b.bottom),
                head, TextPaint(p), W / 2, base, null)
        }
        p.textAlign = Paint.Align.LEFT
        // Two lines and no more (BC-3256): a 60-letter heading took three at its smallest size and ran through what stood under it.
        val made = fitBlock(head, p, width.toInt(), page.rtl, 2, min(floor, HEAD_TWO_LINES), 1.0f) { page.titleCut = true }
        val lines = balanced(made, head, p, page.rtl, 1.0f, Layout.Alignment.ALIGN_CENTER)
        val said = lines.text.toString()
        // Two tall lines under a line of their own above: smaller, until their ink keeps out of it.
        var l = lines
        if (maxInk > 0f) {
            fun ink(): Float { val i = Rect(); p.getTextBounds(said, 0, said.length, i); return l.getLineBaseline(l.lineCount - 1) - l.getLineBaseline(0) + (i.bottom - i.top).toFloat() }
            while (ink() > maxInk + TWO_LINE_LEAN && p.textSize > HEAD_TWO_LINES) {
                p.textSize -= 2f
                l = balanced(block(said, p, width.toInt(), page.rtl, 1.0f), said, p, page.rtl, 1.0f, Layout.Alignment.ALIGN_CENTER)
            }
        }
        val top = cy - l.height / 2f
        // The block is drawn from its own top, so the foil is measured from there, once over each line's ink. It was laid over
        // the picture's rows instead: both lines fell before its start and came out plain (BC-2875).
        val b = Rect(); p.getTextBounds(said, 0, said.length, b)
        val pitch = if (l.lineCount > 1) (l.getLineBaseline(1) - l.getLineBaseline(0)).toFloat() else l.height.toFloat()
        val inked = min(0.98f, (b.bottom - b.top) / pitch)
        val from = l.getLineBaseline(0) + b.top.toFloat()
        p.shader = LinearGradient(0f, from, 0f, from + pitch, intArrayOf(light, mid, dark, dark),
            floatArrayOf(0f, 0.45f * inked, inked, 1f), Shader.TileMode.REPEAT)
        p.setShadowLayer(30f, 0f, 12f, shadow)
        val x = (W - l.width) / 2
        put(c, l, x, top)
        p.setShadowLayer(0f, 0f, 0f, 0)
        return p to PosterMotion.Glint(RectF(x, top, x + l.width, top + l.height), said, TextPaint(p), x, top, l)
    }

    /** The smallest a two-line heading is set, and how far past a one-line heading's band its two lines may reach. */
    private const val HEAD_TWO_LINES = 48f
    private const val TWO_LINE_LEAN = 24f

    /**
     * An Arabic-script headline that ends in "!": Nastaliq and Ruqaa leave as much as a letter's width before it, so it read
     * as a word of its own (BC-2874). The word without it, and where the word and the mark start (from the left) so that the
     * two stand close and the whole is centred; null when the font already sets it close. [all] is the ink of the whole line.
     */
    private fun tightMark(head: String, p: Paint, all: Rect): Triple<String, Float, Float>? {
        if (!hasArabic(head) || !head.endsWith("!")) return null
        val word = head.dropLast(1).trimEnd()
        if (word.isEmpty()) return null
        val w = Rect(); p.getTextBounds(word, 0, word.length, w)
        val m = Rect(); p.getTextBounds("!", 0, 1, m)
        val wordW = w.right - w.left
        val markW = m.right - m.left
        if (all.right - all.left - wordW - markW <= p.textSize * 0.16f) return null
        val gap = p.textSize * 0.12f
        val left = (W - (markW + gap + wordW)) / 2f
        return Triple(word, left + markW + gap - w.left, left - m.left)
    }

    /** A small line between two gold hairlines, centred on [cy]. */
    fun kicker(page: Page, text: String, cy: Float, colour: Int = GOLD, size: Float = 33f, spaced: Boolean = true) {
        val p = textPaint(page.context, text, if (page.urdu) size + 6f else size, colour, true, page.locale, page.urdu)
        p.textAlign = Paint.Align.CENTER
        if (!page.urdu && spaced && canTrack(text)) p.letterSpacing = 0.4f
        fitWidth(p, text, 760f)
        inkLine(page.c, text, p, W / 2, cy)
        val kw = p.measureText(text) / 2 + 36f
        val hair = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 3f }
        val clear = colour and 0x00FFFFFF
        hair.shader = LinearGradient(W / 2 - kw - 110f, 0f, W / 2 - kw, 0f, clear, colour, Shader.TileMode.CLAMP)
        page.c.drawLine(W / 2 - kw - 110f, cy, W / 2 - kw, cy, hair)
        hair.shader = LinearGradient(W / 2 + kw, 0f, W / 2 + kw + 110f, 0f, colour, clear, Shader.TileMode.CLAMP)
        page.c.drawLine(W / 2 + kw, cy, W / 2 + kw + 110f, cy, hair)
    }

    /** Frosted glass: a faint fill, a lighter top edge and a gold hairline. */
    fun glass(c: Canvas, r: RectF, radius: Float = 66f, fill: Int = 0x1AFFFFFF, edge: Int = 0x59F3CF6A) {
        val f = Paint(Paint.ANTI_ALIAS_FLAG)
        f.shader = LinearGradient(r.left, r.top, r.right, r.bottom, intArrayOf(fill, fill and 0x00FFFFFF or 0x08000000), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(r, radius, radius, f)
        val e = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = edge }
        c.drawRoundRect(r, radius, radius, e)
    }

    /** The shop's round seal: its logo, or its initials, inside a gold ring. */
    fun seal(context: Context, c: Canvas, cx: Float, cy: Float, r: Float, name: String, logo: Bitmap?,
             inner: Int = 0xFF1E6B4A.toInt(), innerDark: Int = 0xFF08301C.toInt(), ink: Int = GOLD) {
        val ring = Paint(Paint.ANTI_ALIAS_FLAG)
        ring.shader = LinearGradient(cx - r, cy - r, cx + r, cy + r,
            intArrayOf(0xFFFFF1C1.toInt(), 0xFFC8962B.toInt(), 0xFFF7DC8C.toInt()), null, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, ring)
        val disc = Paint(Paint.ANTI_ALIAS_FLAG)
        disc.shader = RadialGradient(cx - r * 0.3f, cy - r * 0.4f, r * 1.3f, inner, innerDark, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r - r * 0.09f, disc)
        if (logo != null) {
            val rr = r - r * 0.17f
            val clip = Path().apply { addCircle(cx, cy, rr, Path.Direction.CW) }
            c.save(); c.clipPath(clip)
            val s = (2 * rr) / min(logo.width, logo.height)
            val w = logo.width * s; val h = logo.height * s
            c.drawBitmap(logo, null, RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2), Paint(Paint.FILTER_BITMAP_FLAG))
            c.restore()
            return
        }
        val initials = initials(name)
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (hasArabic(initials)) InvoiceFonts.bold(InvoiceFonts.nastaliq(context))
                else Typeface.create(InvoiceFonts.playfairDisplay(context), Typeface.BOLD)
            textSize = r * 0.72f; color = ink; textAlign = Paint.Align.CENTER
        }
        fitWidth(p, initials, r * 1.5f, 10f)
        fitCircle(p, initials, r * 0.8f)
        inkLine(c, initials, p, cx, cy)
    }

    /** Seal and name at the top, on the reading side (or centred), with the trade line under the name. */
    fun header(page: Page, top: Float = 66f, sealSize: Float = 138f, centred: Boolean = false, tradeLine: String? = null,
               nameColour: Int = 0xFFFFFFFF.toInt(), sub: Int = 0xB3F6EBD0.toInt(),
               inner: Int = 0xFF1E6B4A.toInt(), innerDark: Int = 0xFF08301C.toInt()) {
        val c = page.c
        val name = page.shopName
        val np = textPaint(page.context, name, if (page.urdu) 51f else 48f, nameColour, true, page.locale, page.urdu)
        fitWidth(np, name, if (centred) 640f else 560f)
        val sealCy = top + sealSize / 2
        if (centred) {
            val gap = 26f
            val total = sealSize + gap + np.measureText(name)
            val start = (W - total) / 2
            val sealCx = if (page.rtl) start + total - sealSize / 2 else start + sealSize / 2
            seal(page.context, c, sealCx, sealCy, sealSize / 2, name, page.logo, inner, innerDark)
            np.textAlign = if (page.rtl) Paint.Align.RIGHT else Paint.Align.LEFT
            val nx = if (page.rtl) sealCx - sealSize / 2 - gap else sealCx + sealSize / 2 + gap
            inkLine(c, name, np, nx, sealCy)
            return
        }
        val sealCx = if (page.rtl) W - 66f - sealSize / 2 else 66f + sealSize / 2
        seal(page.context, c, sealCx, sealCy, sealSize / 2, name, page.logo, inner, innerDark)
        val nameX = if (page.rtl) sealCx - sealSize / 2 - 30f else sealCx + sealSize / 2 + 30f
        np.textAlign = if (page.rtl) Paint.Align.RIGHT else Paint.Align.LEFT
        if (tradeLine.isNullOrBlank()) {
            inkLine(c, name, np, nameX, sealCy)
            return
        }
        inkLine(c, name, np, nameX, sealCy - 24f)
        val tp = textPaint(page.context, tradeLine, 31f, sub, false, page.locale, page.urdu)
        tp.textAlign = np.textAlign
        fitWidth(tp, tradeLine, 560f)
        inkLine(c, tradeLine, tp, nameX, sealCy + 34f)
    }

    /**
     * The sign-off at the foot: the seal beside "from" over the shop's name,
     * centred, with the phone under it in 0–9, each where [plan] puts it.
     */
    private fun signOff(page: Page, from: String, plan: PosterFoot.Plan, np: TextPaint, fp: TextPaint,
                        phoneColour: Int, inner: Int, innerDark: Int) {
        val c = page.c
        val name = page.shopName
        val sealSize = plan.sealSize
        val textW = max(np.measureText(name), fp.measureText(from))
        val gap = 30f
        val total = sealSize + gap + textW
        val start = (W - total) / 2
        val sealCx = if (page.rtl) start + total - sealSize / 2 else start + sealSize / 2
        seal(page.context, c, sealCx, plan.cy, sealSize / 2, name, page.logo, inner, innerDark)
        val align = if (page.rtl) Paint.Align.RIGHT else Paint.Align.LEFT
        val tx = if (page.rtl) sealCx - sealSize / 2 - gap else sealCx + sealSize / 2 + gap
        np.textAlign = align; fp.textAlign = align
        inkLine(c, from, fp, tx, plan.fromCy)
        inkLine(c, name, np, tx, plan.nameCy)
        contactRow(page, plan.phoneCy, phoneColour)
    }

    /**
     * The numbers as one line of text, centred under a sign-off (the Eid, Ramazan, Jumu'ah and 14 August foot, the Adha
     * column, the Thank-you card). One call number is as it always was: the digits and nothing else. A WhatsApp number
     * brings the marks (a handset, a chat bubble) so the two can be told apart; two numbers share the line, shrunk
     * together until both fit in [maxWidth], the call number first on the reading side.
     */
    fun contactRow(page: Page, cy: Float, colour: Int, size: Float = 36f, maxWidth: Float = 940f) {
        val items = page.contact.items
        if (items.isEmpty()) return
        val c = page.c
        fun paint(sz: Float) = contactPaint(page, sz, colour)
        if (items.size == 1 && items[0].kind == PosterContact.Kind.CALL) {
            val p = paint(size)
            p.textAlign = Paint.Align.CENTER
            inkLine(c, items[0].number, p, W / 2, cy)
            return
        }
        var sz = size
        var ps = items.map { paint(sz) }
        fun total(): Float = items.indices.sumOf { (CONTACT_MARK * sz / 36f + CONTACT_GAP * sz / 36f + ps[it].measureText(items[it].number)).toDouble() }.toFloat() +
            (items.size - 1) * CONTACT_BETWEEN * sz / 36f
        while (total() > maxWidth && sz > 26f) { sz -= 2f; ps = items.map { paint(sz) } }
        val k = sz / 36f
        val mark = CONTACT_MARK * k
        val gap = CONTACT_GAP * k
        val between = CONTACT_BETWEEN * k
        // Reading order: the first item on the reading side, from the right on an Urdu poster.
        var x = if (page.rtl) W / 2 + total() / 2 else W / 2 - total() / 2
        for ((i, item) in items.withIndex()) {
            val w = mark + gap + ps[i].measureText(item.number)
            val left = if (page.rtl) x - w else x
            val markCx = if (page.rtl) left + w - mark / 2 else left + mark / 2
            val textX = if (page.rtl) left else left + mark + gap
            when (item.kind) {
                PosterContact.Kind.CALL -> PosterGlyphs.call(c, markCx, cy, mark, colour)
                PosterContact.Kind.WHATSAPP -> PosterGlyphs.chatLine(c, markCx, cy, mark * 1.1f, colour)
            }
            inkLine(c, item.number, ps[i], textX, cy)
            x = if (page.rtl) x - w - between else x + w + between
        }
    }

    private fun contactPaint(page: Page, size: Float, colour: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(InvoiceFonts.sora(page.context), Typeface.BOLD)
        textSize = size; color = colour; textAlign = Paint.Align.LEFT; letterSpacing = 0.14f
    }

    /** Half the height of [contactRow]: its digits, or the chat bubble beside them when there is one; 0 with no number. */
    private fun contactHalf(page: Page, size: Float = 36f): Float {
        val items = page.contact.items
        val digits = items.maxOfOrNull { inkHalf(it.number, contactPaint(page, size, 0)) } ?: return 0f
        return if (items.size == 1 && items[0].kind == PosterContact.Kind.CALL) digits else max(digits, CONTACT_MARK * 0.55f)
    }

    /** The ink of a foot's rows as this page will draw them; [np] and [fp] the paints of the name and of "from" (null: no such line). */
    fun footInk(page: Page, np: Paint, from: String = "", fp: Paint? = null): PosterFoot.Ink {
        val rows = addressPlan(page, 0)
        return PosterFoot.Ink(inkHalf(page.shopName, np), if (fp == null) 0f else inkHalf(from, fp), contactHalf(page),
            rows?.first ?: 0f, rows?.last ?: 0f)
    }

    // The marks and gaps of a contact row at the usual 36 sized text (scaled with the text when a row must shrink).
    private const val CONTACT_MARK = 34f
    private const val CONTACT_GAP = 12f
    private const val CONTACT_BETWEEN = 60f

    /**
     * The whole foot as one block (13 Nov 2026, see [PosterFoot]): the sign-off, the phone under it, the address and
     * the email, and the app's mark. [cy] and [sealSize] are where the design wants the seal row; it stands there
     * unless the rows under it need the room, and then it is lifted (never above [topLimit], the lowest the art
     * above reaches plus its margin) and, if it must, made smaller. No row can overlap another.
     */
    fun foot(page: Page, from: String, cy: Float, topLimit: Float = 0f, nameColour: Int = GOLD,
             fromColour: Int = 0xFF9FE3D6.toInt(), phoneColour: Int = 0xB3F6EBD0.toInt(),
             addressColour: Int = 0xB3F6EBD0.toInt(), markColour: Int = 0x66F6EBD0,
             inner: Int = 0xFF157A72.toInt(), innerDark: Int = 0xFF04211F.toInt(), sealSize: Float = 138f) {
        val np = textPaint(page.context, page.shopName, if (page.urdu) 54f else 52f, nameColour, true, page.locale, page.urdu)
        fitWidth(np, page.shopName, 620f)
        val fp = textPaint(page.context, from, if (page.urdu) 33f else 32f, fromColour, false, page.locale, page.urdu)
        if (!page.urdu && !hasArabic(from)) fp.typeface = Typeface.create(InvoiceFonts.playfairDisplay(page.context), Typeface.ITALIC)
        fun plan(withMark: Boolean) = PosterFoot.plan(cy, sealSize, page.contact.any, addressLines(page), withMark, topLimit,
            addressPitch(page), footInk(page, np, from, fp))
        // The app's mark is the least important row: when there is no room for all, it is left out before the shop's own name
        // is made smaller.
        val withMark = page.mark != null && plan(true).fits
        val plan = nameThatFits(np, { plan(withMark) }) { it.fits }
        signOff(page, from, plan, np, fp, phoneColour, inner, innerDark)
        address(page, plan.addressCy, addressColour)
        if (withMark) mark(page, markColour, plan.markCy, under = plan.addressCy)
    }

    /**
     * The call button (12 Oct, redrawn): a gold pill, a coloured disc ringed in light with the standard filled call
     * mark, the number in 0-9, and, when the number is on WhatsApp, a chat mark at the pill's other end. With a
     * WhatsApp number of its own (13 Nov) the one pill becomes two slimmer ones in the same place, the call number over
     * the WhatsApp number, each disc with its own mark (a handset, a chat bubble); a WhatsApp number alone is one
     * pill with the chat mark in its disc. Nothing when the poster shows no number.
     */
    fun phonePill(page: Page, pill: RectF, disc: Int = 0xFF1E6B4A.toInt(), discDark: Int = 0xFF062418.toInt(),
                  glyph: Int = 0xFFFFFFFF.toInt(), size: Float = 69f) {
        val items = page.contact.items
        if (items.isEmpty()) return
        if (items.size == 1) {
            numberPill(page, pill, items[0], page.contact.chatMark, disc, discDark, glyph, size, slim = false)
            return
        }
        val h = (pill.height() - PILL_GAP) / 2f
        numberPill(page, RectF(pill.left, pill.top, pill.right, pill.top + h), items[0], false, disc, discDark, glyph,
            size * SLIM_TEXT, slim = true)
        numberPill(page, RectF(pill.left, pill.bottom - h, pill.right, pill.bottom), items[1], false, disc, discDark, glyph,
            size * SLIM_TEXT, slim = true)
    }

    /** The space between the two pills of a call and a WhatsApp number, and how much smaller their numbers are set. */
    private const val PILL_GAP = 14f
    private const val SLIM_TEXT = 0.68f

    /** One gold pill for one number: [chatMark] adds the chat mark at its other end, [slim] is the half-height one of a pair. */
    private fun numberPill(page: Page, pill: RectF, item: PosterContact.Item, chatMark: Boolean, disc: Int, discDark: Int,
                           glyph: Int, size: Float, slim: Boolean) {
        val c = page.c
        val gold = Paint(Paint.ANTI_ALIAS_FLAG)
        gold.shader = LinearGradient(0f, pill.top, 0f, pill.bottom,
            intArrayOf(0xFFFBE6A2.toInt(), 0xFFE2B44C.toInt(), 0xFFB98322.toInt()), floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP)
        if (slim) gold.setShadowLayer(26f, 0f, 16f, 0x66000000) else gold.setShadowLayer(42f, 0f, 30f, 0x80000000.toInt())
        val r = pill.height() / 2
        c.drawRoundRect(pill, r, r, gold)
        // A fine light edge along the pill's top: it reads as metal, not paint.
        c.drawRoundRect(RectF(pill.left + 3f, pill.top + 3f, pill.right - 3f, pill.bottom - 3f), r - 3f, r - 3f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = 0x66FFFFFF })
        val dr = r - if (slim) 10f else 18f
        val icx = if (page.rtl) pill.right - (if (slim) 10f else 18f) - dr else pill.left + (if (slim) 10f else 18f) + dr
        val cy = pill.centerY()
        val d = Paint(Paint.ANTI_ALIAS_FLAG)
        d.shader = RadialGradient(icx - dr * 0.35f, cy - dr * 0.35f, dr * 1.4f, disc, discDark, Shader.TileMode.CLAMP)
        d.setShadowLayer(if (slim) 6f else 10f, 0f, if (slim) 3f else 4f, 0x55000000)
        c.drawCircle(icx, cy, dr, d)
        c.drawCircle(icx, cy, dr - if (slim) 5f else 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = 0x59FFFFFF })
        when (item.kind) {
            PosterContact.Kind.CALL -> PosterGlyphs.call(c, icx, cy, dr * 1.05f, glyph)
            PosterContact.Kind.WHATSAPP -> PosterGlyphs.chat(c, icx, cy, dr * 1.35f, glyph, disc)
        }
        // The chat mark, at the other end (the one call number that is also on WhatsApp).
        var chatRoom = 0f
        if (chatMark) {
            val br = r * 0.40f
            val bcx = if (page.rtl) pill.left + 34f + br else pill.right - 34f - br
            PosterGlyphs.chat(c, bcx, cy, br * 2.1f, discDark, 0xFFF3CF6A.toInt())
            chatRoom = br * 2 + 34f
        }
        val pp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(InvoiceFonts.sora(page.context), Typeface.BOLD)
            textSize = size; color = 0xFF1F1505.toInt(); textAlign = Paint.Align.CENTER; letterSpacing = 0.02f
        }
        val pad = if (slim) 22f else 30f
        val textLeft = if (page.rtl) pill.left + pad + chatRoom else icx + dr + (if (slim) 18f else 24f)
        val textRight = if (page.rtl) icx - dr - (if (slim) 18f else 24f) else pill.right - pad - chatRoom
        fitWidth(pp, item.number, textRight - textLeft, floor = if (slim) 30f else 40f)
        inkLine(c, item.number, pp, (textLeft + textRight) / 2, cy)
    }

    // The address and the email: the plan says how they stand, so the foot can ask how tall they are before drawing.
    private const val ADDRESS_ICON = 40f
    private const val ADDRESS_ICON_GAP = 14f
    private const val ADDRESS_BETWEEN = 54f

    /** One row of the address and the email: its mark (0 a pin, 1 an envelope, 2 none: an address going on), its words, their paint. */
    private class ContactRow(val kind: Int, val text: String, val paint: TextPaint)

    /**
     * How the address and the email stand: side by side on one line ([oneLine]), or in [lines] rows, one under the other.
     * [pitch] is the distance from a row to the next, [first] and [last] half the height of the first and the last row as
     * drawn. An address written in Arabic script (Nastaliq) has tails and stacked marks that reach into the row under it at
     * the Latin pitch of 48 (13 Nov proofs), so it has 58.
     */
    private class AddressPlan(val rows: List<ContactRow>, val oneLine: Boolean, val first: Float,
                              val last: Float = first, val pitch: Float = PosterFoot.LINE) {
        val lines: Int get() = if (oneLine) 1 else rows.size
    }

    private fun addressPaint(page: Page, text: String, size: Float, colour: Int): TextPaint {
        val p = if (hasArabic(text)) textPaint(page.context, text, size, colour, false, page.locale, page.urdu)
            else textPaint(page.context, text, size, colour, false, Locale.ENGLISH, false)
        p.textAlign = Paint.Align.LEFT
        return p
    }

    private fun addressWidth(text: String, p: TextPaint) = ADDRESS_ICON + ADDRESS_ICON_GAP + p.measureText(text)

    /** One line when the address and the email fit 900 wide at 30 or more, else a row each; null when neither is shown. */
    private fun addressPlan(page: Page, colour: Int): AddressPlan? {
        val a = page.address?.replace(SPACES, " ")?.trim()?.takeIf { it.isNotEmpty() }
        val e = page.email?.trim()?.takeIf { it.isNotEmpty() }
        if (a == null && e == null) return null
        fun half(r: ContactRow) = max(ADDRESS_ICON / 2f, inkHalf(r.text, r.paint))
        if (a != null && e != null) {
            var size = if (page.urdu) 38f else 36f
            while (size >= 30f) {
                val pair = listOf(ContactRow(0, a, addressPaint(page, a, size, colour)), ContactRow(1, e, addressPaint(page, e, size, colour)))
                val total = addressWidth(a, pair[0].paint) + ADDRESS_BETWEEN + addressWidth(e, pair[1].paint)
                if (total <= 900f) return AddressPlan(pair, true, max(half(pair[0]), half(pair[1])))
                size -= 2f
            }
        }
        val alone = a == null || e == null
        val rows = listOfNotNull(a?.let { 0 to it }, e?.let { 1 to it }).flatMap { (kind, text) -> contactRows(page, kind, text, alone, colour) }
        if (rows.size == 1) return AddressPlan(rows, false, half(rows[0]))
        val pitch = rows.zipWithNext { x, y ->
            max(if (hasArabic(x.text)) PosterFoot.LINE_ARABIC else PosterFoot.LINE, half(x) + PosterFoot.AIR_FROM + half(y))
        }.max()
        return AddressPlan(rows, false, half(rows.first()), half(rows.last()), pitch)
    }

    /**
     * The address or the email in a row of its own ([alone]: the only one), or in two when it is still too wide at the
     * smallest size (BC-3255: a 99-letter address ran off both sides of the picture, its pin with it). Only what two rows at
     * [ROW_LEAST] cannot hold ends in dots, and the page is told.
     */
    private fun contactRows(page: Page, kind: Int, text: String, alone: Boolean, colour: Int): List<ContactRow> {
        val p = addressPaint(page, text, if (alone) (if (page.urdu) 39f else 38f) else if (page.urdu && hasArabic(text)) 36f else 33f, colour)
        val room = (if (alone) 860f else 900f) - ADDRESS_ICON - ADDRESS_ICON_GAP
        fitWidth(p, text, room, floor = if (alone) 26f else 24f)
        if (p.measureText(text) <= room) return listOf(ContactRow(kind, text, p))
        val wide = ROW_WIDEST - ADDRESS_ICON - ADDRESS_ICON_GAP
        val two = addressPaint(page, text, 32f, colour)
        // Broken where the two rows come out nearest in width, after a word; an email or one endless word in its middle.
        val breaks = text.indices.filter { text[it] == ' ' }.ifEmpty { listOf(text.length / 2) }
        val at = breaks.minByOrNull { max(two.measureText(text.substring(0, it).trim()), two.measureText(text.substring(it).trim())) } ?: (text.length / 2)
        val parts = listOf(text.substring(0, at).trim(), text.substring(at).trim())
        for (part in parts) fitWidth(two, part, wide, floor = ROW_LEAST)
        return parts.mapIndexed { i, part ->
            var said = part
            if (two.measureText(part) > wide) {
                page.addressCut = true
                var n = part.length
                while (n > 1 && two.measureText(shortened(part, n - 1)) > wide) n--
                said = shortened(part, n - 1)
            }
            ContactRow(if (i == 0) kind else 2, said, TextPaint(two))
        }
    }

    private val SPACES = Regex("\\s+")

    /** The widest a row of a two-row address may be, its mark included, and its smallest letters. */
    private const val ROW_WIDEST = 984f
    private const val ROW_LEAST = 22f

    /** How many rows [address] draws for this page: 0 with neither an address nor an email, else 1 to 3. */
    fun addressLines(page: Page): Int = addressPlan(page, 0)?.lines ?: 0

    /** The distance between the rows of [address], when there are several (see [AddressPlan]). */
    fun addressPitch(page: Page): Float = addressPlan(page, 0)?.pitch ?: PosterFoot.LINE

    /**
     * The address and the email under the call button, each with its mark: on one line when both fit, else the address over
     * the email. Nothing is drawn for what the owner left out.
     */
    fun address(page: Page, cy: Float, colour: Int = 0xD9F6EBD0.toInt(), pin: Int = GOLD) {
        val plan = addressPlan(page, colour) ?: return
        if (plan.oneLine) {
            val total = addressWidth(plan.rows[0].text, plan.rows[0].paint) + ADDRESS_BETWEEN + addressWidth(plan.rows[1].text, plan.rows[1].paint)
            // Reading order: the address first, from the right on an Urdu poster.
            var x = if (page.rtl) W / 2 + total / 2 else W / 2 - total / 2
            for (row in plan.rows) {
                val w = addressWidth(row.text, row.paint)
                val left = if (page.rtl) x - w else x
                contactItem(page, row.kind, row.text, row.paint, left, cy, ADDRESS_ICON, ADDRESS_ICON_GAP, pin)
                x = if (page.rtl) x - w - ADDRESS_BETWEEN else x + w + ADDRESS_BETWEEN
            }
            return
        }
        val icon = if (plan.rows.size == 1) ADDRESS_ICON else ADDRESS_ICON * 0.9f
        // Three rows (a two-row address and an email) may be more than the design kept room for: they move up, never off the picture.
        val from = if (plan.rows.size < 3) cy else min(cy, H - 12f - plan.last - (plan.rows.size - 1) * plan.pitch)
        for ((i, row) in plan.rows.withIndex()) {
            val y = from + i * plan.pitch
            if (row.kind == 2) { inkLine(page.c, row.text, row.paint, W / 2 - row.paint.measureText(row.text) / 2, y); continue }
            contactItem(page, row.kind, row.text, row.paint, W / 2 - addressWidth(row.text, row.paint) / 2, y, icon, ADDRESS_ICON_GAP, pin)
        }
    }

    /**
     * One contact item in the box from [left]: its mark on the reading side,
     * then the words. The mark is placed from the words' ink, not their
     * advance: a Nastaliq letter can reach past it.
     */
    private fun contactItem(page: Page, kind: Int, text: String, p: TextPaint, left: Float, cy: Float,
                            iconSize: Float, iconGap: Float, colour: Int) {
        val tw = p.measureText(text)
        val ink = Rect()
        p.getTextBounds(text, 0, text.length, ink)
        val rtl = page.rtl
        val textX = if (rtl) left else left + iconSize + iconGap
        val iconX = if (rtl) maxOf(textX + ink.right, textX + tw) + iconGap + iconSize / 2
            else minOf(textX + ink.left, textX) - iconGap - iconSize / 2
        if (kind == 0) PosterGlyphs.pin(page.c, iconX, cy, iconSize, colour)
        else PosterGlyphs.mail(page.c, iconX, cy, iconSize * 0.95f, colour)
        inkLine(page.c, text, p, textX, cy)
    }

    /**
     * "Roshan Khata", faint, at the very foot, on [cy]. It keeps clear of the address over it ([under]: the centre of the
     * address's first row, 0 when none) and of whatever else is there ([top]), and stays above [bottom]: words whose ink is
     * taller than that band (Nastaliq's, Devanagari's and Bengali's are far taller than their size) move, and then shrink, to
     * stand inside it. They ran off the picture's edge on five Urdu posters (BC-2871).
     */
    fun mark(page: Page, colour: Int = 0x66F6EBD0, cy: Float = 1880f, under: Float = 0f, top: Float = 0f, bottom: Float = H - 6f) {
        val m = page.mark ?: return
        val p = textPaint(page.context, m, if (page.urdu) 27f else 25f, colour, false, page.locale, page.urdu)
        p.textAlign = Paint.Align.CENTER
        val rows = addressPlan(page, 0)
        val over = if (under > 0f && rows != null) under + (rows.lines - 1) * rows.pitch + rows.last + 4f else 0f
        val low = max(top, over)
        // A band too thin to be read in is left empty.
        if (bottom - low < 14f) return
        fitInk(p, m, bottom - low, floor = 8f)
        val half = inkHalf(m, p)
        inkLine(page.c, m, p, W / 2, cy.coerceIn(low + half, max(low + half, bottom - half)))
    }

    /**
     * The owner's message, centred in [width], at most [lines] lines, with its middle on [cy]. When its ink
     * would come nearer than [ROOM_AIR] to what stands under it at [roomBottom] (0: nothing), the ink is put in the middle
     * between that and [roomTop], a little smaller if it must.
     */
    fun message(page: Page, text: String, cy: Float, colour: Int, size: Float, lines: Int = 3, width: Int = 900,
                italicLatin: Boolean = false, floor: Float = 32f, roomTop: Float = 0f, roomBottom: Float = 0f): StaticLayout? {
        if (text.isBlank()) return null
        val p = textPaint(page.context, text, size, colour, false, page.locale, page.urdu)
        if (italicLatin && !page.urdu && !hasArabic(text)) p.typeface = Typeface.create(InvoiceFonts.playfairDisplay(page.context), Typeface.ITALIC)
        val spacing = if (page.urdu) 1.0f else 1.12f
        var l = fitBlock(text, p, width, page.rtl, lines, floor, spacing) { page.messageCut = true }
        var top = cy - l.height / 2f
        if (roomBottom > 0f) {
            val b = Rect()
            fun inkTop() = l.getLineBaseline(0) + b.top.toFloat()
            fun inkBottom() = l.getLineBaseline(l.lineCount - 1) + b.bottom.toFloat()
            p.getTextBounds(text, 0, text.length, b)
            if (top + inkBottom() > roomBottom - ROOM_AIR) {
                while (inkBottom() - inkTop() > roomBottom - roomTop - 2 * ROOM_AIR && p.textSize > floor) {
                    p.textSize -= 1f
                    l = fitBlock(text, p, width, page.rtl, lines, floor, spacing) { page.messageCut = true }
                    p.getTextBounds(text, 0, text.length, b)
                }
                l = balanced(l, text, p, page.rtl, spacing, Layout.Alignment.ALIGN_CENTER)
                top = (roomTop + roomBottom) / 2f - (inkTop() + inkBottom()) / 2f
            }
        }
        put(page.c, l, (W - l.width) / 2, top)
        return l
    }

    private const val ROOM_AIR = 24f

    /**
     * Label-and-value rows on a panel (timings, why closed, Ramazan hours):
     * the label on the reading side in gold, the value on the far side, a
     * hairline between rows; a row marked closed shows its value in red. An
     * optional [title] sits centred over them. Returns the value size used.
     */
    fun rows(page: Page, panel: RectF, rows: List<PosterWords.Row>, title: String? = null,
             label: Int = GOLD, value: Int = 0xFFFFFFFF.toInt(), closed: Int = 0xFFFF8A80.toInt(),
             good: Int = 0xFF7EE0A8.toInt(), rule: Int = 0x26FFFFFF): Float {
        if (rows.isEmpty()) return 0f
        val c = page.c
        var top = panel.top + 24f
        if (title != null) {
            val tp = textPaint(page.context, title, if (page.urdu) 44f else 38f, label, true, page.locale, page.urdu)
            tp.textAlign = Paint.Align.CENTER
            fitWidth(tp, title, panel.width() - 96f, 24f)
            // The heading's own ink stands between the panel's edge and the rule under it.
            fitInk(tp, title, 96f, 24f)
            inkLine(c, title, tp, panel.centerX(), min(top + 46f, top + 96f - 10f - inkHalf(title, tp)))
            top += 96f
            c.drawLine(panel.left + 48f, top, panel.right - 48f, top, Paint().apply { color = rule; strokeWidth = 2f })
        }
        val inner = panel.width() - 96f
        val rowH = (panel.bottom - 24f - top) / rows.size
        val line = Paint().apply { color = rule; strokeWidth = 2f }
        val size = if (page.urdu) 46f else 42f
        var used = 0f
        for ((i, row) in rows.withIndex()) {
            val cy = top + rowH * (i + 0.5f)
            if (i > 0) c.drawLine(panel.left + 48f, top + rowH * i, panel.right - 48f, top + rowH * i, line)
            val lp = textPaint(page.context, row.label, size, label, true, page.locale, page.urdu)
            val vp = textPaint(page.context, row.value, size, when { row.closed -> closed; row.good -> good; else -> value }, true, page.locale, page.urdu)
            fitWidth(lp, row.label, inner * 0.42f, 24f)
            fitWidth(vp, row.value, inner * 0.56f, 24f)
            // Clear of the rules over and under the row: "صبح" stood on the one above it (BC-2873).
            fitInk(lp, row.label, rowH - 20f, 24f)
            fitInk(vp, row.value, rowH - 20f, 24f)
            lp.textAlign = if (page.rtl) Paint.Align.RIGHT else Paint.Align.LEFT
            vp.textAlign = if (page.rtl) Paint.Align.LEFT else Paint.Align.RIGHT
            inkLine(c, row.label, lp, if (page.rtl) panel.right - 48f else panel.left + 48f, cy)
            inkLine(c, row.value, vp, if (page.rtl) panel.left + 48f else panel.right - 48f, cy)
            used = maxOf(used, vp.textSize)
        }
        return used
    }

    /** The height a [rows] panel wants for [n] rows (and a title). */
    fun rowsHeight(n: Int, titled: Boolean) = 48f + n * 112f + if (titled) 96f else 0f

    /** A soft round glow (a halo behind a moon or a lamp). */
    fun halo(c: Canvas, cx: Float, cy: Float, r: Float, colour: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(cx, cy, r, colour, colour and 0x00FFFFFF, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p)
    }

    /** Fixed little stars, drawn faint; the live preview makes them twinkle. */
    fun stars(c: Canvas, at: List<PosterMotion.Star>, colour: Int = 0xFFFFF0C0.toInt()) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colour }
        for (s in at) { p.alpha = 150; c.drawCircle(s.x, s.y, s.r, p) }
    }

    /** An eight-point star outline, the tile of a geometric pattern. */
    fun eightPoint(cx: Float, cy: Float, outer: Float, inner: Float): Path {
        val p = Path()
        for (i in 0 until 16) {
            val rad = if (i % 2 == 0) outer else inner
            val a = Math.PI * i / 8 - Math.PI / 2
            val x = cx + (rad * cos(a)).toFloat()
            val y = cy + (rad * sin(a)).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        return p
    }
}
