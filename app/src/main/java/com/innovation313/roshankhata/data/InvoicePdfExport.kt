package com.innovation313.roshankhata.data

import android.content.Context
import com.innovation313.roshankhata.R
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.NumberWords
import com.innovation313.roshankhata.ui.amountInWords
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.innovation313.roshankhata.ui.dot

/**
 * Renders a saved [Invoice] as a printable PDF, in whichever of the ten
 * finalised template designs the invoice was made with. Two so far — see
 * the class doc on [Invoice] for why a template is a print choice only and
 * touches nothing about the ledger.
 *
 * Same mechanism as [PdfExport] (native android.graphics.pdf.PdfDocument,
 * hand-drawn on a Canvas, no external library), on purpose: one PDF engine
 * in this app, not two.
 *
 * The finalised HTML/CSS mockups use web fonts this app does not bundle
 * (Sora, Fraunces, IBM Plex Mono, Playfair Display). Android's own
 * sans-serif/serif/monospace families stand in for them here — chosen to
 * keep each template's actual character (T1's bold grotesque headings, T10's
 * monospace receipt feel), not to match the mockup pixel for pixel.
 */
object InvoicePdfExport {

    private const val PAGE_W_A4 = 595
    private const val PAGE_H_A4 = 842
    private const val MARGIN = 40f

    private val timeFmt get() = DateWords.formatter("h:mm a")

    /**
     * A money figure with thousand separators but no "Rs" — the mockups'
     * own convention for a line item (the currency is established once, at
     * the totals), reusing [Format.money]'s rounding rule rather than a
     * second one that could drift from it.
     */
    private fun numberOnly(value: Double): String = Format.money(value).removePrefix(Currency.symbol).trim()

    /**
     * Draws [bmp] centred inside [box], scaled to fit without stretching —
     * a signature is naturally wide and short, a stamp closer to square,
     * and forcing either into a shape it isn't is what made an earlier
     * version of this look cramped and distorted.
     */
    private fun drawBitmapFit(c: Canvas, bmp: Bitmap, box: RectF) {
        if (box.width() <= 0f || box.height() <= 0f) return
        val bmpAspect = bmp.width.toFloat() / bmp.height.toFloat()
        val boxAspect = box.width() / box.height()
        val w: Float
        val h: Float
        if (bmpAspect > boxAspect) {
            w = box.width(); h = w / bmpAspect
        } else {
            h = box.height(); w = h * bmpAspect
        }
        val left = box.centerX() - w / 2f
        val top = box.centerY() - h / 2f
        PdfRtl.drawBitmap(c,
            bmp, null,
            Rect(left.toInt(), top.toInt(), (left + w).toInt(), (top + h).toInt()),
            null
        )
    }

    fun build(context: Context, invoice: Invoice, items: List<InvoiceItem>): File? {
        // Its dates in the language of its words (BC-2761).
        return DateWords.inLanguageOf(context.sheetLanguage()) { when (invoice.templateId) {
            2 -> buildBlackGold(context, invoice, items)
            3 -> buildModernGradient(context, invoice, items)
            4 -> buildGreenRetail(context, invoice, items)
            5 -> buildMinimalSlate(context, invoice, items)
            6 -> buildIndigoTech(context, invoice, items)
            7 -> buildWarmOrange(context, invoice, items)
            8 -> buildClassicCream(context, invoice, items)
            9 -> buildCrimsonBold(context, invoice, items)
            10 -> buildThermalReceipt(context, invoice, items)
            else -> buildTealCorporate(context, invoice, items)
        } }
    }

