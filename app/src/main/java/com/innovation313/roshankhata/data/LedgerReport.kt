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
import com.innovation313.roshankhata.ui.dot

/**
 * A printable PDF of every entry across every customer within one date
 * window — "what happened this week", not "how do the books stand today".
 *
 * Drawn in the same visual language as the app's other printed sheets
 * (the header band, the "not a backup" warning placed first) so a shopkeeper
 * printing any of them recognises the same family of document.
 *
 * The warning is there because a PDF cannot be read back into the app, and
 * the real backup is the .txt file, not this.
 */
object LedgerReport {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 40f

    private const val NAVY = 0xFF094C2E.toInt()
    private const val GOLD = 0xFFE1AF3F.toInt()
    private const val RED = 0xFFC0392B.toInt()
    private const val GREEN = 0xFF1E8449.toInt()
    private const val GREY = 0xFF7A7A7A.toInt()
    private const val WARN_BG = 0xFFFFF6E0.toInt()
    private const val WARN_FG = 0xFF5C4A16.toInt()

    private val dateFmt get() = DateWords.formatter("dd MMM yyyy, HH:mm")
    /** An entry's day: with its year when the page holds more than one (22 Dec 2026, RK-267: "05 Mar" of which year?). */
    internal fun entryPattern(times: List<Long>): String {
        val first = times.minOrNull() ?: return "dd MMM, HH:mm"
        return if (yearOf(first) == yearOf(times.max())) "dd MMM, HH:mm" else "dd MMM yy, HH:mm"
    }

    private fun yearOf(millis: Long): Int =
        java.util.Calendar.getInstance().apply { timeInMillis = millis }.get(java.util.Calendar.YEAR)

