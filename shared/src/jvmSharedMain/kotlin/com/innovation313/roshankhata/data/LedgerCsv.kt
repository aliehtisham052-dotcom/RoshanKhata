package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The ledger report as CSV text — the accountant's copy, the same on the
 * phone (CsvExport) and the computer (KMP Phase 7e). Written so that EXCEL
 * opens it right, because that is the program it will be opened in:
 *
 * - UTF-8 with a BOM. Without it Excel guesses the encoding and every Urdu
 *   name arrives as mojibake.
 * - CRLF line ends, which every Excel on Windows expects.
 * - Fields quoted, with quotes doubled — a note with a comma or a newline
 *   must not shift every column after it.
 * - Amounts as bare numbers in separate Gave/Got columns, no "Rs" and no
 *   thousands commas, so SUM() works on them at once.
 */
object LedgerCsv {

    /**
     * Date, name, note, gave, got, and since 22 Dec 2026 (the owner, H2-21) four more at the END of each row, so a sheet
     * made for the old file keeps working: the entry's number, customer or supplier, how it was paid, and a mark on an
     * opening balance (an imported one looked like a sale). All in the app's language. Rows go oldest first, the order
     * a book is read and a spreadsheet summed.
     */
    fun text(entries: List<EntryWithParty>, words: Words): String {
        val headers = listOf(
            W.date_label, W.name, W.note_label, W.i_gave, W.i_got,
            W.hudhud_l_entry_no, "", W.hudhud_l_entry_paid, W.pdf_stmt_opening
        ).map { if (it.isEmpty()) words.text(W.customer) + " / " + words.text(W.supplier) else words.text(it) }
        val customer = words.text(W.customer); val supplier = words.text(W.supplier); val opening = headers.last()
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ENGLISH)
        val sb = StringBuilder()
        sb.append('﻿')
        row(sb, headers)
        entries.sortedBy { it.timestamp }.forEach { e ->
            row(
                sb,
                listOf(
                    dateFmt.format(Date(e.timestamp)),
                    e.partyName,
                    e.note.orEmpty(),
                    if (e.isGiven) plain(e.amount) else "",
                    if (!e.isGiven) plain(e.amount) else "",
                    e.entryNumber,
                    if (e.isCustomer) customer else supplier,
                    e.paymentMethod?.let { m -> PaymentMethod.label(words, m) }.orEmpty(),
                    if (e.entryKind == EntryKind.OPENING) opening else ""
                )
            )
        }
        return sb.toString()
    }

    /**
     * Money: a whole number stays whole; paise appear only when they exist. Never fewer decimals than the currency has
     * (H2-12, 22 Dec 2026: a dinar's fils were rounded away, and the untouched file changed the prices when read back).
     */
    fun plain(value: Double): String =
        if (value % 1.0 == 0.0) "%.0f".format(Digits.FIGURES, value)
        else "%.${maxOf(2, Currency.decimals())}f".format(Digits.FIGURES, value)

    // Quoted, and a name or note Excel would run as a formula made text (CsvCell, R153).
    private fun row(sb: StringBuilder, cells: List<String>) = CsvCell.appendRow(sb, cells)
}
