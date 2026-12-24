package com.innovation313.roshankhata.data

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.ui.Format
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.innovation313.roshankhata.ui.dotted

/**
 * The other half of what an inspection asks for: not what is on the shelf
 * today, but what came in and what went out over a period.
 *
 * The stock register ([InspectorReport]) is deliberately a fact about TODAY and
 * refuses a date range, because "what was on the shelf last March" cannot be
 * reconstructed. A sales-and-purchase register is the opposite: it is a fact
 * ABOUT a period, and it can be reconstructed honestly, because every ledger
 * entry and every supplier bill already carries its own date. So this document
 * takes the two dates the stock register correctly refuses.
 *
 * WHAT COUNTS AS A SALE, IN WORDS. A sale is a ledger "I Gave" entry that
 * carried goods — a quantity written or a product linked — and never a bare
 * cash movement or a benevolent loan. The definition lives in one place, the
 * DAO's WHERE clause, and is printed on the page so the owner is not signing a
 * total whose meaning he has to guess.
 *
 * Same header band, same "not a valuation" honesty, same footer as the stock
 * register and the ledger report — one family of documents, so the owner
 * recognises this one as his own too.
 */
object RegisterReport {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 40f

    private const val NAVY = 0xFF094C2E.toInt()
    private const val GOLD = 0xFFE1AF3F.toInt()
    private const val GREY = 0xFF7A7A7A.toInt()
    private const val WARN_BG = 0xFFFFF6E0.toInt()
    private const val WARN_FG = 0xFF5C4A16.toInt()

