// GENERATED from app/src/main/java/com/innovation313/roshankhata/ui/PosterDesigns.kt
// by scripts/gen_desktop_poster.py. Do not edit: change the phone's file and re-run.
package com.innovation313.roshankhata.desktop.poster

import com.innovation313.roshankhata.desktop.invoice.quantity

import com.innovation313.roshankhata.desktop.gfx.Canvas
import com.innovation313.roshankhata.desktop.gfx.LinearGradient
import com.innovation313.roshankhata.desktop.gfx.Paint
import com.innovation313.roshankhata.desktop.gfx.Path
import com.innovation313.roshankhata.desktop.gfx.PointF
import com.innovation313.roshankhata.desktop.gfx.RadialGradient
import com.innovation313.roshankhata.desktop.gfx.Rect
import com.innovation313.roshankhata.desktop.gfx.RectF
import com.innovation313.roshankhata.desktop.gfx.Shader
import com.innovation313.roshankhata.desktop.gfx.Typeface
import com.innovation313.roshankhata.desktop.gfx.Layout
import com.innovation313.roshankhata.desktop.invoice.R
import com.innovation313.roshankhata.desktop.invoice.InvoiceFonts
import com.innovation313.roshankhata.desktop.poster.PosterOccasion
import com.innovation313.roshankhata.desktop.poster.PosterKit.GOLD
import com.innovation313.roshankhata.desktop.poster.PosterKit.H
import com.innovation313.roshankhata.desktop.poster.PosterKit.Page
import com.innovation313.roshankhata.desktop.poster.PosterKit.W
import com.innovation313.roshankhata.desktop.poster.Hero

/**
 * The premium occasion posters (11 Oct), each drawn from the owner's approved
 * mockup at 1080 × 1920 (the mockups' CSS pixels × 3):
 *
 *  - Eid ul-Fitr: teal night, hanging lanterns and a gold crescent (3D), the
 *    greeting in calligraphy, the message on glass, signed "from" the shop.
 *  - Eid ul-Adha: deep maroon with a faint eight-point pattern, a gold arch
 *    framing a mosque (3D) — a mosque, not the Kaaba, until a scholar is asked.
 *  - Ramazan: midnight blue, a large crescent and a lantern (3D).
 *  - Closed: a neon sign on a dark brick wall; the call button for urgent work.
 *  - Hours: a gold clock (3D, live time in the preview) and the timings in rows.
 *  - Thank you: cream paper, a green ribbon, a wax seal (3D) with the shop's mark.
 *  - Your own words: a glass panel over a drifting aurora.
 *
 * No people and no animals, as everywhere in the app. Every design reads
 * correctly in Urdu (right to left, Nastaliq) and in English.
 */
object PosterDesigns {

    /** The 3D hero a design shows, if any. */
    fun hero(o: PosterOccasion): Hero? = when (o) {
        PosterOccasion.NEW_STOCK -> Hero.CRATE
        PosterOccasion.EID_FITR -> Hero.EID_FITR
        PosterOccasion.EID_ADHA -> Hero.EID_ADHA
        PosterOccasion.RAMAZAN -> Hero.RAMAZAN
        PosterOccasion.HOURS -> Hero.HOURS
        PosterOccasion.THANKS -> Hero.THANKS
        PosterOccasion.OFFER -> Hero.OFFER
        PosterOccasion.JUMMA -> Hero.JUMMA
        PosterOccasion.CLOSED, PosterOccasion.CUSTOM, PosterOccasion.AZADI -> null
    }

    fun draw(o: PosterOccasion, page: Page): PosterKit.Out = when (o) {
        PosterOccasion.NEW_STOCK -> PosterNewStock.draw(page)
        PosterOccasion.EID_FITR -> eidFitr(page)
        PosterOccasion.EID_ADHA -> eidAdha(page)
        PosterOccasion.RAMAZAN -> ramazan(page)
        PosterOccasion.CLOSED -> closed(page)
        PosterOccasion.HOURS -> hours(page)
        PosterOccasion.THANKS -> thanks(page)
        PosterOccasion.CUSTOM -> custom(page)
        PosterOccasion.OFFER -> offer(page)
        PosterOccasion.JUMMA -> jumma(page)
        PosterOccasion.AZADI -> azadi(page)
    }

    private fun str(page: Page, id: String) = page.context.getString(id)

    private fun ground(c: Canvas, colours: IntArray, stops: FloatArray? = null) {
        val p = Paint()
        p.shader = LinearGradient(0f, 0f, 0f, H, colours, stops, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W, H, p)
    }

    private fun out(head: Pair<com.innovation313.roshankhata.desktop.gfx.TextPaint, PosterMotion.Glint>, msg: com.innovation313.roshankhata.desktop.gfx.StaticLayout?,
                    motion: PosterMotion.Spec) =
        PosterKit.Out(head.first.textSize, head.second.layout?.lineCount ?: 1,
            msg?.paint?.textSize ?: 0f, msg?.lineCount ?: 0, motion)

    // ---------------------------------------------------------------- Eid ul-Fitr

    private val FITR_STARS = listOf(
        PosterMotion.Star(210f, 360f, 4.2f), PosterMotion.Star(888f, 288f, 3.6f), PosterMotion.Star(780f, 630f, 4.5f),
        PosterMotion.Star(150f, 640f, 3.3f), PosterMotion.Star(960f, 560f, 3.0f), PosterMotion.Star(420f, 240f, 3.0f),
        PosterMotion.Star(660f, 150f, 3.6f), PosterMotion.Star(330f, 760f, 2.7f)
    )

