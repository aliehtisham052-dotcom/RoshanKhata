package com.innovation313.roshankhata.desktop

import java.awt.Color
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.print.PageFormat
import java.awt.print.Printable
import com.innovation313.roshankhata.ui.dotted

/**
 * A plain A4 table for printing (a price list, any list): the shop in the
 * band, a heading, the columns' names, then the rows, [ROWS_PER_PAGE] to a page.
 * The first column is text from the start side; the others are figures,
 * ending at their column's end. Mirrored for a right-to-left language.
 * Figure columns are as wide as their widest figure (60 to 95 points), so
 * the names keep the rest (25 Oct 2026, the audit: with five figure columns
 * the dues report's names had 56 points — "Muhammad…").
 * In the phone's documents' green and gold (Marhala 4, part 7: it was navy), with when it was made and the
 * page at every foot ([made]); a page holds 29 rows so a totals line and the foot always fit under them (a
 * full page of 32 put the totals at the paper's edge).
 */
class TablePrint(
    private val rtl: Boolean,
    private val shopName: String,
    private val heading: String,
    private val headers: List<String>,
    private val rows: List<List<String>>,
    /** A last row in bold under a rule (the dues report's totals), on the last page; null for none. */
    private val totals: List<String>? = null,
    /** "Roshan Khata · Generated …" for every page's foot ([madeLine]); null for none. */
    private val made: String? = null,
    private val pageWord: (page: Int, of: Int) -> String
) : Printable {

    private val pageW = 595.0
    private val pageH = 842.0
    private val margin = 36.0
    private val line = Color(0xE4, 0xE2, 0xDC)

    companion object {
        const val ROWS_PER_PAGE = 29

        /** The size (10 points or less) at which every figure fits: [need] is each one's width at 10 points and its room. */
        internal fun figureSize(need: List<Pair<Double, Double>>): Float {
            val scale = need.minOfOrNull { (w, room) -> if (w <= room || w <= 0.0) 1.0 else room / w } ?: 1.0
            return (10.0 * scale).toFloat().coerceIn(6f, 10f)
        }
    }

    private fun pages() = maxOf(1, (rows.size + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE)

    private fun Graphics2D.text(raw: String, x: Double, y: Double, end: Boolean = false, widest: Double = 0.0) {
        // The language's own digits when the owner chose them for printed sheets (21 Oct 2026).
        val s = com.innovation313.roshankhata.data.Digits.forPrint(raw)
        val w = PrintFonts.width(this, s)
        val left = when {
            !rtl && !end -> x
            !rtl && end -> x - w
            rtl && !end -> pageW - x - w
            // A figure of a column ends under the last digit of the others (BC-2852, BC-2833's rule).
            else -> pageW - x + maxOf(0.0, widest - w)
        }
        PrintFonts.draw(this, s, left.toFloat(), y.toFloat())
    }

    private fun Graphics2D.fit(s: String, width: Double): String = PrintFonts.fit(this, s, width)

    /**
     * [cells]' figures (columns 1 on) at the ends of their columns. A figure wider than its column, which stops at 95
     * points, made the whole row's figures smaller until it fits (22 Dec 2026, the audit: "Rs 123,456,789.50" is 105
     * points in a font a computer may fall back to, and it was drawn into the column beside it). Never below 6 points.
     */
    private fun Graphics2D.figures(cells: List<String>, ends: List<Double>, widths: List<Double>, y: Double, column: Boolean = true) {
        font = Font(PrintFonts.family, Font.BOLD, 10)
        val size = figureSize(cells.drop(1).take(ends.size).mapIndexed { i, s ->
            PrintFonts.width(this, com.innovation313.roshankhata.data.Digits.forPrint(s)) to widths[i] - 4.0
        })
        if (size < 10f) font = font.deriveFont(size)
        cells.drop(1).take(ends.size).forEachIndexed { i, s -> text(s, ends[i], y, end = true, widest = if (column) minOf(figuresWide[i], widths[i] - 4.0) else 0.0) }
    }

    override fun print(graphics: Graphics, format: PageFormat, pageIndex: Int): Int {
        if (pageIndex >= pages()) return Printable.NO_SUCH_PAGE
        val g = graphics as Graphics2D
        PaperScale.apply(g, format)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)

        g.color = PhoneSheet.BAND
        g.fillRect(0, 0, pageW.toInt(), 74)
        g.color = Color.WHITE
        g.font = Font(PrintFonts.family, Font.BOLD, 20)
        g.text(g.fit(shopName, pageW - 2 * margin), margin, 32.0)
        g.color = PhoneSheet.GOLD
        g.font = Font(PrintFonts.family, Font.PLAIN, 11)
        g.text(g.fit(heading, pageW - 2 * margin), margin, 54.0)

        // The foot: when it was made, and the page when there are more.
        val foot = listOfNotNull(made, if (pages() > 1) pageWord(pageIndex + 1, pages()) else null).dotted()
        if (foot.isNotEmpty()) {
            g.color = PhoneSheet.GREY
            g.font = Font(PrintFonts.family, Font.PLAIN, 9)
            g.text(foot, margin, pageH - 34.0)
        }

        var y = 118.0
        // Figure columns as wide as their widest figure or name, ending at the far margin (measured once).
        val widths = figureWidths ?: (1 until headers.size).map { widthOf(g, it) }.also { figureWidths = it }
        if (figuresWide.size != widths.size) figuresWide = (1 until headers.size).map { i ->
            g.font = Font(PrintFonts.family, Font.BOLD, 10)
            (rows.mapNotNull { it.getOrNull(i) } + listOfNotNull(totals?.getOrNull(i))).maxOfOrNull { PrintFonts.width(g, com.innovation313.roshankhata.data.Digits.forPrint(it)) } ?: 0.0
        }
        val ends = columnEnds(widths)
        // The first column stops short of the first figure column, cut with an ellipsis.
        val firstWidth = (ends.firstOrNull()?.let { it - widths.first() + 8.0 } ?: (pageW - margin)) - margin
        g.color = Color.BLACK
        g.font = Font(PrintFonts.family, Font.BOLD, 10)
        headers.firstOrNull()?.let { g.text(g.fit(it, firstWidth), margin, y) }
        g.figures(headers, ends, widths, y, column = false)
        y += 6
        g.color = line
        g.drawLine(margin.toInt(), y.toInt(), (pageW - margin).toInt(), y.toInt())
        y += 16
        val from = pageIndex * ROWS_PER_PAGE
        for (r in rows.subList(minOf(from, rows.size), minOf(rows.size, from + ROWS_PER_PAGE))) {
            g.color = Color.BLACK
            g.font = Font(PrintFonts.family, Font.PLAIN, 10)
            // A sentence with no figures beside it (why there is no net profit) has the whole line.
            r.firstOrNull()?.let { g.text(g.fit(it, if (r.drop(1).all(String::isBlank)) pageW - 2 * margin else firstWidth), margin, y) }
            g.figures(r, ends, widths, y)
            y += 7
            g.color = line
            g.drawLine(margin.toInt(), y.toInt(), (pageW - margin).toInt(), y.toInt())
            y += 15
        }
        // The totals under a darker rule, once, on the last page.
        val sums = totals
        if (sums != null && pageIndex == pages() - 1) {
            g.color = Color.BLACK
            g.drawLine(margin.toInt(), (y - 15).toInt(), (pageW - margin).toInt(), (y - 15).toInt())
            g.font = Font(PrintFonts.family, Font.BOLD, 10)
            sums.firstOrNull()?.let { g.text(g.fit(it, firstWidth), margin, y) }
            g.figures(sums, ends, widths, y)
        }
        return Printable.PAGE_EXISTS
    }

    /** Column [i]'s width (a figure column): its widest header or cell in bold 10 pt, plus a gap, 60 to 95 points. */
    private fun widthOf(g: Graphics2D, i: Int): Double {
        val keep = g.font
        g.font = Font(PrintFonts.family, Font.BOLD, 10)
        val widest = (listOfNotNull(headers.getOrNull(i), totals?.getOrNull(i)) + rows.mapNotNull { it.getOrNull(i) })
            .maxOfOrNull { PrintFonts.width(g, com.innovation313.roshankhata.data.Digits.forPrint(it)).toDouble() } ?: 0.0
        g.font = keep
        return (widest + 14.0).coerceIn(60.0, 95.0)
    }

    /** The names' column width on this sheet, as [print] lays it out (the tests read it). */
    internal fun nameColumnWidth(g: Graphics2D): Double {
        val widths = (1 until headers.size).map { widthOf(g, it) }
        val ends = columnEnds(widths)
        return (ends.firstOrNull()?.let { it - widths.first() + 8.0 } ?: (pageW - margin)) - margin
    }

    /** The figure columns' widths, measured on the first page drawn and kept for the rest. */
    private var figureWidths: List<Double>? = null

    /** The widest figure of each column, without its head: where the others end on a right-to-left sheet. */
    private var figuresWide: List<Double> = emptyList()

    /** Where each figure column ends, from the far margin back ([widths]: columns 1 to the last). */
    private fun columnEnds(widths: List<Double>): List<Double> {
        val ends = DoubleArray(widths.size)
        var end = pageW - margin
        for (k in widths.indices.reversed()) {
            ends[k] = end
            end -= widths[k]
        }
        return ends.toList()
    }
}