    /**
     * A live preview while filling in the form — the owner asked for this
     * after comparing it to the Dukan Card screen, where typing updates the
     * design as you go.
     *
     * Deliberately not a second drawing routine: this renders the SAME PDF
     * [build] would produce and rasterises its first page with
     * [android.graphics.pdf.PdfRenderer]. Two drawing implementations for
     * one template is exactly the kind of drift this app's own history
     * warns about (the Zakat screen computing the same figure two ways and
     * disagreeing) — here there is only ever one, so the preview cannot show
     * something the actual PDF would not.
     *
     * @return null on any failure — a blank preview area is the correct
     *         result of nothing typed yet, not a crash.
     */
    fun renderPreviewBitmap(context: Context, invoice: Invoice, items: List<InvoiceItem>, scale: Float = 2f): android.graphics.Bitmap? {
        return try {
            // Inside the try (23 Dec 2026): a page that could not be drawn threw past it and closed the app from a preview.
            val file = build(context, invoice, items) ?: return null
            android.os.ParcelFileDescriptor.open(
                file, android.os.ParcelFileDescriptor.MODE_READ_ONLY
            ).use { pfd ->
                android.graphics.pdf.PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount == 0) return null
                    renderer.openPage(0).use { page ->
                        // 2x the PDF's own point size — sharp enough on a phone
                        // screen without rendering something absurdly large for
                        // what is, after all, just a preview.
                        val bmp = android.graphics.Bitmap.createBitmap(
                            (page.width * scale).toInt().coerceAtLeast(1), (page.height * scale).toInt().coerceAtLeast(1),
                            android.graphics.Bitmap.Config.ARGB_8888
                        )
                        bmp.eraseColor(Color.WHITE)
                        page.render(
                            bmp, null, null,
                            android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                        )
                        bmp
                    }
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun outputFile(context: Context, invoice: Invoice): File {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        // Letters and digits of every script, with their vowel marks (23 Oct 2026, the review:
        // an Urdu name was stripped to nothing and every file was "INV-000123_Customer.pdf").
        val fileSafe = { s: String -> s.replace(Regex("[^\\p{L}\\p{M}\\p{N} ]"), "").trim().replace(Regex("\\s+"), "_").take(60) }
        val safeName = fileSafe(invoice.customerName).ifEmpty { fileSafe(context.getString(R.string.customer)) }
        return File(dir, "${numberInFileName(invoice.invoiceNumber)}_${safeName.ifEmpty { "Customer" }}.pdf")
    }

    /**
     * A document's number as a file name may hold it (22 Dec 2026): "2026/27-15" was read as a folder that is not there,
     * and that bill could never be printed. Only the file's name: the paper prints the number as written.
     */
    internal fun numberInFileName(number: String): String =
        number.trim().replace(Regex("[^\\p{L}\\p{M}\\p{N}\\-_]"), "-").ifEmpty { "doc" }

    // ==================== T1 — Teal Corporate ====================

    /**
     * T1 "Teal Corporate" — the full-featured design, redrawn to the
     * finalised mockup rather than approximated: a gradient header band with
     * the shop monogram, Bill To and Invoice Details as two labelled
     * columns, a real items table with a dark header row and zebra rows, a
     * payment-info box beside a totals stack ending in a filled TOTAL bar,
     * amount-in-words in its own tinted strip, and a bordered signature box.
     *
     * Palette is the mockup's own (see the invoice-templates spec): #0F2A2A
     * ink, #0C6B6B primary into #12908C, #F1F8F7 box fill, #E4EDEC rules.
     */
    /**
     * The full-featured design, built on [InvoiceTemplateKit] rather than
     * drawing its own header/table/totals/signature — this IS the base the
     * other eight templates are built on, so its own code is now the
     * shared pieces plus this template's own palette and fonts, not a
     * standalone 300-line function any more.
     *
     * Fonts and palette straight from the finalised mockup spec: Sora for
     * headings, IBM Plex Mono for numbers and money; #0F2A2A ink, #0C6B6B
     * into #12908C for the band, #F1F8F7 box fill, #E4EDEC rules.
     */
    private fun buildTealCorporate(context: Context, invoice: Invoice, items: List<InvoiceItem>, of: Int = 0): File? {
        val palette = InvoiceTemplateKit.Palette(
            ink = 0xFF0F2A2A.toInt(),
            primary = 0xFF0C6B6B.toInt(),
            primaryEnd = 0xFF0E7672.toInt(),
            muted = 0xFF5A6C6B.toInt(),
            ruleColor = 0xFFE4EDEC.toInt(),
            boxFill = 0xFFF1F8F7.toInt(),
            zebra = 0xFFF9FCFC.toInt()
        )
        val fonts = InvoiceTemplateKit.Fonts(
            heading = InvoiceFonts.sora(context),
            mono = InvoiceFonts.ibmPlexMono(context),
            monoBold = InvoiceFonts.ibmPlexMonoBold(context)
        )

        // Which document this is (schema 40): its heading, and whether it prints prices at all (a challan does not).
        val heading = InvoiceTemplateKit.Labels(context).heading(invoice.kind)
        val prices = DocKind.showsPrices(invoice.kind)

        val doc = PdfDocument()
        val left = MARGIN
        val right = PAGE_W_A4 - MARGIN

        var pageNo = 1
        var page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
        var c = page.canvas

        fun newPage(): Pair<Canvas, Float> {
            endPage(context, doc, page, invoice, palette, of)
            pageNo++
            page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
            c = page.canvas
            val bandY = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
            return c to bandY
        }

        var y = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
        y = InvoiceTemplateKit.drawBillToAndMeta(c, context, palette, fonts, left, right, y, invoice)

        val (tableCanvas, tableY) = InvoiceTemplateKit.drawItemsTable(
            c, context, palette, fonts, left, right, y, PAGE_H_A4 - 250f, items, extraColumn = null, showPrices = prices
        ) { newPage() }
        c = tableCanvas
        y = tableY + 18f

        val totals = invoice.totals(items)

        if (y > PAGE_H_A4 - 240f || y + InvoiceTemplateKit.totalsRoom(context, fonts, left, right, invoice, totals) > PAGE_H_A4 - 44f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawPaymentAndTotals(c, context, palette, fonts, left, right, y, invoice, totals)
        if (prices) y = InvoiceTemplateKit.drawAmountInWords(c, context, palette, fonts, left, right, y, totals.grandTotal)

        if (y + InvoiceTemplateKit.closingRoom(context, fonts, left, right, invoice) > PAGE_H_A4 - 96f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawTermsAndSignature(c, context, palette, fonts, left, right, y, invoice)

        val finalState = drawMakerStrip(context, doc, page, c, y, palette, invoice, of)
        page = finalState.first
        c = finalState.second

        moreThanOne(doc, of)?.let { return buildTealCorporate(context, invoice, items, it) }
        return writeAndClose(doc, outputFile(context, invoice))
    }

    // ==================== T2 — Black & Gold Executive ====================

    /**
     * The premium design from the spec — near-black sheet, gold rules and
     * headings, Playfair Display for the serif headings a jeweller's
     * letterhead wants, IBM Plex Mono for weights and money.
     *
     * Two spec details worth stating rather than silently following:
     *
     * The mockup lists a "Wazan" (weight) column. It is NOT drawn here,
     * because there is no weight field on an invoice item to fill it —
     * drawing an always-empty column would look broken. Weight is already
     * expressible with what exists: quantity 12.5 with unit "gram" prints
     * as "12.5 gram" in the Qty column, which is what a jeweller actually
     * writes. A real weight field can be added later if the owner wants
     * one separate from quantity.
     *
     * The mockup also says "no tax field". That is a description of the
     * jeweller use-case, not a rule this template should enforce by
     * hiding a number: a tax amount that is IN the grand total but not
     * shown would make the arithmetic impossible to follow. A shop that
     * never charges tax turns it off in Invoice Settings, which hides it
     * everywhere including here — the correct place for that choice.
     */
    private fun buildBlackGold(context: Context, invoice: Invoice, items: List<InvoiceItem>, of: Int = 0): File? {
        val palette = InvoiceTemplateKit.Palette(
            ink = 0xFFEDE3C8.toInt(),          // cream text ON the dark sheet
            primary = 0xFFD4B15A.toInt(),      // gold
            primaryEnd = 0xFFB08D3A.toInt(),   // deeper gold, for the band's gradient
            muted = 0xFFA8926A.toInt(),
            ruleColor = 0xFF37311F.toInt(),
            boxFill = 0xFF1F1B14.toInt(),      // barely-lighter than the sheet, so the box reads without glowing
            zebra = 0xFF1A1710.toInt(),
            gradient = true,
            pageBackground = 0xFF141310.toInt(),
            // Gold band, near-black text on it — the one place white would
            // be wrong on this template.
            onPrimary = 0xFF141310.toInt(),
            onPrimaryMuted = 0xFF2E2511.toInt(),
            // The table header is gold too, not the page's cream "ink".
            tableHeaderFill = 0xFFD4B15A.toInt(),
            onTableHeader = 0xFF141310.toInt()
        )
        val fonts = InvoiceTemplateKit.Fonts(
            heading = InvoiceFonts.playfairDisplay(context),
            mono = InvoiceFonts.ibmPlexMono(context),
            monoBold = InvoiceFonts.ibmPlexMonoBold(context)
        )

        // Which document this is (schema 40): its heading, and whether it prints prices at all (a challan does not).
        val heading = InvoiceTemplateKit.Labels(context).heading(invoice.kind)
        val prices = DocKind.showsPrices(invoice.kind)

        val doc = PdfDocument()
        val left = MARGIN
        val right = PAGE_W_A4 - MARGIN

        var pageNo = 1
        var page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
        var c = page.canvas
        InvoiceTemplateKit.fillPage(c, palette, PAGE_W_A4, PAGE_H_A4)

        fun newPage(): Pair<Canvas, Float> {
            endPage(context, doc, page, invoice, palette, of)
            pageNo++
            page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
            c = page.canvas
            // Before anything else — a continuation page left white would
            // be a jarring break in the middle of a dark document.
            InvoiceTemplateKit.fillPage(c, palette, PAGE_W_A4, PAGE_H_A4)
            val bandY = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
            return c to bandY
        }

        var y = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
        y = InvoiceTemplateKit.drawBillToAndMeta(c, context, palette, fonts, left, right, y, invoice)

        val (tableCanvas, tableY) = InvoiceTemplateKit.drawItemsTable(
            c, context, palette, fonts, left, right, y, PAGE_H_A4 - 250f, items, extraColumn = null, showPrices = prices
        ) { newPage() }
        c = tableCanvas
        y = tableY + 18f

        val totals = invoice.totals(items)

        if (y > PAGE_H_A4 - 240f || y + InvoiceTemplateKit.totalsRoom(context, fonts, left, right, invoice, totals) > PAGE_H_A4 - 44f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawPaymentAndTotals(c, context, palette, fonts, left, right, y, invoice, totals)
        if (prices) y = InvoiceTemplateKit.drawAmountInWords(c, context, palette, fonts, left, right, y, totals.grandTotal)

        if (y + InvoiceTemplateKit.closingRoom(context, fonts, left, right, invoice) > PAGE_H_A4 - 96f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawTermsAndSignature(c, context, palette, fonts, left, right, y, invoice)

        val finalState = drawMakerStrip(context, doc, page, c, y, palette, invoice, of)
        page = finalState.first
        c = finalState.second

        moreThanOne(doc, of)?.let { return buildBlackGold(context, invoice, items, it) }
        return writeAndClose(doc, outputFile(context, invoice))
    }

    // ==================== T3 — Modern Gradient ====================

    /**
     * The bright, modern design from the spec — violet through magenta into
     * pink across the header band, Manrope's rounded shapes for headings.
     * Aimed at a salon or a newer shop rather than a wholesale trader.
     *
     * The spec describes this one as "no bank clutter, discount only, no
     * tax". Neither is enforced by hiding data, for the same reason stated
     * on T2: a shop that does not use tax or bank details simply has them
     * unset, and every one of those blocks already prints only when it has
     * a value. So an owner who wants the clean look gets it automatically,
     * while an owner who deliberately entered a payment QR still sees it —
     * rather than the template silently dropping something they set on
     * purpose. Invoice Settings is where a feature gets turned off.
     */
    private fun buildModernGradient(context: Context, invoice: Invoice, items: List<InvoiceItem>, of: Int = 0): File? {
        val palette = InvoiceTemplateKit.Palette(
            ink = 0xFF1E1630.toInt(),
            primary = 0xFF6D28D9.toInt(),      // violet
            primaryEnd = 0xFFDB2777.toInt(),   // pink
            primaryMid = 0xFFA21CAF.toInt(),   // magenta, the middle stop
            muted = 0xFF6B6480.toInt(),
            ruleColor = 0xFFEDE4F5.toInt(),
            boxFill = 0xFFF7F0FB.toInt(),
            zebra = 0xFFFBF7FD.toInt(),
            // The table header takes the violet end of the sweep rather than
            // the page's near-black ink, keeping the whole sheet in one
            // family instead of a dark bar cutting across a bright design.
            tableHeaderFill = 0xFF6D28D9.toInt(),
            onPrimaryMuted = Color.WHITE
        )
        val fonts = InvoiceTemplateKit.Fonts(
            heading = InvoiceFonts.manrope(context),
            headingBold = InvoiceFonts.manropeBold(context),
            mono = InvoiceFonts.ibmPlexMono(context),
            monoBold = InvoiceFonts.ibmPlexMonoBold(context)
        )

        // Which document this is (schema 40): its heading, and whether it prints prices at all (a challan does not).
        val heading = InvoiceTemplateKit.Labels(context).heading(invoice.kind)
        val prices = DocKind.showsPrices(invoice.kind)

        val doc = PdfDocument()
        val left = MARGIN
        val right = PAGE_W_A4 - MARGIN

        var pageNo = 1
        var page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
        var c = page.canvas

        fun newPage(): Pair<Canvas, Float> {
            endPage(context, doc, page, invoice, palette, of)
            pageNo++
            page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
            c = page.canvas
            val bandY = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
            return c to bandY
        }

        var y = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
        y = InvoiceTemplateKit.drawBillToAndMeta(c, context, palette, fonts, left, right, y, invoice)

        val (tableCanvas, tableY) = InvoiceTemplateKit.drawItemsTable(
            c, context, palette, fonts, left, right, y, PAGE_H_A4 - 250f, items, extraColumn = null, showPrices = prices
        ) { newPage() }
        c = tableCanvas
        y = tableY + 18f

        val totals = invoice.totals(items)

        if (y > PAGE_H_A4 - 240f || y + InvoiceTemplateKit.totalsRoom(context, fonts, left, right, invoice, totals) > PAGE_H_A4 - 44f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawPaymentAndTotals(c, context, palette, fonts, left, right, y, invoice, totals)
        if (prices) y = InvoiceTemplateKit.drawAmountInWords(c, context, palette, fonts, left, right, y, totals.grandTotal)

        if (y + InvoiceTemplateKit.closingRoom(context, fonts, left, right, invoice) > PAGE_H_A4 - 96f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawTermsAndSignature(c, context, palette, fonts, left, right, y, invoice)

        val finalState = drawMakerStrip(context, doc, page, c, y, palette, invoice, of)
        page = finalState.first
        c = finalState.second

        moreThanOne(doc, of)?.let { return buildModernGradient(context, invoice, items, it) }
        return writeAndClose(doc, outputFile(context, invoice))
    }

    // ==================== T4 — Green Retail ====================

    /**
     * The everyday shop counter design from the spec — a flat green band
     * rather than a gradient, generous tints, aimed at a general store
     * handing a bill across the counter.
     *
     * Its spec line is "Scan-to-Pay QR + Tax + JazzCash/EasyPaisa,
     * compact". Every one of those already works through the shared kit
     * and Business Profile — the QR and JazzCash row print whenever those
     * are set, tax whenever it has a value. So this template does not add
     * mechanism for them; it is the palette and typography that make it
     * the retail-counter design rather than the wholesale one.
     *
     * FONT SUBSTITUTION, stated rather than hidden: the spec asks for
     * Inter, which is not bundled. Manrope is used instead — the closest
     * neutral sans of the four fonts that ARE bundled, and much nearer
     * Inter than Sora's more geometric shapes. Bundling Inter as a fifth
     * family is a small change if the difference ever matters.
     */
    private fun buildGreenRetail(context: Context, invoice: Invoice, items: List<InvoiceItem>, of: Int = 0): File? {
        val palette = InvoiceTemplateKit.Palette(
            ink = 0xFF123524.toInt(),
            primary = 0xFF15803D.toInt(),
            // Flat band, not a sweep: the spec calls this one compact and
            // plain next to T3's bright gradient, so primaryEnd matches
            // primary and gradient stays off.
            primaryEnd = 0xFF15803D.toInt(),
            muted = 0xFF5D7366.toInt(),
            ruleColor = 0xFFDCE8E0.toInt(),
            boxFill = 0xFFEAF6EE.toInt(),
            zebra = 0xFFF4FAF6.toInt(),
            gradient = false,
            onPrimaryMuted = 0xFFF1FAF5.toInt(),
            // Header bar in the same green as the band rather than the
            // page's dark ink — one colour family across the sheet, the
            // same reasoning T3 used for its violet bar.
            tableHeaderFill = 0xFF15803D.toInt()
        )
        val fonts = InvoiceTemplateKit.Fonts(
            heading = InvoiceFonts.manrope(context),
            headingBold = InvoiceFonts.manropeBold(context),
            mono = InvoiceFonts.ibmPlexMono(context),
            monoBold = InvoiceFonts.ibmPlexMonoBold(context)
        )

        // Which document this is (schema 40): its heading, and whether it prints prices at all (a challan does not).
        val heading = InvoiceTemplateKit.Labels(context).heading(invoice.kind)
        val prices = DocKind.showsPrices(invoice.kind)

        val doc = PdfDocument()
        val left = MARGIN
        val right = PAGE_W_A4 - MARGIN

        var pageNo = 1
        var page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
        var c = page.canvas

        fun newPage(): Pair<Canvas, Float> {
            endPage(context, doc, page, invoice, palette, of)
            pageNo++
            page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
            c = page.canvas
            val bandY = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
            return c to bandY
        }

        var y = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
        y = InvoiceTemplateKit.drawBillToAndMeta(c, context, palette, fonts, left, right, y, invoice)

        val (tableCanvas, tableY) = InvoiceTemplateKit.drawItemsTable(
            c, context, palette, fonts, left, right, y, PAGE_H_A4 - 250f, items, extraColumn = null, showPrices = prices
        ) { newPage() }
        c = tableCanvas
        y = tableY + 18f

        val totals = invoice.totals(items)

        if (y > PAGE_H_A4 - 240f || y + InvoiceTemplateKit.totalsRoom(context, fonts, left, right, invoice, totals) > PAGE_H_A4 - 44f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawPaymentAndTotals(c, context, palette, fonts, left, right, y, invoice, totals)
        if (prices) y = InvoiceTemplateKit.drawAmountInWords(c, context, palette, fonts, left, right, y, totals.grandTotal)

        if (y + InvoiceTemplateKit.closingRoom(context, fonts, left, right, invoice) > PAGE_H_A4 - 96f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawTermsAndSignature(c, context, palette, fonts, left, right, y, invoice)

        val finalState = drawMakerStrip(context, doc, page, c, y, palette, invoice, of)
        page = finalState.first
        c = finalState.second

        moreThanOne(doc, of)?.let { return buildGreenRetail(context, invoice, items, it) }
        return writeAndClose(doc, outputFile(context, invoice))
    }

    // ==================== T5 — Minimal Slate ====================

    /**
     * The lightest design of the ten — the spec's own framing is "saada &
     * saaf", print-friendly, least ink. Aimed at a stationery or book shop
     * printing a lot of bills on its own printer, where a full-colour band
     * across every page is a real running cost, not just a look.
     *
     * That is why this is the one template with bandFilled = false: the
     * letterhead is plain text over a hairline rather than a filled block.
     * Zebra striping is switched off the same way, by setting it to the
     * page colour — no code branch needed, the row fill simply becomes
     * invisible. The table header keeps a light slate tint with dark text
     * instead of a solid dark bar, and the TOTAL bar stays filled: it is
     * small, and it is the one figure that should be impossible to miss.
     */
    private fun buildMinimalSlate(context: Context, invoice: Invoice, items: List<InvoiceItem>, of: Int = 0): File? {
        val palette = InvoiceTemplateKit.Palette(
            ink = 0xFF1E2530.toInt(),
            primary = 0xFF334155.toInt(),
            primaryEnd = 0xFF334155.toInt(),   // same value — no sweep on a flat design
            muted = 0xFF5D6B80.toInt(),
            ruleColor = 0xFFE8ECF1.toInt(),
            boxFill = 0xFFF6F8FA.toInt(),
            zebra = Color.WHITE,               // striping off, without a code branch
            gradient = false,
            bandFilled = false,
            // No coloured band to sit on, so the letterhead text uses the
            // page's own ink and muted colours.
            onPrimary = 0xFF1E2530.toInt(),
            onPrimaryMuted = 0xFF5D6B80.toInt(),
            tableHeaderFill = 0xFFEDF1F5.toInt(),
            onTableHeader = 0xFF1E2530.toInt(),
            onTotalBar = Color.WHITE
        )
        val fonts = InvoiceTemplateKit.Fonts(
            heading = InvoiceFonts.sora(context),
            mono = InvoiceFonts.ibmPlexMono(context),
            monoBold = InvoiceFonts.ibmPlexMonoBold(context)
        )

        // Which document this is (schema 40): its heading, and whether it prints prices at all (a challan does not).
        val heading = InvoiceTemplateKit.Labels(context).heading(invoice.kind)
        val prices = DocKind.showsPrices(invoice.kind)

        val doc = PdfDocument()
        val left = MARGIN
        val right = PAGE_W_A4 - MARGIN

        var pageNo = 1
        var page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
        var c = page.canvas

        fun newPage(): Pair<Canvas, Float> {
            endPage(context, doc, page, invoice, palette, of)
            pageNo++
            page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
            c = page.canvas
            val bandY = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
            return c to bandY
        }

        var y = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
        y = InvoiceTemplateKit.drawBillToAndMeta(c, context, palette, fonts, left, right, y, invoice)

        val (tableCanvas, tableY) = InvoiceTemplateKit.drawItemsTable(
            c, context, palette, fonts, left, right, y, PAGE_H_A4 - 250f, items, extraColumn = null, showPrices = prices
        ) { newPage() }
        c = tableCanvas
        y = tableY + 18f

        val totals = invoice.totals(items)

        if (y > PAGE_H_A4 - 240f || y + InvoiceTemplateKit.totalsRoom(context, fonts, left, right, invoice, totals) > PAGE_H_A4 - 44f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawPaymentAndTotals(c, context, palette, fonts, left, right, y, invoice, totals)
        if (prices) y = InvoiceTemplateKit.drawAmountInWords(c, context, palette, fonts, left, right, y, totals.grandTotal)

        if (y + InvoiceTemplateKit.closingRoom(context, fonts, left, right, invoice) > PAGE_H_A4 - 96f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawTermsAndSignature(c, context, palette, fonts, left, right, y, invoice)

        val finalState = drawMakerStrip(context, doc, page, c, y, palette, invoice, of)
        page = finalState.first
        c = finalState.second

        moreThanOne(doc, of)?.let { return buildMinimalSlate(context, invoice, items, it) }
        return writeAndClose(doc, outputFile(context, invoice))
    }

    // ==================== T6 — Indigo Tech ====================

    /**
     * For a mobile or computer shop — indigo through to a lighter indigo,
     * Sora's technical shapes for headings.
     *
     * The spec gives this template a Serial/IMEI column and a warranty box.
     * NEITHER is drawn, for the same reason T2's Wazan column was not:
     * there is no serial-number field and no warranty field on an invoice
     * item to fill them, so both would print permanently empty, which looks
     * broken rather than professional. A serial number is perfectly
     * writable today in the item name ("Redmi 13C — IMEI 3517..."), and a
     * warranty line belongs in Terms, which prints on every template
     * already. Both become real columns the day the data model carries
     * them, and the kit's ExtraColumn hook is waiting for exactly that.
     */
    private fun buildIndigoTech(context: Context, invoice: Invoice, items: List<InvoiceItem>, of: Int = 0): File? {
        val palette = InvoiceTemplateKit.Palette(
            ink = 0xFF1A1E3A.toInt(),
            primary = 0xFF3730A3.toInt(),
            primaryEnd = 0xFF5458E8.toInt(),
            primaryMid = 0xFF4F46E5.toInt(),
            muted = 0xFF656A90.toInt(),
            ruleColor = 0xFFE3E5F7.toInt(),
            boxFill = 0xFFEEF0FE.toInt(),
            zebra = 0xFFF8F9FF.toInt(),
            tableHeaderFill = 0xFF3730A3.toInt(),
            onPrimaryMuted = 0xFFF0F1FE.toInt()
        )
        val fonts = InvoiceTemplateKit.Fonts(
            heading = InvoiceFonts.sora(context),
            mono = InvoiceFonts.ibmPlexMono(context),
            monoBold = InvoiceFonts.ibmPlexMonoBold(context)
        )

        // Which document this is (schema 40): its heading, and whether it prints prices at all (a challan does not).
        val heading = InvoiceTemplateKit.Labels(context).heading(invoice.kind)
        val prices = DocKind.showsPrices(invoice.kind)

        val doc = PdfDocument()
        val left = MARGIN
        val right = PAGE_W_A4 - MARGIN

        var pageNo = 1
        var page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
        var c = page.canvas
        InvoiceTemplateKit.fillPage(c, palette, PAGE_W_A4, PAGE_H_A4)

        fun newPage(): Pair<Canvas, Float> {
            endPage(context, doc, page, invoice, palette, of)
            pageNo++
            page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
            c = page.canvas
            InvoiceTemplateKit.fillPage(c, palette, PAGE_W_A4, PAGE_H_A4)
            val bandY = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
            return c to bandY
        }

        var y = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
        y = InvoiceTemplateKit.drawBillToAndMeta(c, context, palette, fonts, left, right, y, invoice)

        val (tableCanvas, tableY) = InvoiceTemplateKit.drawItemsTable(
            c, context, palette, fonts, left, right, y, PAGE_H_A4 - 250f, items, extraColumn = null, showPrices = prices
        ) { newPage() }
        c = tableCanvas
        y = tableY + 18f

        val totals = invoice.totals(items)

        if (y > PAGE_H_A4 - 240f || y + InvoiceTemplateKit.totalsRoom(context, fonts, left, right, invoice, totals) > PAGE_H_A4 - 44f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawPaymentAndTotals(c, context, palette, fonts, left, right, y, invoice, totals)
        if (prices) y = InvoiceTemplateKit.drawAmountInWords(c, context, palette, fonts, left, right, y, totals.grandTotal)

        if (y + InvoiceTemplateKit.closingRoom(context, fonts, left, right, invoice) > PAGE_H_A4 - 96f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawTermsAndSignature(c, context, palette, fonts, left, right, y, invoice)

        val finalState = drawMakerStrip(context, doc, page, c, y, palette, invoice, of)
        page = finalState.first
        c = finalState.second

        moreThanOne(doc, of)?.let { return buildIndigoTech(context, invoice, items, it) }
        return writeAndClose(doc, outputFile(context, invoice))
    }

    // ==================== T7 — Warm Orange ====================

    /**
     * For a bakery or restaurant — a warm orange sweep, Manrope's rounded
     * shapes, which suit food service better than anything sharper.
     *
     * The spec asks for a service charge and a table/order number. Neither
     * needs new machinery: a service charge IS the additional-charge field
     * (label it "Service Charge" and it prints in the totals exactly where
     * it should), and a table or order number goes in the invoice number or
     * the note. Adding parallel fields for those would duplicate what the
     * invoice already carries.
     */
    private fun buildWarmOrange(context: Context, invoice: Invoice, items: List<InvoiceItem>, of: Int = 0): File? {
        val palette = InvoiceTemplateKit.Palette(
            ink = 0xFF3A2410.toInt(),
            primary = 0xFFC2410C.toInt(),
            primaryEnd = 0xFFC94D0D.toInt(),
            primaryMid = 0xFFC2410C.toInt(),
            muted = 0xFF836850.toInt(),
            ruleColor = 0xFFF6E3D3.toInt(),
            boxFill = 0xFFFFF1E6.toInt(),
            zebra = 0xFFFFFAF5.toInt(),
            tableHeaderFill = 0xFFC2410C.toInt(),
            onPrimaryMuted = Color.WHITE
        )
        val fonts = InvoiceTemplateKit.Fonts(
            heading = InvoiceFonts.manrope(context),
            headingBold = InvoiceFonts.manropeBold(context),
            mono = InvoiceFonts.ibmPlexMono(context),
            monoBold = InvoiceFonts.ibmPlexMonoBold(context)
        )

        // Which document this is (schema 40): its heading, and whether it prints prices at all (a challan does not).
        val heading = InvoiceTemplateKit.Labels(context).heading(invoice.kind)
        val prices = DocKind.showsPrices(invoice.kind)

        val doc = PdfDocument()
        val left = MARGIN
        val right = PAGE_W_A4 - MARGIN

        var pageNo = 1
        var page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
        var c = page.canvas
        InvoiceTemplateKit.fillPage(c, palette, PAGE_W_A4, PAGE_H_A4)

        fun newPage(): Pair<Canvas, Float> {
            endPage(context, doc, page, invoice, palette, of)
            pageNo++
            page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
            c = page.canvas
            InvoiceTemplateKit.fillPage(c, palette, PAGE_W_A4, PAGE_H_A4)
            val bandY = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
            return c to bandY
        }

        var y = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
        y = InvoiceTemplateKit.drawBillToAndMeta(c, context, palette, fonts, left, right, y, invoice)

        val (tableCanvas, tableY) = InvoiceTemplateKit.drawItemsTable(
            c, context, palette, fonts, left, right, y, PAGE_H_A4 - 250f, items, extraColumn = null, showPrices = prices
        ) { newPage() }
        c = tableCanvas
        y = tableY + 18f

        val totals = invoice.totals(items)

        if (y > PAGE_H_A4 - 240f || y + InvoiceTemplateKit.totalsRoom(context, fonts, left, right, invoice, totals) > PAGE_H_A4 - 44f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawPaymentAndTotals(c, context, palette, fonts, left, right, y, invoice, totals)
        if (prices) y = InvoiceTemplateKit.drawAmountInWords(c, context, palette, fonts, left, right, y, totals.grandTotal)

        if (y + InvoiceTemplateKit.closingRoom(context, fonts, left, right, invoice) > PAGE_H_A4 - 96f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawTermsAndSignature(c, context, palette, fonts, left, right, y, invoice)

        val finalState = drawMakerStrip(context, doc, page, c, y, palette, invoice, of)
        page = finalState.first
        c = finalState.second

        moreThanOne(doc, of)?.let { return buildWarmOrange(context, invoice, items, it) }
        return writeAndClose(doc, outputFile(context, invoice))
    }

    // ==================== T8 — Classic Cream ====================

    /**
     * For a consultant or a law office — a cream sheet, bronze rules, and
     * Playfair Display's serif throughout.
     *
     * This is the only template with a centred letterhead: shop name,
     * address, then INVOICE stacked down the middle rather than the usual
     * name-left / INVOICE-right split. That arrangement is what makes a
     * formal document read as formal, which is this design's entire
     * purpose, so it is a real option on the shared header rather than
     * something faked with spacing.
     */
    private fun buildClassicCream(context: Context, invoice: Invoice, items: List<InvoiceItem>, of: Int = 0): File? {
        val palette = InvoiceTemplateKit.Palette(
            ink = 0xFF2B2721.toInt(),
            primary = 0xFF8A6D3B.toInt(),
            primaryEnd = 0xFF8A6D3B.toInt(),
            muted = 0xFF77633A.toInt(),
            ruleColor = 0xFFE8DFCC.toInt(),
            boxFill = 0xFFF5EFE1.toInt(),
            zebra = 0xFFFAF6EC.toInt(),
            gradient = false,
            bandFilled = false,
            centeredHeader = true,
            pageBackground = 0xFFFBF8F1.toInt(),
            // No filled band on this one, so the letterhead uses the page's
            // own ink and bronze rather than light-on-colour.
            onPrimary = 0xFF2B2721.toInt(),
            onPrimaryMuted = 0xFF77633A.toInt(),
            tableHeaderFill = 0xFFF0E8D6.toInt(),
            onTableHeader = 0xFF2B2721.toInt(),
            onTotalBar = Color.WHITE
        )
        val fonts = InvoiceTemplateKit.Fonts(
            heading = InvoiceFonts.playfairDisplay(context),
            mono = InvoiceFonts.ibmPlexMono(context),
            monoBold = InvoiceFonts.ibmPlexMonoBold(context)
        )

        // Which document this is (schema 40): its heading, and whether it prints prices at all (a challan does not).
        val heading = InvoiceTemplateKit.Labels(context).heading(invoice.kind)
        val prices = DocKind.showsPrices(invoice.kind)

        val doc = PdfDocument()
        val left = MARGIN
        val right = PAGE_W_A4 - MARGIN

        var pageNo = 1
        var page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
        var c = page.canvas
        InvoiceTemplateKit.fillPage(c, palette, PAGE_W_A4, PAGE_H_A4)

        fun newPage(): Pair<Canvas, Float> {
            endPage(context, doc, page, invoice, palette, of)
            pageNo++
            page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
            c = page.canvas
            InvoiceTemplateKit.fillPage(c, palette, PAGE_W_A4, PAGE_H_A4)
            val bandY = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
            return c to bandY
        }

        var y = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
        y = InvoiceTemplateKit.drawBillToAndMeta(c, context, palette, fonts, left, right, y, invoice)

        val (tableCanvas, tableY) = InvoiceTemplateKit.drawItemsTable(
            c, context, palette, fonts, left, right, y, PAGE_H_A4 - 250f, items, extraColumn = null, showPrices = prices
        ) { newPage() }
        c = tableCanvas
        y = tableY + 18f

        val totals = invoice.totals(items)

        if (y > PAGE_H_A4 - 240f || y + InvoiceTemplateKit.totalsRoom(context, fonts, left, right, invoice, totals) > PAGE_H_A4 - 44f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawPaymentAndTotals(c, context, palette, fonts, left, right, y, invoice, totals)
        if (prices) y = InvoiceTemplateKit.drawAmountInWords(c, context, palette, fonts, left, right, y, totals.grandTotal)

        if (y + InvoiceTemplateKit.closingRoom(context, fonts, left, right, invoice) > PAGE_H_A4 - 96f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawTermsAndSignature(c, context, palette, fonts, left, right, y, invoice)

        val finalState = drawMakerStrip(context, doc, page, c, y, palette, invoice, of)
        page = finalState.first
        c = finalState.second

        moreThanOne(doc, of)?.let { return buildClassicCream(context, invoice, items, it) }
        return writeAndClose(doc, outputFile(context, invoice))
    }

    // ==================== T9 — Crimson Bold ====================

    /**
     * For a sports or garments shop — a flat crimson band over near-black
     * ink, deliberately louder than the other nine.
     *
     * The spec gives this one a size/colour tag column. Not drawn, for the
     * same reason as T6's IMEI column and T2's Wazan column: no such field
     * exists on an invoice item, so it would print permanently empty. Size
     * and colour are written in the item name today ("Shirt — L, Blue"),
     * which is what a garments shop writes on paper anyway.
     */
    private fun buildCrimsonBold(context: Context, invoice: Invoice, items: List<InvoiceItem>, of: Int = 0): File? {
        val palette = InvoiceTemplateKit.Palette(
            ink = 0xFF2B1015.toInt(),
            primary = 0xFFDC2626.toInt(),
            primaryEnd = 0xFFDC2626.toInt(),
            muted = 0xFF7C5B5F.toInt(),
            ruleColor = 0xFFF2E2E4.toInt(),
            boxFill = 0xFFFEE2E2.toInt(),
            zebra = 0xFFFEF7F7.toInt(),
            gradient = false,
            tableHeaderFill = 0xFF2B1015.toInt(),
            onPrimaryMuted = 0xFFFFF5F5.toInt()
        )
        val fonts = InvoiceTemplateKit.Fonts(
            heading = InvoiceFonts.sora(context),
            mono = InvoiceFonts.ibmPlexMono(context),
            monoBold = InvoiceFonts.ibmPlexMonoBold(context)
        )

        // Which document this is (schema 40): its heading, and whether it prints prices at all (a challan does not).
        val heading = InvoiceTemplateKit.Labels(context).heading(invoice.kind)
        val prices = DocKind.showsPrices(invoice.kind)

        val doc = PdfDocument()
        val left = MARGIN
        val right = PAGE_W_A4 - MARGIN

        var pageNo = 1
        var page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
        var c = page.canvas
        InvoiceTemplateKit.fillPage(c, palette, PAGE_W_A4, PAGE_H_A4)

        fun newPage(): Pair<Canvas, Float> {
            endPage(context, doc, page, invoice, palette, of)
            pageNo++
            page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, pageNo).create())
            c = page.canvas
            InvoiceTemplateKit.fillPage(c, palette, PAGE_W_A4, PAGE_H_A4)
            val bandY = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
            return c to bandY
        }

        var y = InvoiceTemplateKit.drawHeaderBand(c, context, palette, fonts, PAGE_W_A4, left, right, heading = heading, cancelled = InvoiceTemplateKit.cancelled(invoice))
        y = InvoiceTemplateKit.drawBillToAndMeta(c, context, palette, fonts, left, right, y, invoice)

        val (tableCanvas, tableY) = InvoiceTemplateKit.drawItemsTable(
            c, context, palette, fonts, left, right, y, PAGE_H_A4 - 250f, items, extraColumn = null, showPrices = prices
        ) { newPage() }
        c = tableCanvas
        y = tableY + 18f

        val totals = invoice.totals(items)

        if (y > PAGE_H_A4 - 240f || y + InvoiceTemplateKit.totalsRoom(context, fonts, left, right, invoice, totals) > PAGE_H_A4 - 44f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawPaymentAndTotals(c, context, palette, fonts, left, right, y, invoice, totals)
        if (prices) y = InvoiceTemplateKit.drawAmountInWords(c, context, palette, fonts, left, right, y, totals.grandTotal)

        if (y + InvoiceTemplateKit.closingRoom(context, fonts, left, right, invoice) > PAGE_H_A4 - 96f) {
            val fresh = newPage()
            c = fresh.first
            y = fresh.second
        }
        y = InvoiceTemplateKit.drawTermsAndSignature(c, context, palette, fonts, left, right, y, invoice)

        val finalState = drawMakerStrip(context, doc, page, c, y, palette, invoice, of)
        page = finalState.first
        c = finalState.second

        moreThanOne(doc, of)?.let { return buildCrimsonBold(context, invoice, items, it) }
        return writeAndClose(doc, outputFile(context, invoice))
    }

    // ==================== T10 — Thermal Receipt ====================

    /**
     * The narrow 80mm-style receipt: monospace, centred, dashed dividers.
     * No bank box (a thermal counter sale is cash-in-hand, not invoiced to
     * an account) — discount and tax lines still show when set.
     */
    private fun buildThermalReceipt(context: Context, invoice: Invoice, items: List<InvoiceItem>): File? {
        val pageW = 226 // ~80mm at 72dpi
        val pad = 16f

        val totals = invoice.totals(items)
        // Which document this is (schema 40): a quotation or a challan on the roll says so under the shop's
        // name (an invoice says nothing more, as before), and a challan prints no rate, total or payment.
        val kind = invoice.kind
        val prices = DocKind.showsPrices(kind)
        val gone = InvoiceTemplateKit.cancelled(invoice)
        // The rule of the A4 designs (L120, BC-3253): a credit note or a cancelled paper asks for no money.
        val askingMoney = InvoiceTemplateKit.asksMoney(invoice)
        // The time is when the paper was written; a bill dated another day has none to give (R7a-19).
        val timed = com.innovation313.roshankhata.data.DayMath.startOfDay(invoice.createdAt) == com.innovation313.roshankhata.data.DayMath.startOfDay(invoice.invoiceDate)

        // Height is computed, not guessed — a thermal roll has no fixed page,
        // and the alternative (a fixed too-short page) would silently cut the
        // receipt off mid-item.
        var estimatedH = 210f
        // Wrapped the way the drawing below wraps (one helper, so estimate and drawing agree — L121/L122).
        val roll = pageW - 2 * pad
        val mBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = InvoiceFonts.ibmPlexMonoBold(context); textSize = 9f }
        val mSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 8f }
        val mTerms = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = InvoiceFonts.ibmPlexMono(context); textSize = 8f }
        val mWords = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = InvoiceFonts.ibmPlexMono(context); textSize = 9f }
        estimatedH += items.sumOf { InvoiceTemplateKit.wrapLines(it.itemName, mBold, roll, 2).size.coerceAtLeast(1) * 11 + 15 + (if (it.batchNumber.isNullOrBlank()) 0 else 11) }
        estimatedH += BusinessProfile.businessAddress(context)?.let { (InvoiceTemplateKit.wrapLines(it, mSub, roll, 3).size - 1).coerceAtLeast(0) * 10f } ?: 0f
        if (prices) estimatedH += InvoiceTemplateKit.wrapLines(NumberWords.amountInWords(context, totals.grandTotal), mWords, roll, 12).size * 12f
        if (rollStamp(context)) estimatedH += 50f
        if (kind != DocKind.INVOICE) estimatedH += 14f
        if (gone) estimatedH += 26f
        val who = InvoiceTemplateKit.wrapLines(invoice.customerName, mBold, roll, 2)
        if (who.isNotEmpty()) estimatedH += 13f + who.size * 12f
        // A line whose sum and total do not fit side by side takes one more row (R7a-20).
        val sumOf = { item: InvoiceItem -> "${Format.qty(item.quantity, item.unit)} \u00d7 ${numberOnly(item.rate)}" }
        val apart = { item: InvoiceItem -> prices && mWords.measureText(sumOf(item)) + 8f + mWords.measureText(numberOnly(item.lineTotal)) > roll }
        estimatedH += items.count { apart(it) } * 11f
        if (BusinessProfile.strn(context) != null) estimatedH += 11f
        if (invoice.dueDate != null) estimatedH += 13f
        if (prices && totals.discountAmount > 0) estimatedH += 12f
        if (prices && totals.taxAmount > 0) estimatedH += 12f
        if (prices && totals.additionalCharge != 0.0) estimatedH += 12f
        if (invoice.receivedAmount != null) estimatedH += 24f
        if (BusinessProfile.loadSignature(context) != null) estimatedH += 36f
        // The heading, rule and gap of the amount in words, whose lines are measured above.
        estimatedH += 45f
        val bankLines = listOfNotNull(
            BusinessProfile.bankName(context), BusinessProfile.bankAccountTitle(context),
            BusinessProfile.bankIban(context), BusinessProfile.bankJazzCash(context)
        // Its label's line, and a long value's own under it (as drawn below).
        ).sumOf { 1 + InvoiceTemplateKit.wrapLines(it, mWords, roll, 2).size }
        if (askingMoney && (bankLines > 0 || BusinessProfile.hasQr(context))) {
            estimatedH += 35f + bankLines * 12f
            if (BusinessProfile.hasQr(context)) estimatedH += 70f
        }
        val footerLineCount = listOfNotNull(invoice.note, BusinessProfile.termsAndConditions(context)).size
        if (footerLineCount > 0) {
            estimatedH += 32f + listOfNotNull(invoice.note?.takeIf { it.isNotBlank() }, BusinessProfile.termsAndConditions(context))
                .sumOf { InvoiceTemplateKit.paragraphs(it, mTerms, roll).size * 11 + 3 }
        }
        // The download banner at the very end: 10 above it, its own height, 6 below.
        estimatedH += 16f + PdfBranding.COMPACT_BANNER_HEIGHT
        val pageH = estimatedH.toInt().coerceAtLeast(400)

        val doc = PdfDocument()
        val page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val c = page.canvas

        val center = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER; color = Color.BLACK
        }
        val shopName = Paint(center).apply {
            textSize = 12f; typeface = Typeface.create(InvoiceFonts.sora(context), Typeface.BOLD)
        }
        val shopSub = Paint(center).apply { textSize = 8f; color = 0xFF777777.toInt() }
        val mono = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = InvoiceFonts.ibmPlexMono(context); textSize = 9f; color = Color.BLACK
        }
        val monoR = Paint(mono).apply { textAlign = Paint.Align.RIGHT }
        val monoGrey = Paint(mono).apply { color = 0xFF555555.toInt() }
        val monoGreyR = Paint(monoGrey).apply { textAlign = Paint.Align.RIGHT }
        val monoBold = Paint(mono).apply { typeface = InvoiceFonts.ibmPlexMonoBold(context) }
        val grandPaint = Paint(mono).apply {
            typeface = InvoiceFonts.ibmPlexMonoBold(context); textSize = 11f
        }
        val grandPaintR = Paint(grandPaint).apply { textAlign = Paint.Align.RIGHT }
        val dueR = Paint(monoR).apply { typeface = InvoiceFonts.ibmPlexMonoBold(context) }
        // The roll's one column of money, the grand total in it: one line of last digits on a mirrored roll too.
        val widest = maxOf(
            PdfRtl.widestOf(monoR, items.map { numberOnly(it.lineTotal) } + listOf(numberOnly(totals.subtotal), "-" + numberOnly(totals.discountAmount), numberOnly(totals.taxAmount), numberOnly(totals.received))),
            PdfRtl.widestOf(grandPaintR, listOf(Format.money(totals.grandTotal))),
            PdfRtl.widestOf(dueR, listOf("\u2212 " + numberOnly(totals.balanceDue)).filter { com.innovation313.roshankhata.data.Money.isNegative(totals.balanceDue) })
        )
        val dash = Paint().apply {
            color = 0xFFBBBBBB.toInt(); strokeWidth = 0.7f
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(2f, 2f), 0f)
        }

        val cx = pageW / 2f
        var y = 22f
        // The receipt's words in the app's language (see InvoiceTemplateKit.Labels).
        val labels = InvoiceTemplateKit.Labels(context)

        InvoiceTemplateKit.drawFit(c, BusinessProfile.businessName(context)?.takeIf { it.isNotBlank() } ?: "", cx, y, shopName, pageW - 2 * pad)
        if (kind != DocKind.INVOICE) {
            y += 14f
            PdfRtl.drawText(c, labels.heading(kind), cx, y, Paint(shopName).apply { textSize = 10f })
        }
        // A roll has no colour to lean on: a cancelled paper says it white on black, right across (BC-3253).
        if (gone) {
            y += 8f
            c.drawRect(pad, y, pageW - pad, y + 18f, Paint().apply { color = Color.BLACK })
            PdfRtl.drawText(c, labels.cancelled, cx, y + 13f, Paint(shopName).apply { textSize = 11f; color = Color.WHITE })
            y += 18f
        }
        BusinessProfile.businessAddress(context)?.let {
            InvoiceTemplateKit.wrapLines(it, shopSub, pageW - 2 * pad, 3).forEachIndexed { i, line ->
                y += if (i == 0) 12f else 10f
                PdfRtl.drawText(c, line, cx, y, shopSub)
            }
        }
        BusinessProfile.strn(context)?.let {
            y += 11f
            PdfRtl.drawText(c, "${BusinessProfile.taxLabel(context)}: $it", cx, y, shopSub)
        }
        BusinessProfile.businessPhone(context)?.let {
            y += 11f
            PdfRtl.drawText(c, Format.ltr(it), cx, y, shopSub)
        }

        y += 16f
        c.drawLine(pad, y, pageW - pad, y, dash)
        y += 16f

        PdfRtl.drawText(c, "${labels.numberFor(kind)}:", pad, y, mono)
        PdfRtl.drawText(c, invoice.invoiceNumber, pageW - pad, y, monoR)
        y += 13f
        PdfRtl.drawText(c, "${labels.date}:", pad, y, mono)
        PdfRtl.drawText(c, Format.dateOnly(invoice.invoiceDate), pageW - pad, y, monoR)
        invoice.dueDate?.let {
            y += 13f
            PdfRtl.drawText(c, "${labels.dueDate}:", pad, y, mono)
            PdfRtl.drawText(c, Format.dateOnly(it), pageW - pad, y, monoR)
        }
        if (timed) {
            y += 13f
            PdfRtl.drawText(c, "${labels.time}:", pad, y, mono)
            PdfRtl.drawText(c, timeFmt.format(Date(invoice.createdAt)), pageW - pad, y, monoR)
        }
        // Whose paper it is (R7a-18): every A4 design says it, the roll did not.
        if (who.isNotEmpty()) {
            y += 13f
            PdfRtl.drawText(c, "${labels.billTo}:", pad, y, monoGrey)
            who.forEach { line -> y += 12f; PdfRtl.drawText(c, line, pad, y, monoBold) }
        }

        y += 16f
        c.drawLine(pad, y, pageW - pad, y, dash)
        y += 16f

        items.forEach { item ->
            InvoiceTemplateKit.wrapLines(item.itemName, monoBold, pageW - 2 * pad, 2).forEachIndexed { i, line ->
                if (i > 0) y += 11f
                PdfRtl.drawText(c, line, pad, y, monoBold)
            }
            item.batchNumber?.trim()?.takeIf { it.isNotEmpty() }?.let {
                y += 11f
                InvoiceTemplateKit.drawFit(c, context.getString(R.string.batch_label, it), pad, y, monoGrey, roll)
            }
            y += 11f
            if (prices) {
                InvoiceTemplateKit.drawFit(c, sumOf(item), pad, y, monoGrey, roll)
                if (apart(item)) y += 11f
                PdfRtl.drawFigure(c, numberOnly(item.lineTotal), pageW - pad, y, monoGreyR, widest)
            } else {
                PdfRtl.drawText(c, Format.qty(item.quantity, item.unit), pageW - pad, y, monoGreyR)
            }
            y += 15f
        }

        c.drawLine(pad, y, pageW - pad, y, dash)
        y += 16f

        // Same rule as the A4 templates: only when something sits between it
        // and the total, otherwise it just repeats the total.
        if (prices && InvoiceTemplateKit.showSubtotal(totals)) {
            PdfRtl.drawText(c, labels.subtotal, pad, y, mono)
            PdfRtl.drawFigure(c, numberOnly(totals.subtotal), pageW - pad, y, monoR, widest)
            y += 13f
        }
        if (prices && totals.discountAmount > 0) {
            PdfRtl.drawText(c, labels.discount, pad, y, mono)
            PdfRtl.drawFigure(c, "-" + numberOnly(totals.discountAmount), pageW - pad, y, monoR, widest)
            y += 13f
        }
        if (prices && totals.taxAmount > 0) {
            PdfRtl.drawText(c, labels.tax, pad, y, mono)
            PdfRtl.drawFigure(c, numberOnly(totals.taxAmount), pageW - pad, y, monoR, widest)
            y += 13f
        }
        if (prices && totals.additionalCharge != 0.0) {
            val charge = (if (totals.additionalCharge < 0) "\u2212 " else "") + numberOnly(kotlin.math.abs(totals.additionalCharge))
            InvoiceTemplateKit.drawFit(c, invoice.additionalChargeLabel?.takeIf { it.isNotBlank() } ?: labels.extraCharges, pad, y, mono, roll - monoR.measureText(charge) - 6f)
            PdfRtl.drawFigure(c, charge, pageW - pad, y, monoR, widest)
            y += 13f
        }
        if (prices) {
            y += 4f
            c.drawLine(pad, y, pageW - pad, y, dash)
            y += 15f
            PdfRtl.drawText(c, labels.total, pad, y, grandPaint)
            PdfRtl.drawFigure(c, Format.money(totals.grandTotal), pageW - pad, y, grandPaintR, widest)
            y += 12f
        }
        if (prices && invoice.receivedAmount != null) {
            PdfRtl.drawText(c, labels.received, pad, y, mono)
            PdfRtl.drawFigure(c, numberOnly(totals.received), pageW - pad, y, monoR, widest)
            y += 13f
            PdfRtl.drawText(c, labels.balanceDue, pad, y, monoBold)
            // With its minus when more was received than the total (3 Nov 2026 audit, M04).
            PdfRtl.drawFigure(c, (if (com.innovation313.roshankhata.data.Money.isNegative(totals.balanceDue)) "\u2212 " else "") + numberOnly(totals.balanceDue), pageW - pad, y, dueR, widest)
            y += 12f
        }
        if (prices) {
            c.drawLine(pad, y, pageW - pad, y, dash)
            y += 16f
            PdfRtl.drawText(c, "${labels.amountInWords}:", pad, y, Paint(mono).apply { textSize = 8f; color = 0xFF555555.toInt() })
            y += 11f
            // Wrapped by hand, not left to overflow the receipt's own width —
            // the words for a large total are routinely longer than 226pt fits
            // on one line, unlike every other value on this narrow page.
            y = wrapMonoText(context, c, NumberWords.amountInWords(context, totals.grandTotal), pad, y, pageW - 2 * pad, 9f)
        }

        val bank = listOfNotNull(
            BusinessProfile.bankName(context)?.let { labels.bank to it },
            BusinessProfile.bankAccountTitle(context)?.let { labels.accountTitle to it },
            BusinessProfile.bankIban(context)?.let { "IBAN" to it },
            BusinessProfile.bankJazzCash(context)?.let { (if (com.innovation313.roshankhata.data.ShopCountry.current == com.innovation313.roshankhata.data.ShopCountry.PAKISTAN) "JazzCash" else context.getString(R.string.pay_wallet_label)) to it }
        )
        val qr = BusinessProfile.loadQr(context)
        if (askingMoney && (bank.isNotEmpty() || qr != null)) {
            y += 6f
            c.drawLine(pad, y, pageW - pad, y, dash)
            y += 16f
            PdfRtl.drawText(c, labels.paymentInfo, cx, y, Paint(shopSub).apply { color = Color.BLACK; isFakeBoldText = true })
            y += 13f
            bank.forEach { (label, value) ->
                PdfRtl.drawText(c, label, pad, y, monoGrey)
                // A long value (an account title) goes under its label, not over it.
                if (monoGrey.measureText(label) + 6f + monoGreyR.measureText(value) <= roll) {
                    PdfRtl.drawText(c, value, pageW - pad, y, monoGreyR)
                } else InvoiceTemplateKit.wrapLines(value, monoGreyR, roll, 2).forEach { line ->
                    y += 12f
                    PdfRtl.drawText(c, line, pageW - pad, y, monoGreyR)
                }
                y += 12f
            }
            qr?.let {
                y += 4f
                val qrSize = 64f
                drawBitmapFit(c, it, RectF(cx - qrSize / 2f, y, cx + qrSize / 2f, y + qrSize))
                y += qrSize + 6f
            }
        }

        val footerLines = listOfNotNull(
            invoice.note?.takeIf { it.isNotBlank() },
            BusinessProfile.termsAndConditions(context)
        )
        if (footerLines.isNotEmpty()) {
            y += 6f
            c.drawLine(pad, y, pageW - pad, y, dash)
            y += 14f
            PdfRtl.drawText(c, labels.terms, pad, y, Paint(mono).apply { textSize = 8f; isFakeBoldText = true })
            y += 12f
            footerLines.forEach {
                y = wrapMonoText(context, c, it, pad, y, pageW - 2 * pad, 8f)
                y += 3f
            }
        }

        y += 6f
        val availableW = pageW - 2 * pad
        BusinessProfile.loadSignature(context)?.let { signature ->
            val h = 30f
            drawBitmapFit(c, signature, RectF(pad, y, pageW - pad, y + h))
            y += h + 6f
        }
        // The roll carries no Roshan Khata seal; the shop's own stamp only when the owner chose it as the papers' seal.
        BusinessProfile.loadStamp(context)?.takeIf { rollStamp(context) }?.let { stamp ->
            val h = 40f
            drawBitmapFit(c, stamp, RectF(cx - availableW / 4f, y, cx + availableW / 4f, y + h))
            y += h + 10f
        }

        c.drawLine(pad, y, pageW - pad, y, dash)
        y += 16f
        PdfRtl.drawText(c, labels.thankYou, cx, y, shopSub)
        y += 11f
        PdfRtl.drawText(c, labels.visitAgain, cx, y, shopSub)
        y += 10f
        PdfBranding.drawDownloadBannerCompact(context, doc, c, pad, y, pageW - 2 * pad)

        doc.finishPage(page)
        return writeAndClose(doc, outputFile(context, invoice))
    }

    /**
     * Word-wraps [text] across lines no wider than [maxWidth], left-aligned
     * from [x] — for the thermal receipt's own narrow page, the one place
     * on this template where a value routinely needs more than one line,
     * unlike every fixed short label/value pair elsewhere on the receipt.
     * Returns the y position after the last line drawn.
     */
    private fun wrapMonoText(context: Context, c: Canvas, text: String, x: Float, startY: Float, maxWidth: Float, size: Float): Float {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = InvoiceFonts.ibmPlexMono(context); textSize = size; color = 0xFF333333.toInt()
        }
        var y = startY
        InvoiceTemplateKit.paragraphs(text, paint, maxWidth).forEach { line ->
            PdfRtl.drawText(c, line, x, y, paint)
            y += size + 3f
        }
        return y
    }

    // ==================== Shared ====================

    /**
     * The same maker's strip [PdfExport] carries — one mark, one place it is
     * built, so the two renderers cannot drift into two different footers.
     * Returns the page/canvas actually left open, since a strip that does
     * not fit starts one more page than the caller had.
     */
    /**
     * How many pages a finished drawing took, when it took more than one and was drawn without knowing ([of] 0): it is
     * let go and drawn once more with the count, so each sheet says "Page 1 of 3" (22 Dec 2026: three loose sheets of
     * one bill said nothing of each other). A bill of one page, nearly all of them, is drawn once and carries none.
     */
    private fun moreThanOne(doc: PdfDocument, of: Int): Int? {
        val count = doc.pages.size
        if (of != 0 || count < 2) return null
        doc.close()
        return count
    }

    /** Ends a page, with the document's number and "Page n of m" at its foot when there are several. */
    private fun endPage(
        context: Context, doc: PdfDocument, page: PdfDocument.Page, invoice: Invoice?, palette: InvoiceTemplateKit.Palette?, of: Int
    ) {
        if (of > 1) {
            val words = Digits.string(context.resources, R.string.pdf_stmt_page, doc.pages.size + 1, of)
            val number = invoice?.invoiceNumber.orEmpty()
            PdfRtl.drawText(
                page.canvas, if (number.isEmpty()) words else Format.ltr(number) dot words, PAGE_W_A4 / 2f, PAGE_H_A4 - 30f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 9f; textAlign = Paint.Align.CENTER; color = palette?.muted ?: 0xFF555555.toInt()
                }
            )
        }
        doc.finishPage(page)
    }

    /** The thermal roll's stamp: the shop's own, only when it is the papers' chosen seal (10 Nov 2026). */
    private fun rollStamp(context: Context): Boolean = InvoiceTemplateKit.sealToPrint(context) == SealChoice.OWN

    private fun drawMakerStrip(
        context: Context,
        doc: PdfDocument,
        pageIn: PdfDocument.Page,
        canvasIn: Canvas,
        yIn: Float,
        palette: InvoiceTemplateKit.Palette? = null,
        /** The document the seal names (its date and number); none, no seal. */
        invoice: Invoice? = null,
        of: Int = 0
    ): Pair<PdfDocument.Page, Canvas> {
        var page = pageIn
        var c = canvasIn
        // Sits at the foot of the page, where a footer belongs and where every
        // other report the app prints (ledger, business, register, inspector)
        // already puts it: PAGE_H - 96. It used to follow straight on from
        // the signature, so on a short invoice it hung mid-page, stuck to the
        // bill itself (owner's note, 30 Sep 2026).
        val bandTop = PAGE_H_A4 - 96f
        // The seal goes where the bill ends, at the end side - under its totals and signature, as a stamp is pressed
        // (10 Nov 2026, the owner: one place on every paper, never floating at the foot). With no room for it above
        // the strip, it and the strip go to the next page, the seal at that page's top.
        val size = InvoiceTemplateKit.SEAL_SIZE
        var sealTop = yIn + InvoiceTemplateKit.SEAL_GAP
        // No seal chosen (Business Profile): no room is kept for one.
        val sealed = invoice != null && InvoiceTemplateKit.sealToPrint(context) != SealChoice.NONE
        val room = if (sealed) sealTop + size + InvoiceTemplateKit.SEAL_GAP else yIn + 10f
        if (room > bandTop) {
            endPage(context, doc, page, invoice, palette, of)
            page = PdfRtl.startPage(context, doc, 
                PdfDocument.PageInfo.Builder(PAGE_W_A4, PAGE_H_A4, doc.pages.size + 1).create()
            )
            c = page.canvas
            // A dark design's strip page is filled like its others (8 Nov 2026 review, m76: it was left white).
            palette?.let { InvoiceTemplateKit.fillPage(c, it, PAGE_W_A4, PAGE_H_A4) }
            sealTop = MARGIN
        }

        // The Roshan Khata seal with this document's own date and number; on a dark design its ink is the page's text colour.
        invoice?.takeIf { sealed }?.let { inv ->
            InvoiceTemplateKit.drawDocumentSeal(
                c, context, PAGE_W_A4 - MARGIN - size / 2f, sealTop + size / 2f,
                size, Format.dateOnly(inv.invoiceDate).uppercase(), inv.invoiceNumber,
                ink = if (palette?.pageBackground != null) palette.ink else InvoiceTemplateKit.SEAL_INK,
                paper = palette?.pageBackground ?: 0xFFFFFFFF.toInt()
            )
        }

        // The app's invitation: logo, a line, and a DOWNLOAD button that
        // opens the Play listing (made tappable in writeAndClose).
        PdfBranding.drawDownloadBanner(context, doc, c, MARGIN, bandTop, PAGE_W_A4 - 2 * MARGIN)

        endPage(context, doc, page, invoice, palette, of)
        return page to c
    }

    private fun writeAndClose(doc: PdfDocument, file: File): File? {
        return try {
            FileOutputStream(file).use { doc.writeTo(it) }
            PdfBranding.applyLinks(doc, file)
            file
        } catch (e: Exception) {
            null
        } finally {
            doc.close()
        }
    }
}
