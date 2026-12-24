package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.EntryWithItems
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.PaymentMethod
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.Words
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.print.PageFormat
import java.awt.print.Paper
import java.awt.print.Printable
import java.awt.print.PrinterJob

/**
 * A customer's statement on the computer (KMP Phase 6e), printed through
 * Windows' own print dialog — to the shop's printer, or to a PDF with
 * "Microsoft Print to PDF". The same sheet as the phone's statement PDF:
 * the shop's name in the band, whose statement and the period, what was
 * given and what was paid, every entry with its running balance, and the
 * closing balance in the customer's own terms.
 *
 * Java's text layout shapes Urdu and Arabic; for a right-to-left language
 * the columns are mirrored, as PdfRtl mirrors the phone's PDF.
 */
class StatementPrint(
    private val words: Words,
    private val rtl: Boolean,
    private val shopName: String,
    private val partyName: String,
    private val partyPhone: String?,
    entries: List<EntryWithItems>,
    /** The balance carried in from before the period; 0 for the whole ledger. */
    private val opening: Double = 0.0,
    /** The period's first day, for "Opening balance (before ...)"; null for the whole ledger. */
    private val periodFrom: Long? = null,
    /**
     * The whole account's balance, printed as the closing figure. A part-period
     * total is not what the customer owes (the phone's ReportActivity rule);
     * null: the running balance of the entries printed.
     */
    private val accountBalance: Double? = null,
    /** A supplier's statement says what the shop paid and what was supplied, not "You Owe" (M79, the phone's 2 Nov wording). */
    private val isCustomer: Boolean = true,
    /** The shop's own logo, at the band's start on a white tile (10 Nov 2026, the phone's statement too); null: none. */
    private val shopLogo: java.awt.image.BufferedImage? = null,
    /** The shop's payment QR, signature and seal under the closing bar, as the phone's statement (RK-268); null: none. */
    private val marks: StatementMarks? = null,
    /** The shop's address, phone and way to be paid (BC-3265), as the phone's statement prints them; null: none. */
    private val reach: StatementReach? = null,
    /** The day the customer promised to pay (Party.harvestPromise); said under what is owed when it is today or later. */
    payBy: Long? = null
) : Printable {

    private class Row(val e: EntryWithItems, val running: Double)

    private val rows: List<Row>
    private val totalGave: Double
    private val totalGot: Double
    private val closing: Double

    init {
        var running = opening
        rows = entries.sortedWith(compareBy({ it.entry.timestamp }, { it.entry.id })).map {
            running += if (it.entry.isGiven) it.entry.amount else -it.entry.amount
            Row(it, running)
        }
        totalGave = entries.filter { it.entry.isGiven }.sumOf { it.entry.amount }
        totalGot = entries.filter { !it.entry.isGiven }.sumOf { it.entry.amount }
        closing = accountBalance ?: running
    }

    /**
     * The period's own last balance when later entries moved the account (3 Nov 2026 audit, M06): said above the
     * closing box, which is the whole account today. Null when the rows end where the account stands.
     */
    private val periodEnd: Double? = rows.lastOrNull()?.running
        ?.takeIf { atEnd -> accountBalance != null && Money.isNotZero(atEnd - accountBalance) }

    // A4 in points, the phone's margins.
    private val pageW = 595.0
    private val margin = 36.0

    /**
     * Which rows each page holds, worked out from where they are drawn
     * (21 Oct 2026). The counts were fixed — 20 rows on the first page, 26 on
     * the others — but a row is 36 pt and the table starts low on the page, so
     * only 17-18 and 19-20 of them fit: the rest were drawn below the paper and
     * a customer's statement silently left entries out, its balance jumping,
     * and on a long last page the closing box was cut off too. Now each page
     * takes what fits above its bottom margin, and the closing box gets a page
     * of its own when it would not fit under the last rows.
     */
    val pages: List<IntRange> by lazy { layoutPages(details.map { rowHeight(it.size) }) }

    /**
     * Each row's goods-and-note line as printed: at most [DETAIL_LINES] lines inside the margins, as the phone's statement
     * (22 Dec 2026, the audit: four goods and a note ran off the paper and their end was lost). Measured once, on a
     * scrap picture, so the preview, the PDF and the printer break it alike.
     */
    private val details: List<List<String>> by lazy {
        val g = java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_RGB).createGraphics()
        try {
            g.font = Font(PrintFonts.family, Font.PLAIN, 8)
            rows.map { r ->
                PrintFonts.wrap(g, com.innovation313.roshankhata.data.Digits.forPrint(rowDetail(words, r.e.entry, r.e.items)), pageW - 2 * margin, DETAIL_LINES)
            }
        } finally { g.dispose() }
    }

    /** The lines row [i]'s detail is printed on (the tests read it). */
    internal fun detailLines(i: Int): List<String> = details[i]

    private val madeAt = System.currentTimeMillis()
    private val owes = isCustomer && Money.isPositive(closing)
    private val dueDay: Long? = payBy?.takeIf { owes && it >= com.innovation313.roshankhata.data.DayMath.startOfDay(madeAt) }

    /** "How to pay", line by line, on a customer's statement with something to pay; true: a number, never cut. */
    internal val payLines: List<Pair<String, Boolean>> = reach?.takeIf { owes && it.canPay }?.let { r ->
        buildList {
            if (r.bankWho != null) add(words.text(W.pdf_stmt_bank, r.bankWho) to false)
            r.iban?.let { add((if (r.bankWho == null) words.text(W.pdf_stmt_bank, Format.ltr(it)) else Format.ltr(it)) to true) }
            r.wallet?.let { add(words.text(W.pdf_stmt_wallet, Format.ltr(it)) to true) }
            rows.lastOrNull { it.e.entry.isGiven }?.e?.entry?.entryNumber?.takeIf { it.isNotBlank() }
                ?.let { add(words.text(W.pdf_stmt_mention_ref, Format.ltr(it)) to false) }
        }
    }.orEmpty()
    private val barH: Double = if (dueDay != null) 64.0 else BAR_H
    private val payH: Double = if (payLines.isEmpty()) barH else maxOf(barH, 26.0 + PAY_LINE * payLines.size)
    private val askH: Double = if (reach?.phone != null) 20.0 else 0.0

    /** What the last page keeps room for under its rows: the closing bar with How to pay beside it, whom to call, and the shop's marks. */
    private val closingH: Double = CLOSING_H + (payH - BAR_H) + askH + (marks?.height(Money.isPositive(closing)) ?: 0.0)

    /** The rows each page holds, for rows of these [heights]; the last page carries rows beside the closing box. */
    fun layoutPages(heights: List<Double>): List<IntRange> {
        val count = heights.size
        val bottom = PAGE_H - margin
        val out = ArrayList<IntRange>()
        var i = 0
        do {
            var end = i
            var y = firstRowY(out.isEmpty())
            // A row's own last line stays above the margin; its closing space need not. One row always goes on.
            while (end < count && (end == i || y + heights[end] - ROW_GAP <= bottom)) { y += heights[end]; end++ }
            out += i until end
            i = end
        } while (i < count)
        fun closes(rows: IntRange, firstPage: Boolean) = firstRowY(firstPage) + rows.sumOf { heights[it] } + closingH <= bottom
        val last = out.last()
        if (!closes(last, out.size == 1)) {
            // The closing box never opens a page alone (11 Nov 2026, the owner's photo of the phone's statement):
            // the last rows go with it, up to three, never the whole page.
            var carry = minOf(3, last.count() - 1)
            while (carry >= 1 && !closes((last.last - carry + 1)..last.last, false)) carry--
            if (carry >= 1) {
                out[out.size - 1] = last.first..(last.last - carry)
                out += (last.last - carry + 1)..last.last
            } else out += count until count
        }
        return out
    }

    /** The first row's baseline on a page, and the room under the table for rows (and the closing box). */
    fun firstRowY(firstPage: Boolean): Double = if (firstPage) (if (periodFrom != null) 214.0 else 190.0) else 132.0

    // The phone's statement's green and gold (Marhala 4, part 7: it was navy here).
    private val navy = PhoneSheet.BAND
    private val gold = PhoneSheet.GOLD
    private val goldSoft = Color(0xF1, 0xDF, 0xA8)
    private val red = Color(0xA3, 0x2D, 0x2D)
    private val green = Color(0x0A, 0x5A, 0x44)
    private val muted = Color(0x6B, 0x6B, 0x66)
    private val line = Color(0xE4, 0xE2, 0xDC)

    fun pageCount(): Int = pages.size

    /**
     * Text at [x] measured from the start side: from the left in English, from
     * the right in Urdu. [end]: [x] is where the text ends, not where it starts
     * (pageW - margin is the far edge).
     */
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

    /** The widest of [figures] as printed, in the statement's 10 pt ([style]): for a column's last digits. */
    private fun widestOf(figures: List<String>, style: Int): Double {
        val g = java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_RGB).createGraphics()
        try {
            g.font = Font(PrintFonts.family, style, 10)
            return figures.maxOfOrNull { PrintFonts.width(g, com.innovation313.roshankhata.data.Digits.forPrint(it)) } ?: 0.0
        } finally { g.dispose() }
    }
    private val widestGave by lazy { widestOf(rows.filter { it.e.entry.isGiven }.map { Format.money(it.e.entry.amount) }, Font.PLAIN) }
    private val widestGot by lazy { widestOf(rows.filter { !it.e.entry.isGiven }.map { Format.money(it.e.entry.amount) }, Font.PLAIN) }
    private val widestBalance by lazy { widestOf(rows.map { Format.signedIfNegative(it.running) } + Format.signedIfNegative(opening), Font.BOLD) }

    override fun print(graphics: Graphics, format: PageFormat, pageIndex: Int): Int {
        if (pageIndex >= pageCount()) return Printable.NO_SUCH_PAGE
        val g = graphics as Graphics2D
        PaperScale.apply(g, format)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)

        val first = pageIndex == 0
        // The band: the shop's name, and whose statement this is.
        g.color = navy
        g.fillRect(0, 0, pageW.toInt(), 78)
        val nameX = shopLogo?.let { logo ->
            val tile = 56.0
            val left = if (rtl) pageW - margin - tile else margin
            g.color = Color.WHITE
            g.fill(java.awt.geom.RoundRectangle2D.Double(left, 11.0, tile, tile, 16.0, 16.0))
            val room = tile - 8.0
            val k = minOf(room / logo.width, room / logo.height)
            val w = logo.width * k; val h = logo.height * k
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            g.drawImage(logo, (left + (tile - w) / 2).toInt(), (11.0 + (tile - h) / 2).toInt(), w.toInt(), h.toInt(), null)
            margin + tile + 12.0
        } ?: margin
        g.color = Color.WHITE
        // The closing figure is the whole account today: the sheet says which day that was.
        val made = words.text(W.pdf_stmt_made_on, Format.dateOnly(madeAt))
        g.font = Font(PrintFonts.family, Font.PLAIN, 8)
        val madeW = PrintFonts.width(g, com.innovation313.roshankhata.data.Digits.forPrint(made))
        g.color = goldSoft
        g.text(made, pageW - margin, 28.0, end = true)
        g.color = Color.WHITE
        // With the shop's address and phone under them the two lines stand a little higher.
        val at = listOfNotNull(reach?.address, reach?.phone?.let { Format.ltr(it) }).dotted("  \u00b7  ")
        val lift = if (at.isEmpty()) 0.0 else 4.0
        g.font = Font(PrintFonts.family, Font.BOLD, 18)
        g.text(PrintFonts.fit(g, shopName, pageW - margin - nameX - madeW - 14), nameX, 32.0 - lift)
        g.font = Font(PrintFonts.family, Font.PLAIN, 11)
        val phone = partyPhone?.takeIf { it.isNotBlank() && it != partyName }
        // The number is never what is cut: the name gives way to it.
        val phonePart = phone?.let { "  ·  " + Format.ltr(it) } ?: ""
        g.text(PrintFonts.fit(g, words.text(W.pdf_stmt_title, Format.isolate(partyName)), pageW - margin - nameX - PrintFonts.width(g, phonePart)) + phonePart, nameX, 54.0 - lift * 1.5)
        if (at.isNotEmpty()) {
            g.color = goldSoft
            g.font = Font(PrintFonts.family, Font.PLAIN, 9)
            g.text(PrintFonts.fit(g, at, pageW - margin - nameX), nameX, 68.0)
        }

        var y = 96.0
        if (first) {
            g.color = muted
            g.font = Font(PrintFonts.family, Font.PLAIN, 10)
            val period = if (rows.isNotEmpty()) {
                words.text(
                    W.pdf_stmt_period,
                    Format.dateOnly(rows.first().e.entry.timestamp),
                    Format.dateOnly(rows.last().e.entry.timestamp)
                ) wideDot words.plural(WP.pdf_stmt_entries, rows.size, rows.size)
            } else words.text(W.pdf_stmt_no_entries)
            g.text(period, margin, y)
            if (pageCount() > 1) g.text(words.text(W.pdf_stmt_page, 1, pageCount()), pageW - margin, y, end = true)
            y += 12.0
            // Where the account stood, what was given, what was paid, and where it stands: the phone's four boxes.
            val gap = 8.0
            val boxW = (pageW - 2 * margin - 3 * gap) / 4
            fun box(index: Int, label: String, value: String, tint: Color, ink: Color) {
                val start = margin + index * (boxW + gap)
                val left = if (rtl) pageW - start - boxW else start
                g.color = tint
                g.fillRoundRect(left.toInt(), y.toInt(), boxW.toInt(), 42, 10, 10)
                g.color = if (ink == Color.BLACK) line else ink
                g.stroke = BasicStroke(1f)
                g.drawRoundRect(left.toInt(), y.toInt(), boxW.toInt(), 42, 10, 10)
                g.font = Font(PrintFonts.family, Font.PLAIN, 9)
                g.color = ink
                g.text(PrintFonts.fit(g, label, boxW - 16), start + 8, y + 15)
                g.font = Font(PrintFonts.family, Font.BOLD, 13)
                // A long figure comes down in size, never past its box.
                val w = PrintFonts.width(g, com.innovation313.roshankhata.data.Digits.forPrint(value))
                if (w > boxW - 16) g.font = g.font.deriveFont((13 * (boxW - 16) / w).toFloat().coerceAtLeast(7f))
                g.text(value, start + 8, y + 34)
            }
            box(0, words.text(W.pdf_stmt_opening), Format.signedIfNegative(opening), Color.WHITE, Color.BLACK)
            box(1, words.text(if (isCustomer) W.pdf_stmt_total_taken else W.pdf_stmt_paid_to_you), Format.money(totalGave), Color(0xFD, 0xEC, 0xEA), red)
            box(2, words.text(if (isCustomer) W.pdf_stmt_total_paid else W.pdf_stmt_you_supplied), Format.money(totalGot), Color(0xEA, 0xF7, 0xEF), green)
            box(3, words.text(when {
                Money.isPositive(closing) -> W.pdf_stmt_still_to_pay
                Money.isNegative(closing) -> W.pdf_stmt_you_will_receive
                else -> W.pdf_stmt_settled_short
            }), Format.money(kotlin.math.abs(closing)), if (Money.isPositive(closing)) Color(0xFD, 0xEC, 0xEA) else Color(0xEA, 0xF7, 0xEF),
                if (Money.isPositive(closing)) red else green)
            y += 60.0
        } else {
            g.color = muted
            g.font = Font(PrintFonts.family, Font.PLAIN, 9)
            g.text(words.text(W.pdf_stmt_page, pageIndex + 1, pageCount()), pageW - margin, y, end = true)
            y += 14.0
        }

        // The table's columns, from the start side.
        val xDate = margin
        val xGave = margin + 230
        val xGot = margin + 330
        val xBal = pageW - margin
        // Figures flush to their column's end edge, as the phone's statement prints them (11 Nov 2026).
        val gaveEnd = xGot - 14
        val gotEnd = xBal - 100
        // A balance in its side's colour: what the reader still owes red, what is owed to him green; the minus stays.
        fun balanceInk(b: Double): Color = when {
            Money.isPositive(b) -> red
            Money.isNegative(b) -> green
            else -> Color.BLACK
        }
        g.color = Color.BLACK
        g.font = Font(PrintFonts.family, Font.BOLD, 10)
        g.text(words.text(W.pdf_label_date), xDate, y)
        g.text(words.text(if (isCustomer) W.pdf_stmt_taken else W.pdf_stmt_paid_to_you), gaveEnd, y, end = true)
        g.text(words.text(if (isCustomer) W.pdf_stmt_paid else W.pdf_stmt_you_supplied), gotEnd, y, end = true)
        g.text(words.text(W.pdf_stmt_balance), xBal, y, end = true)
        y += 6
        g.color = line
        g.drawLine(margin.toInt(), y.toInt(), (pageW - margin).toInt(), y.toInt())
        y += 16

        // The balance carried in, as the period's first line.
        if (first && periodFrom != null) {
            g.font = Font(PrintFonts.family, Font.PLAIN, 10)
            g.color = muted
            g.text(words.text(W.pdf_stmt_opening_before, Format.dateOnly(periodFrom)), xDate, y)
            g.color = balanceInk(opening)
            g.font = Font(PrintFonts.family, Font.BOLD, 10)
            g.text(Format.signedIfNegative(opening), xBal, y, end = true, widest = widestBalance)
            y += 8
            g.color = line
            g.drawLine(margin.toInt(), y.toInt(), (pageW - margin).toInt(), y.toInt())
            y += 16
        }
        val range = pages[pageIndex]
        for (i in range) {
            val row = rows[i]
            val e = row.e.entry
            g.font = Font(PrintFonts.family, Font.PLAIN, 10)
            g.color = Color.BLACK
            g.text(Format.statementStamp(e.timestamp), xDate, y)
            g.color = if (e.isGiven) red else green
            g.text(Format.money(e.amount), if (e.isGiven) gaveEnd else gotEnd, y, end = true, widest = if (e.isGiven) widestGave else widestGot)
            g.color = balanceInk(row.running)
            g.font = Font(PrintFonts.family, Font.BOLD, 10)
            g.text(Format.signedIfNegative(row.running), xBal, y, end = true, widest = widestBalance)
            y += 12
            g.color = muted
            g.font = Font(PrintFonts.family, Font.PLAIN, 8)
            details[i].forEachIndexed { k, part ->
                if (k > 0) y += DETAIL_H
                g.text(part, xDate, y)
            }
            y += 8
            g.color = line
            g.drawLine(margin.toInt(), y.toInt(), (pageW - margin).toInt(), y.toInt())
            y += 16
        }

        // The closing balance, in the customer's terms, on the last page.
        if (pageIndex == pageCount() - 1) {
            y += 8
            periodEnd?.let { atEnd ->
                g.color = muted
                g.font = Font(PrintFonts.family, Font.PLAIN, 9)
                val atEndLine = words.text(W.pdf_stmt_period_end_balance, Format.dateOnly(rows.last().e.entry.timestamp), Format.inText(Format.signedIfNegative(atEnd)))
                g.font = g.font.deriveFont(TablePrint.figureSize(listOf(PrintFonts.width(g, atEndLine) to pageW - 2 * margin)) * 0.9f)
                g.text(atEndLine, margin, y + 6)
            }
            // Room for that line always (CLOSING_H), so a page holds the same rows either way.
            y += 14
            g.color = navy
            val barW = pageW - 2 * margin - (if (payLines.isEmpty()) 0.0 else PAY_W + 12)
            g.fillRect(leftOf(margin, barW).toInt(), y.toInt(), barW.toInt(), barH.toInt())
            g.color = gold
            g.fillRect(leftOf(margin, 4.0).toInt(), y.toInt(), 4, barH.toInt())
            val label = when {
                owes -> words.text(W.pdf_stmt_amount_still_to_pay)
                Money.isPositive(closing) -> words.text(W.pdf_stmt_you_will_pay)
                Money.isNegative(closing) -> words.text(W.pdf_stmt_you_will_receive)
                else -> words.text(W.pdf_stmt_settled)
            }
            g.font = Font(PrintFonts.family, Font.PLAIN, 11)
            g.text(PrintFonts.fit(g, label, barW - 24), margin + 16, y + 20)
            g.color = Color.WHITE
            g.font = Font(PrintFonts.family, Font.BOLD, 18)
            g.text(Format.money(closing), margin + 16, y + 43)
            dueDay?.let {
                g.color = goldSoft
                g.font = Font(PrintFonts.family, Font.PLAIN, 9)
                g.text(PrintFonts.fit(g, words.text(W.pdf_stmt_pay_by, Format.dateOnly(it)), barW - 24), margin + 16, y + 57)
            }
            if (payLines.isNotEmpty()) drawHowToPay(g, y)
            y += payH
            reach?.phone?.let {
                g.color = muted
                g.font = Font(PrintFonts.family, Font.PLAIN, 8)
                g.text(PrintFonts.fit(g, words.text(W.pdf_stmt_query, Format.ltr(it)), pageW - 2 * margin), margin, y + 14)
                y += askH
            }
            marks?.let { drawMarks(g, it, y) }
        }
        return Printable.PAGE_EXISTS
    }

    /** Where something [w] wide lands on the paper when it starts [x] points from the start side. */
    private fun leftOf(x: Double, w: Double): Double = if (rtl) pageW - x - w else x

    /** The bank, IBAN and wallet in a box beside the closing bar, with the number to quote. A name may be cut, a number only gets smaller. */
    private fun drawHowToPay(g: Graphics2D, top: Double) {
        val start = pageW - margin - PAY_W
        g.color = line
        g.stroke = BasicStroke(1f)
        g.drawRoundRect(leftOf(start, PAY_W).toInt(), top.toInt(), PAY_W.toInt(), payH.toInt(), 8, 8)
        g.color = navy
        g.font = Font(PrintFonts.family, Font.BOLD, 8)
        g.text(PrintFonts.fit(g, words.text(W.pdf_stmt_how_to_pay), PAY_W - 16), start + 8, top + 13)
        g.color = Color.BLACK
        payLines.forEachIndexed { i, (said, number) ->
            g.font = Font(PrintFonts.family, Font.PLAIN, 8)
            val w = PrintFonts.width(g, com.innovation313.roshankhata.data.Digits.forPrint(said))
            if (number && w > PAY_W - 16) g.font = g.font.deriveFont((8 * (PAY_W - 16) / w).toFloat())
            g.text(if (number) said else PrintFonts.fit(g, said, PAY_W - 16), start + 8, top + 13 + PAY_LINE * (i + 1))
        }
    }

    /** The QR with the sum beside it, then the signature with the seal before it, or the seal alone: the phone's closing block. */
    private fun drawMarks(g: Graphics2D, m: StatementMarks, under: Double) {
        var y = under
        val qr = m.qr
        if (qr != null && Money.isPositive(closing)) {
            g.color = Color.BLACK
            g.font = Font(PrintFonts.family, Font.BOLD, 11)
            g.text(words.text(W.pdf_label_scan_to_pay), margin, y + 16)
            y += StatementMarks.QR_HEAD
            m.picture(g, qr, leftOf(margin, StatementMarks.QR_SIZE), y, StatementMarks.QR_SIZE, StatementMarks.QR_SIZE)
            // A wallet's own QR carries no sum: the customer types it, so it stands beside the code.
            val textX = margin + StatementMarks.QR_SIZE + 16
            val room = pageW - margin - textX
            g.font = Font(PrintFonts.family, Font.PLAIN, 10)
            g.text(PrintFonts.fit(g, words.text(W.pdf_stmt_amount_to_pay), room), textX, y + 30)
            g.color = navy
            g.font = Font(PrintFonts.family, Font.BOLD, 16)
            g.text(Format.money(closing), textX, y + 52)
            g.color = muted
            g.font = Font(PrintFonts.family, Font.PLAIN, 8)
            g.text(PrintFonts.fit(g, words.text(W.pdf_stmt_qr_hint_1), room), textX, y + 72)
            g.text(PrintFonts.fit(g, words.text(W.pdf_stmt_qr_hint_2), room), textX, y + 82)
            y += StatementMarks.QR_SIZE + StatementMarks.QR_FOOT
        }
        val seal = com.innovation313.roshankhata.desktop.invoice.InvoiceTemplateKit.SEAL_SIZE.toDouble()
        val sign = m.signature
        if (sign != null) {
            y += StatementMarks.SIGN_TOP
            val start = pageW - margin - StatementMarks.SIGN_W
            m.seal(g, leftOf(start - 28 - seal, seal) + seal / 2, y + seal / 2 - 4)
            y += m.picture(g, sign, leftOf(start, StatementMarks.SIGN_W), y, StatementMarks.SIGN_W, StatementMarks.SIGN_H) + 6
            g.color = muted
            g.stroke = BasicStroke(0.8f)
            val left = leftOf(start, StatementMarks.SIGN_W)
            g.draw(java.awt.geom.Line2D.Double(left, y, left + StatementMarks.SIGN_W, y))
            g.font = Font(PrintFonts.family, Font.PLAIN, 9)
            g.text(PrintFonts.fit(g, m.signedBy ?: words.text(W.signature), StatementMarks.SIGN_W), start, y + 14)
        } else if (m.sealed) {
            y += StatementMarks.SEAL_TOP
            m.seal(g, leftOf(pageW - margin - seal, seal) + seal / 2, y + seal / 2)
        }
    }

    companion object {
        /**
         * A row's second line: number, goods, note, the payment's reference, a loan, an opening balance, and money a
         * supplier handed back said as money with its way (T43, 17 Nov 2026: it stands in the "I got" column by its side
         * of the balance and read as goods supplied).
         */
        internal fun rowDetail(words: Words, e: com.innovation313.roshankhata.data.LedgerEntry,
                               items: List<com.innovation313.roshankhata.data.EntryItem>): String = buildList {
            add(e.entryNumber)
            Format.goods(items)?.let { add(it) }
            e.note?.takeIf { it.isNotBlank() }?.let { add(it) }
            // The payment's reference with its way (schema 39), as the phone's statement prints it.
            if (!e.paymentRef.isNullOrBlank()) PaymentMethod.said(words, e.paymentMethod, e.paymentRef)?.let { add(it) }
            if (e.isQarzeHasna) add(words.text(W.pdf_stmt_qarze_hasna))
            // An opening balance brought into the book (schema 45) says so, as the phone's statement does.
            if (e.entryKind == com.innovation313.roshankhata.data.EntryKind.OPENING) add(words.text(W.pdf_stmt_opening))
            // Money a supplier handed back (T43): the row says it was money and how it came, as the phone's does.
            if (com.innovation313.roshankhata.data.EntryKind.shown(e.entryKind) == com.innovation313.roshankhata.data.EntryKind.MONEY) {
                add(words.text(W.supplier_got_money))
                if (e.paymentRef.isNullOrBlank()) e.paymentMethod?.let { add(PaymentMethod.label(words, it)) }
            }
        }.dotted("  ·  ")

        /** A4's height, a row's height, and how far a row's last line runs under its baseline. */
        const val PAGE_H = 842.0
        const val ROW_H = 36.0
        const val ROW_BOTTOM = 20.0
        /** The space under a row's last line before the next one's first. */
        const val ROW_GAP = ROW_H - ROW_BOTTOM
        /** A goods-and-note line is wrapped to this many, [DETAIL_H] points apart. */
        const val DETAIL_LINES = 3
        const val DETAIL_H = 10.0

        /** A row's height with its detail on [lines] lines. */
        fun rowHeight(lines: Int): Double = ROW_H + DETAIL_H * (lines - 1).coerceAtLeast(0)
        /** The closing box under the last row: 8 pt of space, the period's last balance (14 pt) and the 52 pt box. */
        const val CLOSING_H = 74.0
        private const val BAR_H = 52.0
        /** "How to pay": the box's width and the distance between its lines. */
        private const val PAY_W = 200.0
        private const val PAY_LINE = 12.0

        /**
         * Any sheet the owner asked for (a statement, an invoice, a report): opened in the
         * app's own preview first (1.8.4, the owner: the print box alone, with no file to keep
         * or send, was the wrong first step), where it is kept as a PDF or printed.
         */
        fun show(statement: Printable, jobName: String): Boolean {
            Preview.open(statement, jobName)
            return true
        }

        /** The A4 sheet every Printable here is laid out on: the whole page, no printer margin. */
        fun a4(): PageFormat = PageFormat().apply {
            paper = Paper().apply {
                setSize(595.0, 842.0)
                setImageableArea(0.0, 0.0, 595.0, 842.0)
            }
        }

        /**
         * Windows' print dialog for the sheet, then the print off the window's thread. False when cancelled. A printer that
         * is off or refuses the job is written to errors.log and told to [onFail] (22 Dec 2026, the audit: it was dropped,
         * and the owner believed the sheet had printed).
         */
        fun printDialog(statement: Printable, jobName: String, onFail: ((Throwable) -> Unit)? = null): Boolean {
            val job = PrinterJob.getPrinterJob()
            job.jobName = jobName
            job.setPrintable(statement, job.validatePage(a4()))
            if (!job.printDialog()) return false
            printAway({ job.print() }, onFail)
            return true
        }

        /**
         * As [printDialog] for a label roll: the page is the chosen printer's own, as its driver is set (a 50 x 25 mm label), for
         * a page of ours sent to it was put on the nearest paper Windows knows and came out across three labels.
         */
        internal fun printRoll(labels: Printable, paper: LabelPaper, jobName: String, onFail: ((Throwable) -> Unit)? = null): Boolean {
            val job = PrinterJob.getPrinterJob()
            job.jobName = jobName
            job.setPrintable(labels)
            if (!job.printDialog()) return false
            printAway({
                // The paper is the printer's, its margins the app's own (LabelPaper.page).
                val page = paper.page(job.defaultPage())
                job.setPrintable(labels, paper.page(page, runCatching { job.validatePage(page) }.getOrNull()))
                job.print()
            }, onFail)
            return true
        }

        /** [print] on a thread of its own; its failure is never lost. */
        internal fun printAway(print: () -> Unit, onFail: ((Throwable) -> Unit)?, note: (Throwable) -> Unit = { DeskKit.note("Print", it) }): Thread =
            Thread({
                try { print() } catch (e: Throwable) {
                    runCatching { note(e) }
                    onFail?.invoke(e)
                }
            }, "statement-print").apply { start() }
    }
}