    /** A new one each time: one shared between two threads writes a wrong name (H3-24). */
    private val fileFmt get() = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.ENGLISH)

    /**
     * @param rangeLabel what a person reads on the page — "Today", "This
     * Month", "12 Jun 2026 – 19 Jun 2026" — already formatted by
     * [com.innovation313.roshankhata.ui.DateRangeFilter], not rebuilt here.
     * @return the written file, or null if nothing could be written.
     */
    suspend fun build(context: Context, dao: KhataDao, from: Long, to: Long, rangeLabel: String): File? {
        return try {
            val entries = dao.entriesInRange(from, to)
            DateWords.inLanguageOf(context.sheetLanguage()) { render(context, entries, rangeLabel) }
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            // A whole big book in one PDF (3 Nov 2026 audit, L22): said as "could not make it", never a crash.
            null
        }
    }

    private fun render(context: Context, entries: List<EntryWithParty>, rangeLabel: String): File? {
        val doc = PdfDocument()

        val title = Paint().apply { color = Color.WHITE; textSize = 22f; isFakeBoldText = true; isAntiAlias = true }
        val tagline = Paint().apply { color = GOLD; textSize = 11f; isAntiAlias = true }
        val section = Paint().apply { color = NAVY; textSize = 14f; isFakeBoldText = true; isAntiAlias = true }
        val body = Paint().apply { color = Color.BLACK; textSize = 11f; isAntiAlias = true }
        val muted = Paint().apply { color = GREY; textSize = 10f; isAntiAlias = true }
        val warnText = Paint().apply { color = WARN_FG; textSize = 10f; isAntiAlias = true }
        val red = Paint().apply { color = RED; textSize = 11f; isFakeBoldText = true; isAntiAlias = true }
        val green = Paint().apply { color = GREEN; textSize = 11f; isFakeBoldText = true; isAntiAlias = true }
        val tableHeaderFg = Paint().apply { color = Color.WHITE; textSize = 9f; isFakeBoldText = true; isAntiAlias = true }
        val navyFill = Paint().apply { color = NAVY }
        val warnFill = Paint().apply { color = WARN_BG }
        val tableHeaderFill = Paint().apply { color = GREY }
        val rule = Paint().apply { color = 0xFFDDDDDD.toInt(); strokeWidth = 0.6f }
        // A translucent wash rather than opaque light-gray: on white it prints
        // the same stripe, but it no longer BLANKS the watermark underneath —
        // an opaque zebra chopped the mark into slices wherever the table
        // crossed it, which the owner rightly called unprofessional.
        val zebra = Paint().apply { color = 0x08000000 }

        var page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
        var canvas: Canvas = page.canvas
        var y: Float
        var pageNo = 1

        // The four column words, read once: tableHeader() runs again on every
        // page, and each measureText must measure the same string it draws.
        val colDate = context.getString(R.string.pdf_rep_col_date)
        val colParty = context.getString(R.string.pdf_rep_col_party)
        val colGave = context.getString(R.string.pdf_rep_col_gave)
        val colGot = context.getString(R.string.pdf_rep_col_got)

        val businessName = BusinessProfile.businessName(context) ?: context.getString(R.string.app_name)

        // Cut to its room, its marks closed again: a name beside the money, the shop's own on the band (BC-2883).
        fun clip(text: String, paint: Paint, maxW: Float): String {
            if (paint.measureText(text) <= maxW) return text
            var end = text.length
            while (end > 1 && paint.measureText(text.substring(0, end) + "\u2026") > maxW) end--
            return Format.closed(text.substring(0, end).trimEnd() + "\u2026")
        }

        fun header(): Float {
            // No watermark (10 Nov 2026, the owner: it covered most of the page). The app is named once, in the
            // download strip and the page line at the foot; the sheet itself is the shop's.
            canvas.drawRect(0f, 0f, PAGE_W.toFloat(), 74f, navyFill)
            PdfRtl.drawText(canvas, clip(businessName, title, PAGE_W - 2 * MARGIN), MARGIN, 30f, title)
            PdfRtl.drawText(canvas,
                clip(context.getString(R.string.pdf_rep_ledger_title) dot rangeLabel, tagline, PAGE_W - 2 * MARGIN),
                MARGIN, 48f, tagline
            )
            PdfRtl.drawText(canvas,
                context.getString(R.string.pdf_rep_generated, dateFmt.format(Date())),
                MARGIN, 64f, tagline
            )
            return 100f
        }

        // Only the page number closes every page (10 Nov 2026, the owner: the app's mark once a page is enough, and
        // it is on the download strip; a second logo and name here read as an advert).
        fun pageFoot() {
            val fy = PAGE_H - 34f
            PdfRtl.drawText(canvas,
                Digits.string(context.resources, R.string.pdf_page_only, pageNo),
                MARGIN, fy, muted
            )
        }

        fun newPage() {
            pageFoot()
            doc.finishPage(page)
            pageNo++
            page = PdfRtl.startPage(context, doc, PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
            canvas = page.canvas
            y = header()
        }

        y = header()

        // ---- The warning first: a PDF is not a backup ----
        canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 40f, warnFill)
        PdfRtl.drawText(canvas,
            context.getString(R.string.pdf_rep_not_backup),
            MARGIN + 10f, y + 16f,
            Paint(warnText).apply { isFakeBoldText = true }
        )
        PdfRtl.drawText(canvas,
            context.getString(
                R.string.pdf_rep_not_backup_restore,
                context.getString(R.string.app_name)
            ),
            MARGIN + 10f, y + 30f, warnText
        )
        y += 64f

        // ---- Summary for the period ----
        val gave = entries.filter { it.isGiven }.sumOf { it.amount }
        val got = entries.filter { !it.isGiven }.sumOf { it.amount }

        PdfRtl.drawText(canvas, context.getString(R.string.pdf_rep_summary), MARGIN, y, section)
        y += 20f

        // The three figures stand under each other's last digit on a right-to-left page too (BC-2852).
        val widestSum = maxOf(PdfRtl.widestOf(red, listOf(Format.money(gave))), PdfRtl.widestOf(green, listOf(Format.money(got))),
            PdfRtl.widestOf(body, listOf(entries.size.toString())))
        fun line(label: String, value: String, paint: Paint = body) {
            PdfRtl.drawText(canvas, label, MARGIN, y, body)
            val w = paint.measureText(value)
            PdfRtl.drawText(canvas, value, PdfRtl.figureStart(canvas, PAGE_W - MARGIN, w, widestSum), y, paint)
            y += 16f
        }

        // Two totals, never netted. "Net change" (gave − got) used to follow:
        // one customer's sale less another customer's payment, a figure that
        // is nobody's balance. It also carried the opposite sign to the same
        // figure on the report's own screen. Gone from both.
        line(context.getString(R.string.pdf_rep_total_gave), Format.money(gave), red)
        line(context.getString(R.string.pdf_rep_total_got), Format.money(got), green)
        line(context.getString(R.string.pdf_rep_entry_count), entries.size.toString())

        y += 10f
        canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, rule)
        y += 20f

        // ---- Entries, oldest first, every party mixed together ----
        PdfRtl.drawText(canvas, context.getString(R.string.pdf_rep_entries), MARGIN, y, section)
        y += 18f

        if (entries.isEmpty()) {
            PdfRtl.drawText(canvas, context.getString(R.string.no_entries_in_range), MARGIN, y, muted)
            y += 16f
        } else {
            // Two money columns, the way a statement reads: what went out (I
            // gave) and what came in (I got), each in its own place so the eye
            // never has to work out which direction a number is. Column edges
            // are the RIGHT of each money column; text is right-aligned to them.
            val xDate = MARGIN + 4f
            val xParty = MARGIN + 88f
            val xGave = PAGE_W - MARGIN - 92f   // right edge of the "I gave" column
            val xGot = PAGE_W - MARGIN - 4f      // right edge of the "I got" column
            val partyMaxW = xGave - 96f - xParty // room for the name before the money starts

            fun tableHeader() {
                canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + 18f, tableHeaderFill)
                PdfRtl.drawText(canvas, colDate, xDate, y + 12.5f, tableHeaderFg)
                PdfRtl.drawText(canvas, colParty, xParty, y + 12.5f, tableHeaderFg)
                PdfRtl.drawText(canvas,
                    colGave, xGave - tableHeaderFg.measureText(colGave), y + 12.5f, tableHeaderFg
                )
                PdfRtl.drawText(canvas,
                    colGot, xGot - tableHeaderFg.measureText(colGot), y + 12.5f, tableHeaderFg
                )
                y += 18f
            }

            tableHeader()
            val widestGave = PdfRtl.widestOf(red, entries.filter { it.isGiven }.map { Format.money(it.amount) })
            val widestGot = PdfRtl.widestOf(green, entries.filter { !it.isGiven }.map { Format.money(it.amount) })
            val entryDateFmt = DateWords.formatter(entryPattern(entries.map { it.timestamp }))

            // The seal never opens a page alone (12 Nov 2026, the handover; the statement's rule of 11 Nov): the last
            // rows - three at most - are kept with it, so when they and the seal do not fit above the strip they
            // start the next page together.
            fun heightOf(e: EntryWithParty) = if (!e.note.isNullOrBlank()) 30f else 20f
            val sealRoom = if (InvoiceTemplateKit.sealToPrint(context) != SealChoice.NONE)
                InvoiceTemplateKit.SEAL_GAP + InvoiceTemplateKit.SEAL_SIZE + InvoiceTemplateKit.SEAL_GAP else 0f
            val tailFrom = maxOf(1, entries.size - 3)
            val tailHeight = entries.drop(tailFrom).sumOf { heightOf(it).toDouble() }.toFloat()

            entries.forEachIndexed { index, e ->
                // A row is taller when it carries a note line beneath the name.
                val hasNote = !e.note.isNullOrBlank()
                val rowH = if (hasNote) 30f else 20f

                val keepWithSeal = sealRoom > 0f && index == tailFrom && y + tailHeight + sealRoom > PAGE_H - 104f
                if (keepWithSeal || y + rowH > PAGE_H - 60f) {
                    newPage()
                    PdfRtl.drawText(canvas, context.getString(R.string.pdf_rep_entries_continued), MARGIN, y, section)
                    y += 18f
                    tableHeader()
                }
                if (index % 2 == 1) canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + rowH, zebra)

                val baseline = y + 14f
                // The month is in the app's language now, and some are wider
                // than "Oct" (Sindhi "سيپٽمبر"). A date is never cut short:
                // one too wide for its column is drawn a little smaller.
                val dateText = entryDateFmt.format(Date(e.timestamp))
                val dateRoom = xParty - xDate - 6f
                val datePaint = if (muted.measureText(dateText) <= dateRoom) muted
                else Paint(muted).apply { textSize = textSize * dateRoom / measureText(dateText) }
                PdfRtl.drawText(canvas, dateText, xDate, baseline, datePaint)
                PdfRtl.drawText(canvas, clip(e.partyName, body, partyMaxW), xParty, baseline, body)

                // The amount sits in exactly one of the two columns.
                val money = Format.money(e.amount)
                if (e.isGiven) {
                    PdfRtl.drawText(canvas, money, PdfRtl.figureStart(canvas, xGave, red.measureText(money), widestGave), baseline, red)
                } else {
                    PdfRtl.drawText(canvas, money, PdfRtl.figureStart(canvas, xGot, green.measureText(money), widestGot), baseline, green)
                }

                // The note, if any, on its own quiet line under the name — this
                // is the "what was it for" the owner asked to see in the report.
                if (hasNote) {
                    val note = clip(e.note!!.trim(), muted, xGave - xParty - 8f)
                    PdfRtl.drawText(canvas, note, xParty, baseline + 12f, muted)
                }

                y += rowH
            }
        }

        // ---- Footer ----
        // The official logo moved down here from the header band, at the
        // owner's direction: the head of the page belongs to HIS shop's
        // name, and the app signs at the foot, small, beside its own line —
        // the way a printer marks the bottom of a form, not the letterhead.
        // The banner goes just above the footer line; the last of the content
        // has to end above it, or the banner starts a page of its own.
        // The Roshan Khata seal where the report ends, at the end side, under its last row (10 Nov 2026, the owner: one
        // place on every paper, never floating at the foot); with no room above the strip it starts the next page.
        val sealSize = InvoiceTemplateKit.SEAL_SIZE
        if (InvoiceTemplateKit.sealToPrint(context) != SealChoice.NONE) {
        if (y + InvoiceTemplateKit.SEAL_GAP + sealSize > PAGE_H - 104f - InvoiceTemplateKit.SEAL_GAP) newPage()
        InvoiceTemplateKit.drawDocumentSeal(
            canvas, context, PAGE_W - MARGIN - sealSize / 2f, y + InvoiceTemplateKit.SEAL_GAP + sealSize / 2f,
            sealSize, Format.dateOnly(System.currentTimeMillis()).uppercase(), "REPORT"
        )
        }
        PdfBranding.drawDownloadBanner(context, doc, canvas, MARGIN, PAGE_H - 96f, PAGE_W - 2 * MARGIN)
        pageFoot()

        doc.finishPage(page)

        val dir = File(context.cacheDir, "statements").apply { mkdirs() }
        val file = File(dir, "RoshanKhata_LedgerReport_${fileFmt.format(Date())}.pdf")

        return try {
            FileOutputStream(file).use { doc.writeTo(it) }
            PdfBranding.applyLinks(doc, file)
            doc.close()
            file
        } catch (e: Exception) {
            doc.close()
            null
        } catch (e: OutOfMemoryError) {
            runCatching { doc.close() }
            null
        }
    }
}