    private val dateFmt get() = DateWords.formatter("dd MMM yyyy, HH:mm")
    private val dayFmt get() = DateWords.formatter("dd MMM yyyy")
    private val rowDayFmt get() = DateWords.formatter("dd MMM yy")
    /** Made afresh each time: the format keeps working state, and two PDFs built together would share it. */
    private val fileFmt get() = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.ENGLISH)

    data class ReportData(
        val businessName: String?,
        val businessAddress: String?,
        val strn: String?,
        val from: Long,
        val to: Long,
        val sales: List<SaleRegisterRow>,
        val purchases: List<PurchaseRegisterRow>,
        /** Sales the register leaves out because no goods were written, said under its total (BC-2508). */
        val leftOut: AmountOnlySales = AmountOnlySales()
    ) {
        val salesTotal: Double get() = sales.sumOf { it.amount }
        /** Only lines that had a rate; the rest are counted separately below. */
        val purchaseTotal: Double get() = purchases.sumOf { it.lineAmount ?: 0.0 }
        val purchasesMissingRate: Int get() = purchases.count { it.rate == null }
        val isEmpty: Boolean get() = sales.isEmpty() && purchases.isEmpty()
    }

    suspend fun build(context: Context, dao: KhataDao, from: Long, to: Long): File? {
        return try {
            val read = gather(context, dao, from, to)
            DateWords.inLanguageOf(context.sheetLanguage()) { render(context, read) }
        } catch (e: Exception) {
            null
        }
    }

    /** One read of the book, shared by the screen and the document. */
    suspend fun gather(context: Context, dao: KhataDao, from: Long, to: Long): ReportData {
        return ReportData(
            businessName = BusinessProfile.businessName(context),
            businessAddress = BusinessProfile.businessAddress(context),
            strn = BusinessProfile.strn(context),
            from = from,
            to = to,
            // Each item at quantity × rate, plus one "discount / difference"
            // row after any several-item sale written at a different amount,
            // so the register's total is the ledger's. sortedWith is stable:
            // the difference row stays right after its own items.
            // Walk-in counter tickets too (22 Oct 2026, the review), each with its batch.
            sales = dao.registerSales(from, to, context.getString(R.string.register_adjustment), context.getString(R.string.pos_walk_in)),
            // With what the item lines leave out (22 Dec 2026, H5-02): a bill's own difference, a bill with no items, and
            // goods sent back to a supplier as a minus row (they were counted as a sale).
            purchases = dao.registerPurchases(
                from, to, context.getString(R.string.register_adjustment),
                context.getString(R.string.register_bill_no_items), context.getString(R.string.register_sent_back)
            ),
            // The register's last moment is in it; the shared figure ends before its own.
            leftOut = dao.amountOnlySalesBetween(from, to + 1)
        )
    }

    /** "Not counted here: ..." for the screen and the paper; null when every sale has its goods. */
    fun leftOutLine(context: Context, d: ReportData): String? = d.leftOut.takeIf { it.any }
        ?.let { Digits.string(context.resources, R.string.register_left_out, it.count, Format.moneyLtr(it.total)) }

    /** Format.money drops the sign; goods sent back are a minus, and the paper must say so. */
    fun signed(amount: Double): String = Format.signedIfNegative(amount)

    /** A purchase row that stands for an amount, not for goods counted: its quantity of one and its rate are only the sum's. */
    internal fun isAmountRow(row: PurchaseRegisterRow, amountWords: Set<String>): Boolean =
        row.isSum(amountWords)

    private fun render(context: Context, d: ReportData): File? {
        val doc = PdfDocument()

        val title = Paint().apply { color = Color.WHITE; textSize = 20f; isFakeBoldText = true; isAntiAlias = true }
        val tagline = Paint().apply { color = GOLD; textSize = 10f; isAntiAlias = true }
        val section = Paint().apply { color = NAVY; textSize = 14f; isFakeBoldText = true; isAntiAlias = true }
        val body = Paint().apply { color = Color.BLACK; textSize = 11f; isAntiAlias = true }
        val bodyBold = Paint().apply { color = Color.BLACK; textSize = 11f; isFakeBoldText = true; isAntiAlias = true }
        val muted = Paint().apply { color = GREY; textSize = 9f; isAntiAlias = true }
        val mutedBig = Paint().apply { color = GREY; textSize = 11f; isAntiAlias = true }
        val warnText = Paint().apply { color = WARN_FG; textSize = 10f; isAntiAlias = true }
        val tableHeaderFg = Paint().apply { color = Color.WHITE; textSize = 9f; isFakeBoldText = true; isAntiAlias = true }
        val navyFill = Paint().apply { color = NAVY }
        val warnFill = Paint().apply { color = WARN_BG }
        val tableHeaderFill = Paint().apply { color = GREY }
        val rule = Paint().apply { color = 0xFFDDDDDD.toInt(); strokeWidth = 0.6f }
        val zebra = Paint().apply { color = 0x08000000 }

        var page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
        var canvas: Canvas = page.canvas
        var y: Float
        var pageNo = 1

        // Read once: each is drawn on every page, and the column words are
        // also measured, so measureText must see the same string that is drawn.
        val appName = context.getString(R.string.app_name)
        val businessName = d.businessName ?: appName
        val colDate = context.getString(R.string.pdf_reg_col_date)
        val colAmount = context.getString(R.string.pdf_reg_col_amount)
        val period = "${dayFmt.format(Date(d.from))}  \u2014  ${dayFmt.format(Date(d.to))}"

        fun clip(text: String, paint: Paint, maxW: Float): String {
            if (paint.measureText(text) <= maxW) return text
            var s = text
            while (s.isNotEmpty() && paint.measureText("$s\u2026") > maxW) s = s.dropLast(1)
            return Format.closed("$s\u2026")
        }

        fun header(): Float {
            // No watermark (10 Nov 2026): the foot's download strip and page line name the app.
            canvas.drawRect(0f, 0f, PAGE_W.toFloat(), 88f, navyFill)
            // Cut to the page (BC-2883, as the computer always did): a long shop name ran off the paper.
            PdfRtl.drawText(canvas, clip(businessName, title, PAGE_W - 2 * MARGIN), MARGIN, 26f, title)
            PdfRtl.drawText(canvas, context.getString(R.string.pdf_reg_title), MARGIN, 44f, tagline)
            val identity = listOfNotNull(
                d.businessAddress?.takeIf { it.isNotEmpty() },
                d.strn?.let { BusinessProfile.taxLine(context, it, R.string.pdf_reg_ntn) }
            ).dotted()
            if (identity.isNotEmpty()) PdfRtl.drawText(canvas, clip(identity, tagline, PAGE_W - 2 * MARGIN), MARGIN, 60f, tagline)
            PdfRtl.drawText(canvas, context.getString(R.string.pdf_reg_period, period), MARGIN, 78f, tagline)
            return 112f
        }

        fun newPage() {
            // Every page carries its footer, not only the last (8 Nov 2026 review L32).
            PdfRtl.drawText(canvas,
                Digits.string(context.resources, R.string.pdf_reg_footer, appName, dateFmt.format(Date()), pageNo),
                MARGIN, PAGE_H - 34f, muted)
            doc.finishPage(page)
            pageNo++
            page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
            canvas = page.canvas
            y = header()
        }

        y = header()

        // A row's second line, cut before it is sealed (BC-2850): each fact keeps its own label in a right-to-left register.
        fun subLine(parts: List<String>, room: Float): String = Format.dottedCut(parts) { clip(it, muted, room) }

        // ---- What this document is, and is not ----
        // Both notes wrapped to the page, the box grown to fit (M16): Indonesian ran past the edge on one line.
        val noteLines = listOf(R.string.pdf_reg_note_1, R.string.pdf_reg_note_2).flatMap {
            InvoiceTemplateKit.wrapLines(context.getString(it), warnText, PAGE_W - 2 * MARGIN - 16f, 3)
        }
        val noteH = 12f + noteLines.size * 14f
        canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + noteH, warnFill)
        noteLines.forEachIndexed { i, line ->
            PdfRtl.drawText(canvas, line, MARGIN + 8f, y + 17f + i * 14f, warnText)
        }
        y += noteH + 24f

        // ---- Summary ----
        PdfRtl.drawText(canvas, context.getString(R.string.pdf_rep_summary), MARGIN, y, section)
        y += 20f
        // The figures stand under each other's last digit on a right-to-left page too (BC-2852).
        val widestSum = maxOf(
            PdfRtl.widestOf(body, listOf(d.sales.size, d.purchases.size, d.purchasesMissingRate).map { it.toString() }),
            PdfRtl.widestOf(bodyBold, listOf(Format.money(d.salesTotal), signed(d.purchaseTotal)))
        )
        fun line(label: String, value: String, paint: Paint = body) {
            PdfRtl.drawText(canvas, label, MARGIN, y, body)
            val w = paint.measureText(value)
            PdfRtl.drawText(canvas, value, PdfRtl.figureStart(canvas, PAGE_W - MARGIN, w, widestSum), y, paint)
            y += 16f
        }
        line(context.getString(R.string.pdf_reg_sales_lines), d.sales.size.toString())
        line(context.getString(R.string.pdf_reg_total_sales), Format.money(d.salesTotal), bodyBold)
        val leftOut = leftOutLine(context, d)?.let { InvoiceTemplateKit.wrapLines(it, muted, PAGE_W - 2 * MARGIN - 8f, 3) }.orEmpty()
        leftOut.forEach { PdfRtl.drawText(canvas, it, MARGIN, y - 2f, muted); y += 12f }
        line(context.getString(R.string.pdf_reg_purchase_lines), d.purchases.size.toString())
        line(context.getString(R.string.pdf_reg_total_purchases), signed(d.purchaseTotal), bodyBold)
        if (d.purchasesMissingRate > 0) {
            line(context.getString(R.string.pdf_reg_no_rate_lines), d.purchasesMissingRate.toString(), mutedBig)
        }

        y += 10f
        canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, rule)
        y += 20f

        // ---- 1. Sales register ----
        PdfRtl.drawText(canvas, context.getString(R.string.pdf_reg_section_sales), MARGIN, y, section)
        y += 18f

        if (d.sales.isEmpty()) {
            PdfRtl.drawText(canvas, context.getString(R.string.pdf_reg_no_sales), MARGIN, y, mutedBig)
            y += 18f
        } else {
            val xDate = MARGIN + 4f
            val xName = MARGIN + 66f
            val xAmtRight = PAGE_W - MARGIN - 4f
            val nameMaxW = xAmtRight - 130f - xName

            fun salesHeader() {
                canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 18f, tableHeaderFill)
                PdfRtl.drawText(canvas, colDate, xDate, y + 12.5f, tableHeaderFg)
                PdfRtl.drawText(canvas,
                    context.getString(R.string.pdf_reg_col_customer), xName, y + 12.5f, tableHeaderFg
                )
                PdfRtl.drawText(canvas,
                    colAmount, xAmtRight - tableHeaderFg.measureText(colAmount), y + 12.5f, tableHeaderFg
                )
                y += 18f
            }
            salesHeader()
            val widest = maxOf(PdfRtl.widestOf(body, d.sales.map { signed(it.amount) }), PdfRtl.widestOf(bodyBold, listOf(signed(d.salesTotal))))

            d.sales.forEachIndexed { index, s ->
                if (y + 30f > PAGE_H - 60f) {
                    newPage()
                    PdfRtl.drawText(canvas, context.getString(R.string.pdf_reg_section_sales_cont), MARGIN, y, section)
                    y += 18f
                    salesHeader()
                }
                if (index % 2 == 1) canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 30f, zebra)

                val baseline = y + 13f
                PdfRtl.drawText(canvas, rowDayFmt.format(Date(s.date)), xDate, baseline, muted)
                PdfRtl.drawText(canvas, clip(s.partyName, body, nameMaxW), xName, baseline, body)

                // A discount on the whole sale is a row of its own, taken off: with its minus, as the purchases print theirs (BC-3050).
                val amt = signed(s.amount)
                PdfRtl.drawText(canvas, amt, PdfRtl.figureStart(canvas, xAmtRight, body.measureText(amt), widest), baseline, body)

                val sub = buildList {
                    s.itemName?.takeIf { it.isNotBlank() }?.let { add(it) }
                    s.quantity?.let { add(Format.qty(it, s.unit)) }
                    s.batchNumber?.takeIf { it.isNotBlank() }?.let { add(context.getString(R.string.pdf_reg_batch, it)) }
                    s.company?.takeIf { it.isNotBlank() }?.let { add(it) }
                    s.refNumber?.takeIf { it.isNotBlank() }?.let { add(it) }
                }
                PdfRtl.drawText(canvas, subLine(sub.ifEmpty { listOf("\u2014") }, xAmtRight - xName), xName, baseline + 12f, muted)

                y += 30f
            }

            // Total row.
            if (y + 20f > PAGE_H - 60f) newPage()
            canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, rule)
            y += 16f
            PdfRtl.drawText(canvas, context.getString(R.string.pdf_reg_total_sales), MARGIN + 4f, y, bodyBold)
            val st = signed(d.salesTotal)
            PdfRtl.drawText(canvas, st, PdfRtl.figureStart(canvas, PAGE_W - MARGIN - 4f, bodyBold.measureText(st), widest), y, bodyBold)
            y += 8f
        }
        // Under the sales themselves too, where the total is read (and under "no sales" when none had its goods).
        if (leftOut.isNotEmpty()) {
            if (y + 12f * leftOut.size > PAGE_H - 60f) newPage()
            y += 6f
            leftOut.forEach { PdfRtl.drawText(canvas, it, MARGIN + 4f, y, muted); y += 12f }
        }

        // ---- 2. Purchase register ----
        if (y > PAGE_H - 160f) newPage() else { y += 14f; canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, rule); y += 20f }

        PdfRtl.drawText(canvas, context.getString(R.string.pdf_reg_section_purchases), MARGIN, y, section)
        y += 18f

        if (d.purchases.isEmpty()) {
            PdfRtl.drawText(canvas, context.getString(R.string.pdf_reg_no_purchases), MARGIN, y, mutedBig)
            y += 18f
        } else {
            val xDate = MARGIN + 4f
            val xName = MARGIN + 66f
            val xAmtRight = PAGE_W - MARGIN - 4f
            val nameMaxW = xAmtRight - 130f - xName

            fun purchaseHeader() {
                canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 18f, tableHeaderFill)
                PdfRtl.drawText(canvas, colDate, xDate, y + 12.5f, tableHeaderFg)
                PdfRtl.drawText(canvas,
                    context.getString(R.string.pdf_reg_col_supplier), xName, y + 12.5f, tableHeaderFg
                )
                PdfRtl.drawText(canvas,
                    colAmount, xAmtRight - tableHeaderFg.measureText(colAmount), y + 12.5f, tableHeaderFg
                )
                y += 18f
            }
            purchaseHeader()
            val amountWords = setOf(R.string.register_adjustment, R.string.register_bill_no_items, R.string.register_sent_back)
                .map { context.getString(it) }.toSet()

            val widest = maxOf(PdfRtl.widestOf(body, d.purchases.mapNotNull { p -> p.lineAmount?.let { signed(it) } }),
                PdfRtl.widestOf(bodyBold, listOf(signed(d.purchaseTotal))))
            d.purchases.forEachIndexed { index, s ->
                if (y + 30f > PAGE_H - 60f) {
                    newPage()
                    PdfRtl.drawText(canvas, context.getString(R.string.pdf_reg_section_purchases_cont), MARGIN, y, section)
                    y += 18f
                    purchaseHeader()
                }
                if (index % 2 == 1) canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 30f, zebra)

                val baseline = y + 13f
                PdfRtl.drawText(canvas, rowDayFmt.format(Date(s.date)), xDate, baseline, muted)
                PdfRtl.drawText(canvas, clip(s.supplierName, body, nameMaxW), xName, baseline, body)

                val amount = s.lineAmount
                if (amount != null) {
                    val a = signed(amount)
                    PdfRtl.drawText(canvas, a, PdfRtl.figureStart(canvas, xAmtRight, body.measureText(a), widest), baseline, body)
                } else {
                    PdfRtl.drawText(canvas, "\u2014", PdfRtl.figureStart(canvas, xAmtRight, mutedBig.measureText("\u2014"), widest), baseline, mutedBig)
                }

                val sub = buildList {
                    add(s.itemName)
                    if (!isAmountRow(s, amountWords)) {
                        add(Format.qty(s.quantity, s.unit))
                        s.rate?.let { add("@ ${Format.money(it)}") }
                    }
                    s.batchNumber?.takeIf { it.isNotBlank() }?.let { add(context.getString(R.string.pdf_reg_batch, it)) }
                    s.expiryDate?.let { add(context.getString(R.string.pdf_reg_expiry, rowDayFmt.format(Date(it)))) }
                    s.billNumber?.takeIf { it.isNotBlank() }?.let { add(context.getString(R.string.pdf_reg_bill, it)) }
                }
                PdfRtl.drawText(canvas, subLine(sub, xAmtRight - xName), xName, baseline + 12f, muted)

                y += 30f
            }

            if (y + 20f > PAGE_H - 60f) newPage()
            canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, rule)
            y += 16f
            PdfRtl.drawText(canvas, context.getString(R.string.pdf_reg_total_purchases), MARGIN + 4f, y, bodyBold)
            val pt = signed(d.purchaseTotal)
            PdfRtl.drawText(canvas, pt, PdfRtl.figureStart(canvas, PAGE_W - MARGIN - 4f, bodyBold.measureText(pt), widest), y, bodyBold)
            y += 8f
            if (d.purchasesMissingRate > 0) {
                y += 12f
                PdfRtl.drawText(canvas,
                    Digits.quantity(context.resources, R.plurals.register_missing_rate, d.purchasesMissingRate, d.purchasesMissingRate),
                    MARGIN + 4f, y, muted
                )
                y += 6f
            }
        }

        // ---- Signature strip ----
        // 160, not 120: the download banner sits between the signatures and
        // the footer, and needs the room.
        // 200 since 10 Nov 2026: the Roshan Khata seal stands between the two signatures and keeps clear of the strip.
        if (y > PAGE_H - 210f) newPage() else y += 24f
        InvoiceTemplateKit.drawDocumentSeal(
            canvas, context, PAGE_W / 2f, y + 32f, InvoiceTemplateKit.SEAL_SIZE,
            Format.dateOnly(System.currentTimeMillis()).uppercase(), "REGISTER"
        )
        canvas.drawLine(MARGIN, y + 24f, MARGIN + 180f, y + 24f, rule)
        canvas.drawLine(PAGE_W - MARGIN - 180f, y + 24f, PAGE_W - MARGIN, y + 24f, rule)
        // The dealer and the inspector sign an agri or medical shop's register; any other shop's, its owner and
        // whoever checked it (31 Oct 2026, RegisterStyle).
        val compliance = RegisterStyle.of(BusinessProfile.trade(context)).compliance
        PdfRtl.drawText(canvas, context.getString(if (compliance) R.string.pdf_reg_dealer_sign else R.string.pdf_sign_owner), MARGIN, y + 38f, muted)
        val inspectorSign = context.getString(if (compliance) R.string.pdf_reg_inspector_sign else R.string.pdf_sign_checked)
        PdfRtl.drawText(canvas,
            inspectorSign,
            PAGE_W - MARGIN - muted.measureText(inspectorSign),
            y + 38f,
            muted
        )

        // ---- Download banner, just above the footer ----
        PdfBranding.drawDownloadBanner(context, doc, canvas, MARGIN, PAGE_H - 96f, PAGE_W - 2 * MARGIN)

        // ---- The last page's footer: the page number only (10 Nov 2026, the owner: the app's mark is on the strip above) ----
        y = PAGE_H - 34f
        PdfRtl.drawText(canvas,
            Digits.string(context.resources, R.string.pdf_page_only, pageNo),
            MARGIN, y, muted
        )

        doc.finishPage(page)

        val dir = File(context.cacheDir, "statements").apply { mkdirs() }
        val file = File(dir, "RoshanKhata_Register_${fileFmt.format(Date())}.pdf")

        return try {
            FileOutputStream(file).use { doc.writeTo(it) }
            PdfBranding.applyLinks(doc, file)
            doc.close()
            file
        } catch (e: Exception) {
            doc.close()
            null
        }
    }
}
