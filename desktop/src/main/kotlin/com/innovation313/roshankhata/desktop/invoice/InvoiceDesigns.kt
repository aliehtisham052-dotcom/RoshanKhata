package com.innovation313.roshankhata.desktop.invoice

import com.innovation313.roshankhata.data.Invoice
import com.innovation313.roshankhata.data.InvoiceItem
import com.innovation313.roshankhata.data.DesktopDatabase
import com.innovation313.roshankhata.desktop.CrashLog
import com.innovation313.roshankhata.desktop.gfx.PdfDocument
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.NumberWords
import com.innovation313.roshankhata.words.W
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.print.PageFormat
import java.awt.print.Printable

/** The phone's NumberWords call shape: the language from the number_words_language string. */
fun NumberWords.amountInWords(context: Context, amount: Double): String =
    amountInWords(context.getString(W.number_words_language), amount)

/** The phone's InvoiceLabels: "Discount (5%)" for a percent, plain "Discount" for an amount. */
fun Invoice.discountLabel(word: String): String =
    if (discountAmount != null) word else "$word (${Format.percent(discountPercent ?: 0.0)}%)"

/**
 * The ten invoice designs on the computer (Phase 10): the phone's own drawing
 * code (InvoicePdfExport, InvoiceTemplateKit — generated copies) run on the
 * gfx stand-in, so a Windows invoice is the phone's invoice, design for design.
 */
object InvoiceDesigns {

    /** The phone's order and names (InvoiceEditorActivity.templateIds). */
    val NAMES = listOf(
        1 to W.invoice_template_teal, 2 to W.invoice_template_black_gold, 3 to W.invoice_template_gradient,
        4 to W.invoice_template_green_retail, 5 to W.invoice_template_minimal_slate, 6 to W.invoice_template_indigo_tech,
        7 to W.invoice_template_warm_orange, 8 to W.invoice_template_classic_cream, 9 to W.invoice_template_crimson_bold,
        10 to W.invoice_template_thermal
    )

    /**
     * The invoice drawn in its design ([Invoice.templateId]); null if drawing failed, and the caller prints the plain
     * layout. Why is written to the error log (22 Dec 2026: the plain sheet came out and nothing anywhere said so).
     */
    fun pages(context: Context, invoice: Invoice, items: List<InvoiceItem>): PdfDocument? =
        runCatching { InvoicePdfExport.build(context, invoice, items) }
            .onFailure { e ->
                runCatching { CrashLog.write(DesktopDatabase.home(), "Invoice design ${invoice.templateId}: the plain layout was used (not a crash)", e) }
            }
            .getOrNull()?.takeIf { it.finished.isNotEmpty() }
}

/**
 * A finished set of pages to the printer (or "Microsoft Print to PDF"). Each
 * page keeps its own size in points: an A4 design fills an A4 sheet at 1:1,
 * and anything larger than the printable area is scaled down to fit, never
 * cut off. The narrow thermal design prints at its true width.
 */
class DocumentPrint(val doc: PdfDocument) : Printable {
    /** A piece of a page on one sheet of paper: points [from] to [to] down the page. */
    private class Piece(val page: PdfDocument.Page, val from: Double, val to: Double)

    private var piecesFor: Triple<Double, Double, Double>? = null
    private var pieces: List<Piece> = emptyList()

    /**
     * What goes on each sheet of [format]. A roll receipt longer than the paper goes on over the next sheets at its own size
     * (BC-3278: it was shrunk to one, 45 items at about 0.6), broken where no word stands.
     */
    @Synchronized
    private fun pieces(format: PageFormat): List<Piece> {
        val key = Triple(format.width, format.imageableWidth, format.imageableHeight)
        if (piecesFor != key) {
            pieces = doc.finished.flatMap { page ->
                val w = page.info.pageWidth.toDouble()
                val h = page.info.pageHeight.toDouble()
                val room = format.imageableHeight / minOf(1.0, format.imageableWidth / w)
                if (w > ROLL_WIDEST || h <= room || room < 72.0) listOf(Piece(page, 0.0, h)) else {
                    val blank = blankRows(page)
                    val out = ArrayList<Piece>()
                    var from = 0.0
                    while (h - from > room) {
                        val last = (from + room).toInt()
                        // The lowest white row that still fits, no more than a third of the sheet given up for it.
                        val cut = (last downTo (from + room * 2 / 3).toInt()).firstOrNull { blank.getOrElse(it) { false } }?.toDouble() ?: last.toDouble()
                        out += Piece(page, from, cut)
                        from = cut
                    }
                    out += Piece(page, from, h)
                    out
                }
            }
            piecesFor = key
        }
        return pieces
    }

    /** Which rows of [page], a point each, carry nothing. */
    private fun blankRows(page: PdfDocument.Page): BooleanArray {
        val img = java.awt.image.BufferedImage(page.info.pageWidth, page.info.pageHeight, java.awt.image.BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        try {
            g.color = java.awt.Color.WHITE
            g.fillRect(0, 0, img.width, img.height)
            page.canvas.replay(g)
        } finally { g.dispose() }
        return BooleanArray(img.height) { y -> (0 until img.width).all { x -> img.getRGB(x, y) and 0xF0F0F0 == 0xF0F0F0 } }
    }

    override fun print(graphics: Graphics, format: PageFormat, pageIndex: Int): Int {
        val piece = pieces(format).getOrNull(pageIndex) ?: return Printable.NO_SUCH_PAGE
        val g = graphics as Graphics2D
        val w = piece.page.info.pageWidth.toDouble()
        val h = piece.to - piece.from
        val fullSheet = w <= format.width + 1 && h <= format.height + 1 && w >= format.width * 0.9
        if (fullSheet) {
            // A4 on A4, at the paper's own corner: the design's 40pt margins already sit inside the printable area.
        } else {
            val scale = minOf(1.0, format.imageableWidth / w, format.imageableHeight / h)
            g.translate(format.imageableX, format.imageableY)
            if (scale < 1.0) g.scale(scale, scale)
        }
        g.translate(0.0, -piece.from)
        g.clipRect(0, piece.from.toInt(), w.toInt(), kotlin.math.ceil(h).toInt())
        piece.page.canvas.replay(g)
        return Printable.PAGE_EXISTS
    }

    private companion object {
        /** Wider than this is no roll: an A4 page stays one sheet, made to fit. */
        const val ROLL_WIDEST = 300.0
    }
}