    private fun eidFitr(page: Page): PosterKit.Out {
        val c = page.c
        ground(c, intArrayOf(0xFF0F5752.toInt(), 0xFF0A3D3A.toInt(), 0xFF052523.toInt(), 0xFF031716.toInt()),
            floatArrayOf(0f, 0.38f, 0.75f, 1f))
        PosterKit.halo(c, 540f, 690f, 900f, 0x66146F66)
        // Soft bokeh, as in the mockup.
        PosterKit.halo(c, 195f, 1005f, 150f, 0x2EF3CF6A)
        PosterKit.halo(c, 945f, 1275f, 190f, 0x1F78DCC8)
        PosterKit.halo(c, 744f, 804f, 80f, 0x38F3CF6A)
        PosterKit.halo(c, 279f, 1479f, 100f, 0x24F3CF6A)
        PosterKit.halo(c, 540f, 510f, 330f, 0x52F3CF6A)
        PosterKit.stars(c, FITR_STARS)
        page.drawHero(Hero.EID_FITR.rect) { fc ->
            PosterFlat.crescent(fc, 528f, 516f, 156f)
            PosterFlat.lantern(fc, 132f, 234f, 3f)
            PosterFlat.lantern(fc, 936f, 108f, 2.46f)
            PosterFlat.lantern(fc, 810f, 45f, 1.86f)
        }
        val head = PosterKit.foilHeadline(page, page.title, if (page.urdu) 198f else 180f, 84f, 834f)
        PosterKit.kicker(page, str(page, R.string.poster_kicker_eid), 1000f, 0xFF9FE3D6.toInt(), size = 30f, spaced = false)
        val note = PosterWords.eidNote(page.context, page.fields)
        val panel = RectF(78f, 1098f, W - 78f, if (note != null) 1470f else 1410f)
        PosterKit.glass(c, panel)
        val msgCy = if (note != null) panel.top + 130f else panel.centerY()
        val msg = PosterKit.message(page, page.message, msgCy, 0xFFFFFFFF.toInt(), if (page.urdu) 48f else 46f,
            lines = if (note != null) 2 else 3, width = (panel.width() - 108f).toInt())
        if (note != null) {
            // The Eid holidays, in gold under a short rule.
            c.drawLine(W / 2 - 90f, panel.bottom - 112f, W / 2 + 90f, panel.bottom - 112f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2f; color = 0x80F3CF6A.toInt() })
            val np = PosterKit.textPaint(page.context, note, if (page.urdu) 40f else 36f, GOLD, false, page.locale, page.urdu)
            np.textAlign = Paint.Align.CENTER
            PosterKit.fitWidth(np, note, panel.width() - 96f, 24f)
            PosterKit.inkLine(c, note, np, W / 2, panel.bottom - 58f)
        }
        // The foot is one block (PosterFoot, 13 Nov): sign-off, phone, address, email and mark are placed together,
        // so none can overlap another and the seal row never climbs into the panel above it.
        PosterKit.foot(page, str(page, R.string.poster_from), 1689f, topLimit = panel.bottom + 14f)
        return out(head, msg, PosterMotion.Spec(stars = FITR_STARS, glint = head.second))
    }

    // ---------------------------------------------------------------- Ramazan

    private val RAMAZAN_STARS = listOf(
        PosterMotion.Star(600f, 180f, 3.6f), PosterMotion.Star(630f, 696f, 3.0f), PosterMotion.Star(360f, 60f, 3.3f),
        PosterMotion.Star(954f, 990f, 3.0f), PosterMotion.Star(108f, 1080f, 2.7f), PosterMotion.Star(780f, 420f, 4.2f),
        PosterMotion.Star(150f, 300f, 3.0f), PosterMotion.Star(1000f, 620f, 3.3f)
    )

    private fun ramazan(page: Page): PosterKit.Out {
        val c = page.c
        ground(c, intArrayOf(0xFF1A2E5E.toInt(), 0xFF101E44.toInt(), 0xFF080F27.toInt(), 0xFF050A1A.toInt()),
            floatArrayOf(0f, 0.35f, 0.75f, 1f))
        PosterKit.halo(c, 420f, 420f, 420f, 0x47F3CF6A)
        PosterKit.halo(c, 900f, 300f, 160f, 0x33F5A623)
        PosterKit.stars(c, RAMAZAN_STARS)
        page.drawHero(Hero.RAMAZAN.rect) { fc ->
            PosterFlat.crescent(fc, 408f, 426f, 225f)
            PosterFlat.lantern(fc, 900f, 150f, 2.6f)
        }
        val head = PosterKit.foilHeadline(page, page.title, if (page.urdu) 186f else 170f, 84f, 846f)
        val hours = PosterWords.ramazanRows(page.context, page.fields)
        val msg: com.innovation313.roshankhata.desktop.gfx.StaticLayout?
        val panelBottom: Float
        if (hours.isEmpty()) {
            PosterKit.kicker(page, str(page, R.string.poster_kicker_ramazan), 1000f, 0xFFB9C8F0.toInt(), size = 30f)
            val panel = RectF(78f, 1100f, W - 78f, 1440f)
            panelBottom = panel.bottom
            PosterKit.glass(c, panel, fill = 0x14FFFFFF)
            msg = PosterKit.message(page, page.message, panel.centerY(), 0xF2F6EBD4.toInt(), if (page.urdu) 48f else 46f,
                lines = 3, width = (panel.width() - 108f).toInt())
        } else {
            // The dua under the greeting, then the shop's Ramazan hours on glass (the mockup).
            // Lower in Urdu: the Ruqaa greeting reaches further down than Playfair.
            msg = PosterKit.message(page, page.message, if (page.urdu) 1050f else 1010f, 0xF2F6EBD4.toInt(),
                if (page.urdu) 44f else 40f, lines = 2, width = 900)
            val top = if (page.urdu) 1170f else 1124f
            val panel = RectF(78f, top, W - 78f, top + PosterKit.rowsHeight(hours.size, true))
            panelBottom = panel.bottom
            PosterKit.glass(c, panel, fill = 0x14FFFFFF)
            PosterKit.rows(page, panel, hours, title = str(page, R.string.poster_ramazan_hours_title))
        }
        // One block (PosterFoot): the phone stood on the address here before 13 Nov.
        PosterKit.foot(page, str(page, R.string.poster_from), 1700f, topLimit = panelBottom + 14f,
            fromColour = 0xFFB9C8F0.toInt(), inner = 0xFF2A4B9A.toInt(), innerDark = 0xFF0A1430.toInt())
        return out(head, msg, PosterMotion.Spec(stars = RAMAZAN_STARS, glint = head.second))
    }

    // ---------------------------------------------------------------- Eid ul-Adha

    private fun eidAdha(page: Page): PosterKit.Out {
        val c = page.c
        ground(c, intArrayOf(0xFF6A2433.toInt(), 0xFF4A1824.toInt(), 0xFF2E0F17.toInt(), 0xFF1E0A10.toInt()),
            floatArrayOf(0f, 0.4f, 0.8f, 1f))
        // A faint field of eight-point stars.
        val tile = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = 0x14FFE2A0 }
        var y = 60f
        var row = 0
        while (y < H) {
            var x = if (row % 2 == 0) 60f else 150f
            while (x < W + 60f) { c.drawPath(PosterKit.eightPoint(x, y, 34f, 24f), tile); c.drawCircle(x, y, 12f, tile); x += 180f }
            y += 156f; row++
        }
        PosterKit.halo(c, 540f, 560f, 520f, 0x59F3B45A)
        // The arch: straight sides rising into a pointed top, a finial over it.
        val arch = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xD9E7C268.toInt() }
        for ((inset, w) in listOf(0f to 4.5f, 22f to 1.8f)) {
            arch.strokeWidth = w
            val l = 90f + inset
            val r = W - 90f - inset
            val p = Path().apply {
                moveTo(l, 1010f); lineTo(l, 520f)
                cubicTo(l, 300f + inset, 380f, 200f + inset, 540f, 132f + inset)
                cubicTo(700f, 200f + inset, r, 300f + inset, r, 520f)
                lineTo(r, 1010f)
            }
            c.drawPath(p, arch)
        }
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE7C268.toInt() }
        c.drawLine(540f, 132f, 540f, 84f, Paint(gold).apply { strokeWidth = 4f })
        PosterFlat.crescent(c, 540f, 66f, 20f)
        for (x in floatArrayOf(90f, W - 90f)) diamond(c, x, 1010f, 14f, gold)
        page.drawHero(Hero.EID_ADHA.rect) { fc -> PosterFlat.mosque(fc, 540f, 819f, 630f) }
        val head = PosterKit.foilHeadline(page, page.title, if (page.urdu) 150f else 140f, 72f, 1059f, width = 900f)
        // The Eid prayer, in calligraphy for Arabic-script languages.
        val dua = str(page, R.string.poster_kicker_eid)
        val dp = PosterKit.greetingPaint(page.context, dua, if (page.urdu) 60f else 44f, 0xFFFBEBD0.toInt(), page.locale, page.urdu)
        if (!PosterKit.hasArabic(dua)) dp.typeface = Typeface.create(InvoiceFonts.playfairDisplay(page.context), Typeface.ITALIC)
        dp.textAlign = Paint.Align.CENTER
        PosterKit.fitWidth(dp, dua, 860f)
        PosterKit.inkLine(c, dua, dp, W / 2, 1218f)
        for (dx in floatArrayOf(-30f, 0f, 30f)) diamond(c, W / 2 + dx, 1294f, 9f, gold)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2f; color = 0x66E7C268 }
        c.drawLine(300f, 1294f, 480f, 1294f, line); c.drawLine(600f, 1294f, 780f, 1294f, line)
        val msg = PosterKit.message(page, page.message, 1400f, 0xD9FBEBD0.toInt(), if (page.urdu) 44f else 42f, lines = 2, width = 900)
        // The sign-off as a column: seal, "from", name, phone, then the address and the email.
        val contact = !page.address.isNullOrBlank() || !page.email.isNullOrBlank()
        // Where the rows stand is PosterFoot's (13 Nov): the address's last row keeps y = 1842, the rows above it are
        // spaced evenly and lift for a second address row, and the seal shrinks before it can touch the message.
        // The message's lowest ink: a Nastaliq line box has a deep descent no ink reaches (measured on the 13 Nov proofs,
        // its ink ends at about 77% of the box's half height), so the box alone would shrink the seal for nothing.
        val msgInk = if (msg == null) 1340f else 1400f + msg.height / 2f * (if (page.urdu) 0.77f else 1f)
        val from = str(page, R.string.poster_from)
        val fp = PosterKit.textPaint(page.context, from, 31f, 0xD9FBEBD0.toInt(), false, page.locale, page.urdu)
        if (!page.urdu && !PosterKit.hasArabic(from)) fp.typeface = Typeface.create(InvoiceFonts.playfairDisplay(page.context), Typeface.ITALIC)
        fp.textAlign = Paint.Align.CENTER
        val np = PosterKit.textPaint(page.context, page.shopName, if (page.urdu) 60f else 58f, GOLD, true, page.locale, page.urdu)
        np.textAlign = Paint.Align.CENTER
        PosterKit.fitWidth(np, page.shopName, 860f)
        // The rows are placed from their own ink, and the name gives way when there is no room (BC-2870).
        fun column() = PosterFoot.column(PosterKit.addressLines(page), page.contact.any,
            topLimit = msgInk + (if (page.urdu) 22f else 14f), pitch = PosterKit.addressPitch(page),
            ink = PosterKit.footInk(page, np, from, fp))
        // A tall name (Nastaliq) gives up to a fifth of its size to keep the "from" over it; a Latin one never crowded it out.
        val asSet = np.textSize
        val tall = PosterKit.inkHalf(page.shopName, np) > PosterFoot.TALL
        var col = PosterKit.nameThatFits(np, { column() }, floor = 0.8f) { it.fits && (it.showFrom || !tall) }
        if (!col.fits || (tall && !col.showFrom)) {
            np.textSize = asSet
            col = PosterKit.nameThatFits(np, { column() }) { it.fits }
        }
        PosterKit.seal(page.context, c, 540f, col.sealCy, col.sealR, page.shopName, page.logo,
            0xFFFBEBD0.toInt(), 0xFFE9D3B0.toInt(), 0xFF5A1E2B.toInt())
        // The sign-off has no spare line, so with an address or email ticked it closes up a little to make one (M18, 8 Nov 2026).
        if (col.showFrom) PosterKit.inkLine(c, from, fp, W / 2, col.fromCy)
        PosterKit.inkLine(c, page.shopName, np, W / 2, col.nameCy)
        PosterKit.contactRow(page, col.phoneCy, 0xB3FBEBD0.toInt())
        if (contact) PosterKit.address(page, col.addressCy, colour = 0xB3FBEBD0.toInt())
        // A gold rule with diamonds along the foot.
        val footY = if (contact) 1880f else 1858f
        c.drawLine(60f, footY, W - 60f, footY, Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2f; color = 0x80E7C268.toInt() })
        var dx = 120f
        while (dx < W - 60f) { diamond(c, dx, footY, 7f, gold); dx += 140f }
        PosterKit.mark(page, 0x59FBEBD0, cy = if (contact) 1906f else 1892f, top = footY + 5f, bottom = H - 4f)
        return out(head, msg, PosterMotion.Spec(glint = head.second,
            stars = listOf(PosterMotion.Star(190f, 300f, 3.3f), PosterMotion.Star(890f, 330f, 3.0f), PosterMotion.Star(250f, 820f, 2.7f),
                PosterMotion.Star(840f, 760f, 3.0f))))
    }

    private fun diamond(c: Canvas, cx: Float, cy: Float, s: Float, p: Paint) {
        c.drawPath(Path().apply { moveTo(cx, cy - s); lineTo(cx + s, cy); lineTo(cx, cy + s); lineTo(cx - s, cy); close() }, p)
    }

    // ---------------------------------------------------------------- Closed

    private const val NEON = 0xFFFF4D5E.toInt()

    private fun closed(page: Page): PosterKit.Out {
        val c = page.c
        ground(c, intArrayOf(0xFF1C1414.toInt(), 0xFF140E0E.toInt(), 0xFF0B0808.toInt()), floatArrayOf(0f, 0.5f, 1f))
        // Bricks: mortar lines, each course offset by half a brick, a faint highlight on each top edge.
        val mortar = Paint().apply { color = 0x66000000; strokeWidth = 6f }
        val lip = Paint().apply { color = 0x0FFFFFFF; strokeWidth = 2f }
        var y = 0f
        var course = 0
        while (y < H) {
            c.drawLine(0f, y, W, y, mortar)
            c.drawLine(0f, y + 4f, W, y + 4f, lip)
            var x = if (course % 2 == 0) 0f else 84f
            while (x < W) { c.drawLine(x, y, x, y + 84f, mortar); x += 168f }
            y += 84f; course++
        }
        val vignette = Paint()
        vignette.shader = RadialGradient(540f, 770f, 1250f, intArrayOf(0x00000000, 0x00000000, 0xB3000000.toInt()),
            floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W, H, vignette)
        // What the foot does not need, the sign and the panel take (PosterBody, 19 Nov 2026): with no number and no
        // address the lowest third of the wall was bare.
        val why = PosterWords.closedRows(page.context, page.fields)
        val urgent = page.fields.urgentPhone && page.contact.any
        val foot = PosterBody.foot(urgent, PosterKit.addressLines(page), page.mark != null, 1536f, 1790f)
        val body = PosterBody.closed(if (urgent) foot.pillTop - 106f else foot.limit, why.size, sorry = true)
        val hung = PosterKit.rect(body.sign)
        // The red light the sign throws on the wall.
        PosterKit.halo(c, 540f, hung.centerY() - 1f, 620f * body.scale, 0x3DFF4D5E)
        PosterKit.header(page, top = 60f, sealSize = 96f, centred = true, nameColour = 0xFFF2EDE8.toInt(),
            inner = 0xFF3A2A28.toInt(), innerDark = 0xFF140E0E.toInt())
        // The neon sign, hung on two short posts: drawn as designed, set where the plan hangs it.
        val sign = PosterKit.rect(PosterBody.SIGN)
        var tp: com.innovation313.roshankhata.desktop.gfx.TextPaint? = null
        var tl: com.innovation313.roshankhata.desktop.gfx.StaticLayout? = null
        PosterKit.within(c, sign, hung) {
            val post = Paint().apply { color = 0xFF555555.toInt() }
            c.drawRect(180f, 258f, 189f, 288f, post); c.drawRect(W - 189f, 258f, W - 180f, 288f, post)
            val tubeGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 30f; color = 0x99FF4D5E.toInt()
                maskFilter = com.innovation313.roshankhata.desktop.gfx.BlurMaskFilter(34f, com.innovation313.roshankhata.desktop.gfx.BlurMaskFilter.Blur.NORMAL)
            }
            c.drawRoundRect(sign, 90f, 90f, tubeGlow)
            val inside = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FF4D5E }
            c.drawRoundRect(sign, 90f, 90f, inside)
            val tube = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 12f; color = NEON }
            c.drawRoundRect(sign, 90f, 90f, tube)
            tube.strokeWidth = 4f; tube.color = 0xFFFFC2C8.toInt()
            c.drawRoundRect(sign, 90f, 90f, tube)
            // The word in light: a red halo under a near-white core.
            val word = str(page, R.string.poster_neon_closed)
            val wp = if (PosterKit.hasArabic(word)) PosterKit.greetingPaint(page.context, word, 300f, 0xFFFFE3E6.toInt(), page.locale, page.urdu)
                else com.innovation313.roshankhata.desktop.gfx.TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.create(InvoiceFonts.sora(page.context), Typeface.BOLD)
                    textSize = 170f; color = 0xFFFFE3E6.toInt(); letterSpacing = if (PosterKit.canTrack(word)) 0.12f else 0f
                }
            wp.textAlign = Paint.Align.CENTER
            PosterKit.fitWidth(wp, word, sign.width() - 120f, 60f)
            val wordY = if (PosterKit.hasArabic(word)) 548f else 560f
            val halo = com.innovation313.roshankhata.desktop.gfx.TextPaint(wp).apply {
                color = NEON; maskFilter = com.innovation313.roshankhata.desktop.gfx.BlurMaskFilter(26f, com.innovation313.roshankhata.desktop.gfx.BlurMaskFilter.Blur.NORMAL)
            }
            PosterKit.inkLine(c, word, halo, W / 2, wordY)
            PosterKit.inkLine(c, word, wp, W / 2, wordY)
            // The owner's big line under it, in warm light.
            val title = page.title.ifBlank { " " }
            val titlePaint = PosterKit.textPaint(page.context, title, if (page.urdu) 72f else 66f, 0xFFF7D58A.toInt(), true, page.locale, page.urdu)
            titlePaint.setShadowLayer(18f, 0f, 0f, 0xCCF3A623.toInt())
            // On one line when that needs only a little smaller; two lines are lifted off the tube along the sign's foot (BC-2877).
            val full = titlePaint.textSize
            PosterKit.fitWidth(titlePaint, title, sign.width() - 120f, 54f)
            if (titlePaint.measureText(title) > sign.width() - 120f) titlePaint.textSize = full
            val titleLayout = PosterKit.fitBlock(title, titlePaint, (sign.width() - 110f).toInt(), page.rtl, 2, 40f, 1.0f)
            val titleCy = if (titleLayout.lineCount > 1) minOf(790f, sign.bottom - 44f - titleLayout.height / 2f) else 790f
            PosterKit.put(c, titleLayout, sign.left + 55f, titleCy - titleLayout.height / 2f)
            tp = titlePaint; tl = titleLayout
        }
        val panel = RectF(78f, body.panelTop, W - 78f, body.panelTop + body.panelHeight)
        PosterKit.glass(c, panel, fill = 0x14FFFFFF, edge = 0x33FFFFFF)
        // Why, and when it opens again, if the owner said; else his own line.
        val msg = if (why.isEmpty()) PosterKit.message(page, page.message, panel.centerY(), 0xFFF2EDE8.toInt(), if (page.urdu) 48f else 46f,
            lines = 3, width = (panel.width() - 108f).toInt()) else null
        val rowSize = PosterKit.rows(page, panel, why, label = 0xB3F2EDE8.toInt(), value = 0xFFF2EDE8.toInt(),
            rule = 0x1AFFFFFF)
        if (body.sorryCy > 0f) {
            // Room to spare under the panel: the line a closed shop owes its customers.
            val sorry = str(page, R.string.poster_closed_sorry)
            val sp = PosterKit.textPaint(page.context, sorry, if (page.urdu) 44f else 40f, 0xB3F2EDE8.toInt(), false, page.locale, page.urdu)
            sp.textAlign = Paint.Align.CENTER
            PosterKit.fitWidth(sp, sorry, 760f, 28f)
            PosterKit.inkLine(c, sorry, sp, W / 2, body.sorryCy)
            val half = sp.measureText(sorry) / 2f
            val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x40F2EDE8; strokeWidth = 3f; strokeCap = Paint.Cap.ROUND }
            c.drawLine(W / 2 - half - 96f, body.sorryCy, W / 2 - half - 28f, body.sorryCy, rule)
            c.drawLine(W / 2 + half + 28f, body.sorryCy, W / 2 + half + 96f, body.sorryCy, rule)
        }
        if (urgent) {
            // "Call" only when there is a number to call; a WhatsApp number alone is asked for by message.
            val call = str(page, if (page.contact.has(PosterContact.Kind.CALL)) R.string.poster_call_urgent else R.string.poster_call_urgent_wa)
            val cp = PosterKit.textPaint(page.context, call, if (page.urdu) 38f else 36f, 0xB3F2EDE8.toInt(), false, page.locale, page.urdu)
            cp.textAlign = Paint.Align.CENTER
            PosterKit.inkLine(c, call, cp, W / 2, foot.pillTop - 66f)
        }
        if (urgent) PosterKit.phonePill(page, RectF(102f, foot.pillTop, W - 102f, foot.pillTop + 180f), disc = 0xFF2A2120.toInt(), discDark = 0xFF120D0C.toInt())
        PosterKit.address(page, foot.addressCy, colour = 0xB3F2EDE8.toInt())
        PosterKit.mark(page, 0x59F2EDE8, under = foot.addressCy)
        return PosterKit.Out(tp?.textSize ?: 0f, tl?.lineCount ?: 1, msg?.paint?.textSize ?: rowSize, msg?.lineCount ?: why.size,
            PosterMotion.Spec(neon = PosterMotion.Neon(hung, 90f * body.scale, NEON)))
    }

    // ---------------------------------------------------------------- Hours

    private fun hours(page: Page): PosterKit.Out {
        val c = page.c
        // The timings, from the owner's choices (PosterWords.hoursRows): open days,
        // the Friday prayer break, the weekly holiday. The panel is as tall as they need,
        // centred in the space under the headline. Worked out first: the background's specks keep clear of it.
        val rows = PosterWords.hoursRows(page.context, page.fields)
        // What the foot does not need, the clock and the rows take (PosterBody, 19 Nov 2026).
        val foot = PosterBody.foot(page.contact.any, PosterKit.addressLines(page), page.mark != null, 1494f, 1734f)
        val body = PosterBody.hours(foot.slack, rows.size)
        val clock = PosterKit.rect(body.clock)
        val panel = RectF(72f, body.panelTop, W - 72f, body.panelTop + body.panelHeight)
        PosterNewStock.drawBackground(c, spotlight = false, keepClear = panel)
        PosterKit.halo(c, 540f, clock.centerY(), 380f * body.scale, 0x4DF3CF6A)
        PosterKit.header(page, top = 54f, sealSize = 90f, centred = true)
        page.drawHero(clock, Hero.HOURS.rect) { fc -> PosterFlat.clock(fc, 540f, 426f, 240f) }
        val head = PosterKit.foilHeadline(page, page.title, if (page.urdu) 120f else 112f, 64f, body.headCy, greeting = false)
        PosterKit.glass(c, panel)
        val msgSize = PosterKit.rows(page, panel, rows)
        PosterKit.phonePill(page, RectF(102f, foot.pillTop, W - 102f, foot.pillTop + 168f), size = 64f)
        PosterKit.address(page, foot.addressCy)
        PosterKit.mark(page, under = foot.addressCy)
        return PosterKit.Out(head.first.textSize, head.second.layout?.lineCount ?: 1, msgSize, rows.size,
            PosterMotion.Spec(glint = head.second), hero = clock)
    }

    // ---------------------------------------------------------------- Thank you

    private const val INK_GREEN = 0xFF0F4A33.toInt()

    private fun thanks(page: Page): PosterKit.Out {
        val c = page.c
        ground(c, intArrayOf(0xFFFDF8EC.toInt(), 0xFFF7EDD6.toInt(), 0xFFEFDFBD.toInt()), floatArrayOf(0f, 0.55f, 1f))
        // Laid paper: faint diagonal lines.
        val laid = Paint().apply { color = 0x0D8A5E14; strokeWidth = 2f }
        var d = -H
        while (d < W) { c.drawLine(d, H, d + H * 0.47f, 0f, laid); d += 18f }
        PosterKit.halo(c, 540f, 700f, 700f, 0x66FFFFFF)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0x8CB8862B.toInt(); strokeWidth = 3f }
        c.drawRoundRect(RectF(42f, 42f, W - 42f, H - 42f), 12f, 12f, border)
        border.strokeWidth = 1.5f; border.color = 0x66B8862B
        c.drawRoundRect(RectF(60f, 60f, W - 60f, H - 60f), 6f, 6f, border)
        // The green ribbon across the top corner, on the reading side's start.
        c.save()
        val rx = if (page.rtl) W - 270f else 270f
        c.rotate(if (page.rtl) 38f else -38f, rx, 261f)
        val band = RectF(rx - 470f, 261f - 51f, rx + 470f, 261f + 51f)
        val green = Paint(Paint.ANTI_ALIAS_FLAG)
        green.shader = LinearGradient(0f, band.top, 0f, band.bottom,
            intArrayOf(0xFF2C8C62.toInt(), 0xFF0F4A33.toInt(), 0xFF0A3524.toInt()), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        green.setShadowLayer(24f, 0f, 14f, 0x59000000)
        c.drawRect(band, green)
        val thread = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCF3CF6A.toInt(); strokeWidth = 3f }
        c.drawLine(band.left, band.top + 12f, band.right, band.top + 12f, thread)
        c.drawLine(band.left, band.bottom - 12f, band.right, band.bottom - 12f, thread)
        c.restore()
        // The big word: Nastaliq in Urdu (as the mockup), Playfair italic in English.
        val head = PosterKit.foilHeadline(page, page.title, if (page.urdu) 250f else 190f, 90f, 640f, width = 900f,
            greeting = false, shadow = 0x338A5E14, light = 0xFFD9A441.toInt(), mid = 0xFFB07A22.toInt(), dark = 0xFF6E4A10.toInt())
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC8962B.toInt() }
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2f; color = 0x99C8962B.toInt() }
        c.drawLine(330f, 1010f, 510f, 1010f, rule); c.drawLine(570f, 1010f, 750f, 1010f, rule)
        diamond(c, 540f, 1010f, 10f, gold)
        val msg = PosterKit.message(page, page.message, 1150f, 0xFF1F3A2C.toInt(), if (page.urdu) 54f else 50f, lines = 3, width = 880)
        // The seal's shadow on the paper, under the 3D seal.
        val shade = Paint(Paint.ANTI_ALIAS_FLAG)
        shade.shader = RadialGradient(540f, 1560f, 150f, 0x400A3524, 0x000A3524, Shader.TileMode.CLAMP)
        c.save(); c.scale(1f, 0.35f, 540f, 1560f); c.drawCircle(540f, 1560f, 150f, shade); c.restore()
        page.drawHero(Hero.THANKS.rect) { fc -> PosterFlat.seal(page.context, fc, 540f, 1476f, 118f, page.shopName, page.logo) }
        // The foot stands as on every other poster (PosterFoot.stack, 13 Nov): the name, the phone, then the address and the
        // email as rows with their marks. They were one grey line shrunk to fit 880, which an ordinary address ran past
        // the picture's edges; the rows lift for a second address row and stay above the inner border (y = 1860). The app's
        // mark stands inside the frame (y = 1830) unless the rows need its room to clear the seal: then it steps out under
        // the frame, where every other design has it (Urdu, two address rows, the mark on: the only such combination).
        val np = PosterKit.textPaint(page.context, page.shopName, if (page.urdu) 58f else 54f, INK_GREEN, true, page.locale, page.urdu)
        np.textAlign = Paint.Align.CENTER
        PosterKit.fitWidth(np, page.shopName, 860f)
        val st = PosterKit.nameThatFits(np, {
            PosterFoot.stack(1694f, page.contact.any, PosterKit.addressLines(page), PosterKit.addressPitch(page),
                bottom = if (page.mark != null) 1808f else 1838f, ink = PosterKit.footInk(page, np), topLimit = 1610f,
                bottomOutside = 1838f)
        }) { it.fits }
        PosterKit.inkLine(c, page.shopName, np, W / 2, st.nameCy)
        PosterKit.contactRow(page, st.phoneCy, 0xCC0F4A33.toInt())
        PosterKit.address(page, st.addressCy, colour = 0xFF5F584D.toInt(), pin = 0xFFB8862B.toInt())
        // Under the frame (its outer line ends at y = 1879.5) there are 40 px to the picture's edge: the mark's ink is held to 30.
        if (st.markOutside) PosterKit.mark(page, 0x662A2620, cy = 1900f, top = 1885f, bottom = 1915f)
        else PosterKit.mark(page, 0x662A2620, cy = 1830f, under = st.addressCy, bottom = 1854f)
        return out(head, msg, PosterMotion.Spec(glint = head.second))
    }

    // ---------------------------------------------------------------- Your own words

    private fun custom(page: Page): PosterKit.Out {
        val c = page.c
        ground(c, intArrayOf(0xFF1A2F7A.toInt(), 0xFF13235C.toInt(), 0xFF0B1638.toInt()), floatArrayOf(0f, 0.5f, 1f))
        // The aurora, still: two blues and a gold light, as in the mockup.
        PosterKit.halo(c, 270f, 330f, 760f, 0xE63D63E0.toInt())
        PosterKit.halo(c, 1050f, 930f, 660f, 0x73C8962B)
        PosterKit.halo(c, 330f, 1740f, 720f, 0xB32A4FC8.toInt())
        val scan = Paint().apply { color = 0x06FFFFFF }
        var sy = 0f
        while (sy < H) { c.drawRect(0f, sy, W, sy + 3f, scan); sy += 9f }
        // The heading is the shop's name alone (12 Oct, the owner: never a list of products).
        PosterKit.header(page, top = 66f, sealSize = 120f,
            inner = 0xFF2A4FC8.toInt(), innerDark = 0xFF0B1638.toInt())
        // The panel is as tall as its words ask and stands in the room the foot leaves (PosterBody, 19 Nov 2026): it was
        // one fixed box, bare under a short line and far above an empty foot. So the words are set first.
        val foot = PosterBody.foot(page.contact.any, PosterKit.addressLines(page), page.mark != null,
            PosterBody.CUSTOM_PILL_TOP, PosterBody.CUSTOM_ADDRESS_CY)
        val most = foot.limit - PosterBody.CUSTOM_TOP - PosterBody.CUSTOM_HEAD - PosterBody.CUSTOM_FOOT
        val align = Layout.Alignment.ALIGN_NORMAL
        val inner = (W - 132f - 120f).toInt()
        val title = page.title.ifBlank { " " }
        val tp = PosterKit.textPaint(page.context, title, if (page.urdu) 112f else 100f, 0xFFFFFFFF.toInt(), true, page.locale, page.urdu)
        if (!page.urdu && !PosterKit.hasArabic(title)) tp.typeface = Typeface.create(InvoiceFonts.playfairDisplay(page.context), Typeface.BOLD)
        tp.setShadowLayer(24f, 0f, 10f, 0x66000000)
        val titleMost = minOf(560f, 0.62f * most)
        var tl = PosterKit.block(title, tp, inner, page.rtl, if (page.urdu) 1.0f else 1.05f, align)
        while ((tl.lineCount > 4 || tl.height > titleMost) && tp.textSize > 54f) {
            tp.textSize -= 4f
            tl = PosterKit.block(title, tp, inner, page.rtl, if (page.urdu) 1.0f else 1.05f, align)
        }
        tl = PosterKit.balanced(tl, title, tp, page.rtl, if (page.urdu) 1.0f else 1.05f, align)
        var mp: com.innovation313.roshankhata.desktop.gfx.TextPaint? = null
        var msgLayout: com.innovation313.roshankhata.desktop.gfx.StaticLayout? = null
        if (page.message.isNotBlank()) {
            val p = PosterKit.textPaint(page.context, page.message, if (page.urdu) 46f else 44f, 0xE6FFFFFF.toInt(), false, page.locale, page.urdu)
            val room = most - tl.height - 70f
            var ml = PosterKit.block(page.message, p, inner, page.rtl, if (page.urdu) 1.0f else 1.15f, align)
            while (ml.height > room && p.textSize > 28f) {
                p.textSize -= 2f
                ml = PosterKit.block(page.message, p, inner, page.rtl, if (page.urdu) 1.0f else 1.15f, align)
            }
            mp = p; msgLayout = ml
        }
        val words = tl.height + 30f + (msgLayout?.let { 40f + it.height } ?: 9f)
        val body = PosterBody.custom(foot.limit, words)
        val panel = RectF(66f, body.panelTop, W - 66f, body.panelBottom)
        PosterKit.glass(c, panel, radius = 84f, fill = 0x29FFFFFF, edge = 0x40FFFFFF)
        // The "announcement" tag at the panel's top, reading side's end.
        val tag = str(page, R.string.poster_kicker_custom)
        val tgp = PosterKit.textPaint(page.context, tag, if (page.urdu) 38f else 30f, 0xFF1F1505.toInt(), true, page.locale, page.urdu)
        if (!page.urdu && PosterKit.canTrack(tag)) tgp.letterSpacing = 0.2f
        val tw = tgp.measureText(tag) + 84f
        val tagR = if (page.rtl) RectF(panel.right - 54f - tw, panel.top + 54f, panel.right - 54f, panel.top + 132f)
            else RectF(panel.left + 54f, panel.top + 54f, panel.left + 54f + tw, panel.top + 132f)
        val tgFill = Paint(Paint.ANTI_ALIAS_FLAG)
        tgFill.shader = LinearGradient(0f, tagR.top, 0f, tagR.bottom, 0xFFFBE6A2.toInt(), 0xFFD9A441.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(tagR, 39f, 39f, tgFill)
        tgp.textAlign = Paint.Align.CENTER
        PosterKit.inkLine(c, tag, tgp, tagR.centerX(), tagR.centerY())
        // The big line, white, set from the reading side.
        val titleTop = body.wordsTop
        PosterKit.put(c, tl, if (page.rtl) panel.right - 60f - tl.width else panel.left + 60f, titleTop)
        val underY = titleTop + tl.height + 30f
        val under = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 9f; color = GOLD; strokeCap = Paint.Cap.ROUND }
        if (page.rtl) c.drawLine(panel.right - 60f - 150f, underY, panel.right - 60f, underY, under)
        else c.drawLine(panel.left + 60f, underY, panel.left + 210f, underY, under)
        msgLayout?.let { PosterKit.put(c, it, panel.left + 60f, underY + 40f) }
        val pill = RectF(102f, foot.pillTop, W - 102f, foot.pillTop + 168f)
        PosterKit.phonePill(page, pill, disc = 0xFF16244F.toInt(), discDark = 0xFF0B1220.toInt(), size = 64f)
        PosterKit.address(page, foot.addressCy, colour = 0xD9FFFFFF.toInt())
        PosterKit.mark(page, 0x59FFFFFF, under = foot.addressCy)
        return PosterKit.Out(tp.textSize, tl.lineCount, mp?.textSize ?: 0f, msgLayout?.lineCount ?: 0,
            PosterMotion.Spec(aurora = PosterMotion.Aurora(intArrayOf(0xFF5B83FF.toInt(), 0xFFF3CF6A.toInt(), 0xFF7A5BFF.toInt()),
                if (page.contact.any) listOf(panel, pill) else listOf(panel))))
    }

    // ---------------------------------------------------------------- Offer

    private fun offer(page: Page): PosterKit.Out {
        val c = page.c
        // What the foot does not need, the coin and the gaps take (PosterBody, 19 Nov 2026); the light and the rays
        // come from the coin wherever it stands.
        val foot = PosterBody.foot(page.contact.any, PosterKit.addressLines(page), page.mark != null, 1530f, 1784f)
        val body = PosterBody.offer(foot.slack, page.fields.offerDays > 0)
        val coin = PosterKit.rect(body.coin)
        val sun = coin.centerY()
        val bg = Paint()
        bg.shader = RadialGradient(540f, sun, 1350f, intArrayOf(0xFFC62A2E.toInt(), 0xFF8E1B1B.toInt(), 0xFF4A0A0D.toInt()),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W, H, bg)
        // A sunburst from the coin.
        val ray = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x12FFFFFF }
        for (k in 0 until 24) {
            val a0 = Math.toRadians(k * 15.0)
            val a1 = Math.toRadians(k * 15.0 + 7.0)
            val p = Path().apply {
                moveTo(540f, sun)
                lineTo(540f + 1600f * kotlin.math.cos(a0).toFloat(), sun + 1600f * kotlin.math.sin(a0).toFloat())
                lineTo(540f + 1600f * kotlin.math.cos(a1).toFloat(), sun + 1600f * kotlin.math.sin(a1).toFloat())
                close()
            }
            c.drawPath(p, ray)
        }
        PosterKit.halo(c, 540f, sun, 470f * body.scale, 0x66FFD27A)
        PosterKit.header(page, top = 60f, sealSize = 120f, nameColour = 0xFFFFF4E0.toInt(),
            inner = 0xFF9E1F23.toInt(), innerDark = 0xFF4A0A0D.toInt())
        val head = PosterKit.foilHeadline(page, page.title, if (page.urdu) 150f else 120f, 64f, body.headCy)
        page.drawHero(coin, Hero.OFFER.rect) { fc -> PosterFlat.coin(page.context, fc, 540f, 790f, 300f, page.fields.offerPercent) }
        // What is on offer, big and white under the coin, in the room left above
        // the days tag (Nastaliq stands taller than Latin: measured, not assumed).
        val on = page.message
        var msgSize = 0f
        val tagTop = body.tagTop
        val room = RectF(90f, body.roomTop, W - 90f, body.roomBottom)
        if (on.isNotBlank()) {
            val mp = PosterKit.textPaint(page.context, on, if (page.urdu) 84f else 70f, 0xFFFFFFFF.toInt(), true, page.locale, page.urdu)
            mp.setShadowLayer(18f, 0f, 8f, 0x66000000)
            var l = PosterKit.fitBlock(on, mp, 900, page.rtl, 2, 40f, 1.0f) { page.messageCut = true }
            while (l.height > room.height() && mp.textSize > 40f) {
                mp.textSize -= 4f
                l = PosterKit.fitBlock(on, mp, 900, page.rtl, 2, 40f, 1.0f) { page.messageCut = true }
            }
            PosterKit.put(c, l, 90f, room.centerY() - l.height / 2f)
            msgSize = mp.textSize
        }
        // "Only for 3 days", on a gold-edged tag.
        if (page.fields.offerDays > 0) {
            val days = com.innovation313.roshankhata.data.Digits.quantity(page.context.resources, R.plurals.poster_offer_days,
                page.fields.offerDays, page.fields.offerDays)
            val dp = PosterKit.textPaint(page.context, days, if (page.urdu) 44f else 38f, PosterKit.GOLD, true, page.locale, page.urdu)
            dp.textAlign = Paint.Align.CENTER
            PosterKit.fitWidth(dp, days, 700f, 24f)
            PosterKit.fitInk(dp, days, 68f, 24f)
            val tw = dp.measureText(days) + 90f
            val tag = RectF(540f - tw / 2, tagTop, 540f + tw / 2, tagTop + 84f)
            c.drawRoundRect(tag, 42f, 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33000000 })
            c.drawRoundRect(tag, 42f, 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = 0xB3F3CF6A.toInt() })
            PosterKit.inkLine(c, days, dp, 540f, tag.centerY())
        }
        PosterKit.phonePill(page, RectF(102f, foot.pillTop, W - 102f, foot.pillTop + 170f), disc = 0xFF9E1F23.toInt(), discDark = 0xFF4A0A0D.toInt())
        PosterKit.address(page, foot.addressCy, colour = 0xD9FFF4E0.toInt())
        PosterKit.mark(page, 0x66FFF4E0, under = foot.addressCy)
        if (!page.animated) {
            // The still picture's confetti, at rest.
            val fall = Paint(Paint.ANTI_ALIAS_FLAG)
            for ((k, p) in listOf(110f to 640f, 960f to 520f, 70f to 1160f, 1010f to 1130f, 480f to 215f, 820f to 230f, 70f to 900f).withIndex()) {
                fall.color = intArrayOf(0xFFF3CF6A.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF8A80.toInt())[k % 3]
                c.save(); c.rotate(k * 37f, p.first, p.second); c.drawRect(p.first - 9f, p.second - 13f, p.first + 9f, p.second + 13f, fall); c.restore()
            }
        }
        return PosterKit.Out(head.first.textSize, head.second.layout?.lineCount ?: 1, msgSize, if (on.isBlank()) 0 else 1,
            PosterMotion.Spec(glint = head.second, confetti = true), hero = coin)
    }

    // ---------------------------------------------------------------- Jumu'ah

    private fun jumma(page: Page): PosterKit.Out {
        val c = page.c
        ground(c, intArrayOf(0xFF0F5238.toInt(), 0xFF0A3D2A.toInt(), 0xFF06261B.toInt()), floatArrayOf(0f, 0.5f, 1f))
        // A scalloped gold edge along the top.
        val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f; color = 0xCCE7C268.toInt() }
        var x = 0f
        while (x < W) { c.drawArc(RectF(x, -30f, x + 60f, 30f), 0f, 180f, false, edge); x += 60f }
        // Light rising behind the mosque.
        PosterKit.halo(c, 540f, 1180f, 620f, 0x40F3CF6A)
        val ray = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x0FFFE9A8 }
        for (k in 0 until 18) {
            val a0 = Math.toRadians(180.0 + k * 10.0)
            val a1 = Math.toRadians(180.0 + k * 10.0 + 4.0)
            c.drawPath(Path().apply {
                moveTo(540f, 1560f)
                lineTo(540f + 1500f * kotlin.math.cos(a0).toFloat(), 1560f + 1500f * kotlin.math.sin(a0).toFloat())
                lineTo(540f + 1500f * kotlin.math.cos(a1).toFloat(), 1560f + 1500f * kotlin.math.sin(a1).toFloat())
                close()
            }, ray)
        }
        val head = PosterKit.foilHeadline(page, page.title, if (page.urdu) 170f else 140f, 72f, 300f)
        val pill = RectF(110f, 460f, W - 110f, 600f)
        PosterKit.glass(c, pill, radius = 70f, fill = 0x14FFFFFF)
        val msg = PosterKit.message(page, page.message, pill.centerY(), 0xFFF6EBD0.toInt(), if (page.urdu) 42f else 38f, lines = 2,
            width = (pill.width() - 80f).toInt(), floor = 26f)
        page.drawHero(Hero.JUMMA.rect) { fc -> PosterFlat.mosque(fc, 540f, 1570f, 790f) }
        // The ground line the mosque stands on.
        c.drawLine(110f, 1590f, W - 110f, 1590f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 6f
            shader = LinearGradient(110f, 0f, W - 110f, 0f, intArrayOf(0x00E7C268, 0xFFE7C268.toInt(), 0x00E7C268), null, Shader.TileMode.CLAMP)
        })
        // One block (PosterFoot), kept below the mosque's ground line (y = 1590, 6 thick) with a margin.
        PosterKit.foot(page, str(page, R.string.poster_from), 1690f, topLimit = 1604f, sealSize = 120f)
        return out(head, msg, PosterMotion.Spec(glint = head.second, embers = RectF(80f, 680f, 1000f, 1600f)))
    }

    // ---------------------------------------------------------------- 14 August

    private val AZADI_FLAG = RectF(213f, 207f, 905f, 668f)
    private val AZADI_FIREWORKS = listOf(PointF(100f, 780f), PointF(980f, 340f), PointF(975f, 790f))

    private fun azadi(page: Page): PosterKit.Out {
        val c = page.c
        ground(c, intArrayOf(0xFF0E6A38.toInt(), 0xFF0B5A2F.toInt(), 0xFF053019.toInt()), floatArrayOf(0f, 0.45f, 1f))
        PosterKit.halo(c, 560f, 470f, 700f, 0x33FFFFFF)
        PosterFlat.flagPole(c, 200f, 150f, 860f)
        if (!page.animated) {
            // The still picture: the flag at rest and the bursts mid-air.
            val cache = PosterMotion.Cache()
            PosterMotion.flag(c, PosterMotion.Flag(AZADI_FLAG), 0f, cache)
            cache.clear()
            val burst = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 4f; strokeCap = Paint.Cap.ROUND }
            for ((k, p) in AZADI_FIREWORKS.withIndex()) {
                burst.color = intArrayOf(0xCCFFFFFF.toInt(), 0xCC9EF0B8.toInt(), 0xCCF3CF6A.toInt())[k % 3]
                for (i in 0 until 16) {
                    val a = 2 * Math.PI * i / 16
                    c.drawLine(p.x + (40 * kotlin.math.cos(a)).toFloat(), p.y + (40 * kotlin.math.sin(a)).toFloat(),
                        p.x + (80 * kotlin.math.cos(a)).toFloat(), p.y + (80 * kotlin.math.sin(a)).toFloat(), burst)
                }
            }
        }
        // The date: the day in large white figures, the month in gold, in reading order.
        val date = str(page, R.string.poster_azadi_date)
        val m = Regex("""^\s*(\d+)\s*(.*)$""").find(date)
        if (m != null) {
            val day = m.groupValues[1]
            val month = m.groupValues[2]
            val dp = com.innovation313.roshankhata.desktop.gfx.TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(InvoiceFonts.sora(page.context), Typeface.BOLD); textSize = 260f; color = 0xFFFFFFFF.toInt()
                setShadowLayer(30f, 0f, 12f, 0x66000000)
            }
            val mp = PosterKit.textPaint(page.context, month, if (page.urdu) 170f else 130f, PosterKit.GOLD, true, page.locale, page.urdu)
            if (!PosterKit.hasArabic(month)) mp.typeface = Typeface.create(InvoiceFonts.playfairDisplay(page.context), Typeface.BOLD)
            mp.setShadowLayer(24f, 0f, 10f, 0x66000000)
            val gap = 34f
            val total = dp.measureText(day) + gap + mp.measureText(month)
            val start = (W - total) / 2
            dp.textAlign = Paint.Align.LEFT; mp.textAlign = Paint.Align.LEFT
            val cy = 1000f
            // Both words stand on one line. Latin shares the figures' baseline; Nastaliq's
            // ink ends where the figures' does (centred by ink, the tall gaf stroke of
            // "اگست" made it sit low).
            val db = Rect().also { dp.getTextBounds(day, 0, day.length, it) }
            val mb = Rect().also { mp.getTextBounds(month, 0, month.length, it) }
            val dayBase = PosterKit.inkBaseline(day, dp, cy)
            val monthBase = if (PosterKit.hasArabic(month)) dayBase + db.bottom - mb.bottom else dayBase
            if (page.rtl) {
                c.drawText(month, start, monthBase, mp)
                c.drawText(day, start + mp.measureText(month) + gap, dayBase, dp)
            } else {
                c.drawText(day, start, dayBase, dp)
                c.drawText(month, start + dp.measureText(day) + gap, monthBase, mp)
            }
        } else {
            PosterKit.foilHeadline(page, date, 200f, 80f, 1000f)
        }
        val title = page.title.ifBlank { " " }
        val tp = PosterKit.textPaint(page.context, title, if (page.urdu) 118f else 96f, 0xFFFFFFFF.toInt(), true, page.locale, page.urdu)
        if (!page.urdu && !PosterKit.hasArabic(title)) tp.typeface = Typeface.create(InvoiceFonts.playfairDisplay(page.context), Typeface.BOLD)
        tp.setShadowLayer(24f, 0f, 10f, 0x80000000.toInt())
        val tl = PosterKit.fitBlock(title, tp, 960, page.rtl, 2, 56f, 1.0f)
        PosterKit.put(c, tl, 60f, 1248f - tl.height / 2f)
        val msg = PosterKit.message(page, page.message, 1420f, PosterKit.GOLD, if (page.urdu) 58f else 50f, lines = 1, width = 900)
        // One block (PosterFoot), under the one-line message (it ends near y = 1450).
        PosterKit.foot(page, str(page, R.string.poster_from), 1680f, topLimit = 1470f,
            fromColour = 0xFFB8F0CF.toInt(), inner = 0xFF0E6A38.toInt(), innerDark = 0xFF053019.toInt())
        return PosterKit.Out(tp.textSize, tl.lineCount, msg?.paint?.textSize ?: 0f, msg?.lineCount ?: 0,
            PosterMotion.Spec(flag = PosterMotion.Flag(AZADI_FLAG), fireworks = PosterMotion.Fireworks(AZADI_FIREWORKS)))
    }
}
