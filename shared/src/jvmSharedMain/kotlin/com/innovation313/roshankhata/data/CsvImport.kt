package com.innovation313.roshankhata.data

/**
 * Customers from another ledger app (balance-only, as agreed): a CSV of name,
 * phone and current balance becomes one party each with one opening entry.
 *
 * Other apps differ in everything but the idea, so the reader is forgiving:
 * comma, semicolon or tab between cells; quoted cells (a comma or a line
 * break inside a name); a header row in any of the app's nine languages or
 * none at all; amounts written "Rs 1,200", "1,200.50", "(500)" or in Urdu or
 * Arabic digits. What it cannot read it leaves out rather than guesses: a
 * row without a name is skipped, a balance that is not a number is 0.
 *
 * The sign is the book's: positive, they owe the shop (an opening "you
 * gave"); negative, the shop owes them. Apps that write it the other way
 * are handled by the caller's flip, shown to the owner before anything is
 * written.
 */
object CsvImport {

    /** 8 Nov 2026 (L58): above this a balance cell is a typo or an attack, never an opening entry. */
    private const val MAX_BALANCE = 1_000_000_000_000.0

    /**
     * 22 Dec 2026 (BC-2305): a longer cell is no figure. One of 100,000 letters after a digit kept the reader's patterns busy
     * for minutes, and 100,000 groups of digits ran them out of stack.
     */
    private const val MAX_FIGURE_CHARS = 200

    /** 22 Dec 2026 (BC-2306): no list of people has more columns; every column is looked at in every row. */
    private const val MAX_COLUMNS = 500

    /** [unreadable]: the balance cell held something that is not a figure; the row comes in at 0, and is counted. */
    data class Row(
        val name: String, val phone: String?, val balance: Double, val unreadable: Boolean = false,
        /** What the file's own column says (H2-06, 22 Dec 2026); null when it does not say. */
        val isCustomer: Boolean? = null
    )

    /** Why a file gives nothing: its figure columns cannot be told apart, it is an Excel workbook, or no list at all. */
    enum class Why { UNCLEAR_COLUMNS, EXCEL, NOT_A_LIST }

    /**
     * What a file holds and where it was read (H2-01, H2-02, H2-03, 22 Dec 2026), so the owner sees it before anything
     * is written: [balanceFrom], the heading of the balance's column (null when the file has none); [sides], the debit
     * and the credit column's headings when the balance is their difference; [totalsLeftOut], foot rows such as "Total"
     * that are nobody's; [figureColumns], the columns that could each be the balance when [why] is UNCLEAR_COLUMNS
     * (a column without a heading by its number).
     */
    data class Read(
        val rows: List<Row>,
        val balanceFrom: String? = null,
        val sides: Pair<String, String>? = null,
        val totalsLeftOut: Int = 0,
        val figureColumns: List<String> = emptyList(),
        val why: Why? = null
    )

    private val NAME_WORDS = listOf("name", "naam", "nama", "نام", "اسم", "نالو", "नाम", "নাম")
    /** Say whose row it is, but less surely than a word for "name" ("Customer", "Party"). */
    private val WHO_WORDS = listOf("customer", "party", "گاہک")
    private val PHONE_WORDS = listOf(
        "phone", "mobile", "contact", "number", "nomor", "telepon", "whatsapp",
        "فون", "موبائل", "هاتف", "تلفن", "موبایل", "फ़ोन", "फोन", "मोबाइल", "ফোন", "মোবাইল"
    )
    private val BALANCE_WORDS = listOf(
        "balance", "baqaya", "baqi", "saldo", "outstanding",
        "بیلنس", "بيلنس", "باقی", "بقایا", "رصيد", "مانده", "بیلانس",
        "बैलेंस", "बकाया", "शेष", "ব্যালেন্স", "বাকি"
    )
    /** A sum of money, which may be the balance when nothing better is there. */
    private val AMOUNT_WORDS = listOf("amount", "رقم", "राशि")
    /** A column that is never the balance, whatever else its heading says. */
    private val NOT_BALANCE = Regex("(?<!up)date|limit|\\btype\\b|\\bdays?\\b|تاریخ|تاريخ|तारीख|তারিখ|tanggal|batas")
    private val OLD_BALANCE = Regex("\\b(opening|previous|last|old|awal)\\b|سابقہ|پچھل|ابتدائی|افتتاحي")
    private val NEW_BALANCE = Regex("\\b(closing|current|net|final|akhir)\\b|موجودہ|ختامي")
    /** A code, a number or a group beside the word "customer" or "party" is not anybody's name. */
    private val NOT_NAME = Regex("\\b(id|code|no|sr|type|group|category|kode|father|company)\\b|والد")
    private val DEBIT_HEAD = Regex("\\b(debit|dr|gave|given|receivables?)\\b|(?:will|'ll|’ll|\\bto) get\\b|بنام|ڈیبٹ|ڊيبٽ|مدين|डेबिट|ডেবিট")
    private val CREDIT_HEAD = Regex("\\b(credit|cr|got|payables?|kredit)\\b|(?:will|'ll|’ll|\\bto) give\\b|جمع|کریڈٹ|ڪريڊٽ|دائن|क्रेडिट|ক্রেডিট")
    /** A cell, or the letters of a figure's cell, that say which side it is on. */
    private val DEBIT_CELLS = setOf("dr", "debit", "بنام", "ڈیبٹ", "ڊيبٽ", "مدين", "डेबिट", "ডেবিট")
    private val CREDIT_CELLS = setOf("cr", "credit", "kredit", "جمع", "کریڈٹ", "ڪريڊٽ", "دائن", "क्रेडिट", "ক্রেডিট")
    /** The export's own last column in the nine languages, and what other books write there. */
    private val CUSTOMER_CELLS = setOf("customer", "client", "debtor", "گاہک", "gahak", "گراهڪ", "عميل", "مشتری", "ग्राहक", "গ্রাহক", "pelanggan")
    private val SUPPLIER_CELLS = setOf("supplier", "vendor", "creditor", "سپلائر", "مورّد", "مورد", "تأمین‌کننده", "सप्लायर", "সরবরাহকারী", "pemasok")
    private val TOTAL_CELLS = setOf(
        "total", "grand total", "sub total", "subtotal", "sum", "کل", "ٹوٹل", "مجموعہ", "کل میزان", "میزان", "kul", "ڪل",
        "المجموع", "الإجمالي", "مجموع", "جمع کل", "कुल", "जोड़", "টোটাল", "মোট", "jumlah", "total keseluruhan"
    )

    /** Marks a word processor hides in a cell: they made "-1500" unreadable (H2-24). The joiners Persian needs stay. */
    private val HIDDEN = Regex("[\u200E\u200F\u202A-\u202E\u2066-\u2069\uFEFF]")

    /**
     * A file's text from its bytes: UTF-16 by its mark (Excel's "Unicode Text"), UTF-8 when the bytes are valid UTF-8
     * (with or without the mark), else Windows-1252, what Excel's "CSV (Comma delimited)" writes (8 Nov 2026 review L18).
     * 22 Dec 2026 (H2-24): UTF-16 without its mark is known by where its zero bytes stand, and a reader of a language in
     * Arabic letters gets Windows-1256, which the same Excel writes on his computer, where the machine has it.
     */
    fun decode(bytes: ByteArray): String {
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        val head = bytes.copyOf(minOf(bytes.size, 512))
        val zeros = head.indices.filter { head[it] == 0.toByte() }
        if (zeros.size * 4 >= head.size && zeros.isNotEmpty()) {
            if (zeros.count { it % 2 == 1 } * 10 >= zeros.size * 9) return String(bytes, Charsets.UTF_16LE)
            if (zeros.count { it % 2 == 0 } * 10 >= zeros.size * 9) return String(bytes, Charsets.UTF_16BE)
        }
        val strict = Charsets.UTF_8.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
        return try { strict.decode(java.nio.ByteBuffer.wrap(bytes)).toString() }
        catch (e: java.nio.charset.CharacterCodingException) { String(bytes, plainCharset()) }
    }

    private fun plainCharset(): java.nio.charset.Charset {
        val arabicLetters = java.util.Locale.getDefault().language in setOf("ur", "ar", "fa", "sd")
        return (if (arabicLetters) runCatching { java.nio.charset.Charset.forName("windows-1256") }.getOrNull() else null)
            ?: java.nio.charset.Charset.forName("windows-1252")
    }

    /** What the first bytes say the file is, when it is no list of rows (H2-09: an .xlsx gave 33 "customers"); null for text. */
    fun kindOf(bytes: ByteArray): Why? {
        fun starts(vararg b: Int) = bytes.size >= b.size && b.indices.all { bytes[it] == b[it].toByte() }
        if (starts(0x50, 0x4B, 0x03, 0x04) || starts(0xD0, 0xCF, 0x11, 0xE0)) return Why.EXCEL
        if (starts(0x25, 0x50, 0x44, 0x46) || starts(0x89, 0x50, 0x4E, 0x47) || starts(0xFF, 0xD8, 0xFF) || starts(0x1F, 0x8B)) return Why.NOT_A_LIST
        // Text holds no control characters but its tabs and line ends; UTF-16, with or without its mark, is text once decoded.
        val head = decode(bytes.copyOf(minOf(bytes.size, 4096)))
        val odd = head.count { it < ' ' && it != '\t' && it != '\n' && it != '\r' }
        return if (odd * 50 > head.length) Why.NOT_A_LIST else null
    }

    /** A picked file read whole: its kind first, then its rows. */
    fun read(bytes: ByteArray): Read = kindOf(bytes)?.let { Read(emptyList(), why = it) } ?: read(decode(bytes))

    /** The rows alone; [read] also says where they were read, and why there are none. */
    fun parse(text: String): List<Row> = read(text).rows

    private fun has(head: String, words: List<String>) = words.any { head.contains(it) }

    private fun isPhoneHead(h: String) = has(h, PHONE_WORDS) && !has(h, NAME_WORDS)

    /** How surely [h] is the balance's heading: closing over balance, balance over due, due over any amount; 0 for none. */
    private fun balanceScore(h: String): Int = when {
        isPhoneHead(h) || NOT_BALANCE.containsMatchIn(h) -> 0
        has(h, BALANCE_WORDS) -> if (OLD_BALANCE.containsMatchIn(h)) 1 else if (NEW_BALANCE.containsMatchIn(h)) 5 else 4
        h.contains("due") -> 3
        has(h, AMOUNT_WORDS) -> 2
        else -> 0
    }

    private fun nameScore(h: String): Int = when {
        NOT_NAME.containsMatchIn(h) || "بنام" in h || isPhoneHead(h) || isKindHead(h) -> 0
        h in NAME_WORDS -> 4
        has(h, NAME_WORDS) -> 3
        has(h, WHO_WORDS) -> 2
        else -> 0
    }

    /** "Customer / Supplier": the column that says which of the two a row is. */
    private fun isKindHead(h: String) = CUSTOMER_CELLS.any { it in h } && SUPPLIER_CELLS.any { it in h }

    private fun isDebitHead(h: String) = DEBIT_HEAD.containsMatchIn(h) && !CREDIT_HEAD.containsMatchIn(h) && !NOT_BALANCE.containsMatchIn(h)
    private fun isCreditHead(h: String) = CREDIT_HEAD.containsMatchIn(h) && !DEBIT_HEAD.containsMatchIn(h) && !NOT_BALANCE.containsMatchIn(h)

    /** What a heading names, or null for a word this reader does not know. */
    private fun headKind(h: String): String? = when {
        h.isEmpty() -> null
        isPhoneHead(h) -> "phone"
        isDebitHead(h) -> "debit"
        isCreditHead(h) -> "credit"
        balanceScore(h) > 0 -> "balance"
        nameScore(h) > 0 -> "name"
        else -> null
    }

    private fun phoneLike(v: String) = v.count { it.isDigit() } in 10..15 && v.all { it.isDigit() || it in "+-() " }

    fun read(text: String): Read {
        val clean = text.replace(HIDDEN, "")
        val table = cells(clean).filter { r -> r.any { it.isNotBlank() } }
            .map { if (it.size > MAX_COLUMNS) it.take(MAX_COLUMNS) else it }
            .let { if (it.firstOrNull()?.first()?.trim()?.lowercase()?.startsWith("sep=") == true) it.drop(1) else it }
        if (table.isEmpty()) return Read(emptyList())
        val dots = dotGroups(clean)
        fun figure(s: String): Double? = amount(s, dots)
        fun heads(r: List<String>) = r.map { it.trim().lowercase() }
        /** A cell of somebody's row: a figure or a phone, and not a heading that holds a digit ("Phone 1", "Balance 2026"). */
        fun data(h: String) = headKind(h) == null && (figure(h) != null || phoneLike(h))

        // The heading row by its words, below a title when there is one (H2-03); else the first row when it holds no figure.
        val named = table.take(10).indexOfFirst { r ->
            val h = heads(r)
            h.none(::data) && h.mapNotNull(::headKind).distinct().size >= 2
        }.takeIf { at -> at >= 0 && table.take(at).none { r -> heads(r).any(::data) && r.count { it.isNotBlank() } >= 2 } }
        val headAt = named ?: 0.takeIf {
            val h = heads(table[0])
            h.none(::data) && (h.count { it.isNotEmpty() } > 1 || h.any { headKind(it) != null })
        }
        val hasHeader = headAt != null
        val shown = headAt?.let { at -> table[at].map { it.trim() } }.orEmpty()
        val first = heads(shown)
        val body = (if (headAt == null) table else table.drop(headAt + 1)).filter { !hasHeader || heads(it) != first }
        if (body.isEmpty()) return Read(emptyList())
        val width = body.maxOf { it.size }
        fun head(i: Int) = first.getOrNull(i).orEmpty()
        fun title(i: Int) = shown.getOrNull(i)?.takeIf { it.isNotEmpty() } ?: "${i + 1}"
        val held = (0 until width).map { i -> body.map { it.getOrNull(i).orEmpty().trim() }.filter { it.isNotEmpty() } }
        fun mostly(i: Int, test: (String) -> Boolean) = held[i].isNotEmpty() && held[i].count(test) * 2 >= held[i].size
        fun best(score: (String) -> Int, taken: Set<Int> = emptySet()): Int? =
            (0 until width).filter { it !in taken && score(head(it)) > 0 }.maxByOrNull { score(head(it)) }

        // Columns told by what they hold: which side a figure is on, and whether the row is a customer or a supplier.
        val sideCol = (0 until width).firstOrNull { i ->
            nameScore(head(i)) == 0 && held[i].isNotEmpty() && held[i].all { it.lowercase().trim('.') in DEBIT_CELLS || it.lowercase().trim('.') in CREDIT_CELLS }
        }
        val kindCol = (0 until width).firstOrNull { i ->
            nameScore(head(i)) < 3 && held[i].isNotEmpty() && held[i].all { it.lowercase() in CUSTOMER_CELLS || it.lowercase() in SUPPLIER_CELLS }
        }
        val passed = setOfNotNull(sideCol, kindCol)
        // A header that names the phone is never the balance's (25 Oct 2026): Arabic writes the phone's column
        // "رقم الهاتف", the phone's number, and "رقم" is also the Urdu for an amount.
        var phoneCol = (0 until width).firstOrNull { it !in passed && isPhoneHead(head(it)) }
        if (phoneCol == null) phoneCol = (0 until width).firstOrNull { i ->
            i !in passed && nameScore(head(i)) == 0 && balanceScore(head(i)) == 0 && mostly(i, ::phoneLike)
        }
        val debits = (0 until width).filter { it !in passed && isDebitHead(head(it)) }
        val credits = (0 until width).filter { it !in passed && isCreditHead(head(it)) }
        // A balance in its own column says more than the two sums beside it.
        val own = best(::balanceScore, passed + debits + credits)?.takeIf { balanceScore(head(it)) >= 4 }
        val sides = if (own == null && debits.size == 1 && credits.size == 1) debits[0] to credits[0] else null
        var balanceCol = if (sides != null) null else own ?: best(::balanceScore, passed)
        var nameCol = best(::nameScore, passed + setOfNotNull(balanceCol, phoneCol))
        val figures = (0 until width).filter { i ->
            i !in passed && i != phoneCol && i != nameCol && !NOT_BALANCE.containsMatchIn(head(i)) && !NOT_NAME.containsMatchIn(head(i)) &&
                mostly(i) { figure(it) != null } &&
                // 1, 2, 3 … down the page is the row's number, not money.
                held[i].map(::figure) != held[i].indices.map { it + 1.0 }.takeIf { held[i].size > 1 }
        }
        val topTie = balanceCol?.let { b -> balanceScore(head(b)).let { s -> s <= 3 && figures.count { balanceScore(head(it)) == s } > 1 } } ?: false
        if (sides == null && (balanceCol == null || topTie)) {
            if (figures.size > 1) return Read(emptyList(), figureColumns = figures.map(::title), why = Why.UNCLEAR_COLUMNS)
            if (balanceCol == null) balanceCol = figures.firstOrNull()
        }
        val used = passed + setOfNotNull(phoneCol, balanceCol, sides?.first, sides?.second)
        if (nameCol == null) {
            val free = (0 until width).filter { it !in used }
            nameCol = free.firstOrNull { !NOT_NAME.containsMatchIn(head(it)) && !mostly(it) { c -> figure(c) != null } } ?: free.firstOrNull()
                ?: return Read(emptyList())
        }

        val rows = ArrayList<Row>()
        var totals = 0
        body.forEachIndexed { at, r ->
            fun cell(i: Int?) = i?.let { r.getOrNull(it) }?.trim().orEmpty()
            val name = cell(nameCol).replace(Regex("\\s+"), " ")
            if (name.isEmpty()) return@forEachIndexed
            var unread = false
            // Something written that is not a figure is said before anything is written (3 Nov 2026 audit, M40).
            fun value(i: Int?): Double { val c = cell(i); if (c.isEmpty()) return 0.0; return figure(c) ?: 0.0.also { unread = true } }
            val phone = phoneOf(cell(phoneCol))
            val side = cell(sideCol).lowercase().trim('.')
            val balance = when {
                sides != null -> kotlin.math.abs(value(sides.first)) - kotlin.math.abs(value(sides.second))
                side in CREDIT_CELLS -> -kotlin.math.abs(value(balanceCol))
                side in DEBIT_CELLS -> kotlin.math.abs(value(balanceCol))
                else -> value(balanceCol)
            }.let { if (unread) 0.0 else it } + 0.0 // half of a debit and a credit is nobody's balance (BC-2304)
            // A foot row is nobody's (H2-03): named as a total, no phone, and the last row or the sum of those above.
            if (phone == null && name.lowercase().trim(':', '.', ' ') in TOTAL_CELLS) {
                val above = rows.sumOf { it.balance }
                val sizes = rows.sumOf { kotlin.math.abs(it.balance) }
                val size = kotlin.math.abs(balance)
                if (at == body.lastIndex || rows.isNotEmpty() && (kotlin.math.abs(kotlin.math.abs(above) - size) < 0.01 || kotlin.math.abs(sizes - size) < 0.01)) {
                    totals++
                    return@forEachIndexed
                }
            }
            rows += Row(name, phone, balance, unread, cell(kindCol).takeIf { it.isNotEmpty() }?.let { it.lowercase() in CUSTOMER_CELLS })
        }
        return Read(
            rows,
            balanceFrom = balanceCol?.takeIf { hasHeader }?.let(::title),
            sides = sides?.let { title(it.first) to title(it.second) },
            totalsLeftOut = totals
        )
    }

    /** A phone as typed, in 0-9: Excel's ="0300…" taken off (H2-04), a number Excel turned into 3.0E+09 is lost, so nothing. */
    private fun phoneOf(cell: String): String? {
        val t = Digits.toLatin(ProductCsv.barcodeOf(cell).orEmpty())
        return t.takeIf { it.any(Char::isDigit) }
    }

    /**
     * Whether a lone dot before three digits ("15.000") groups thousands in
     * this file: the reader's language writes figures so ([Format.money]
     * prints "Rp 15.000" in Indonesian), or the file is semicolon-separated,
     * which is what a spreadsheet set to a comma-decimal region writes.
     */
    fun dotGroups(text: String): Boolean =
        separatorOf(text.removePrefix("\uFEFF")) == ';' || readerGroupsWithDots()

    private fun readerGroupsWithDots(): Boolean =
        java.util.Locale.getDefault().language.let { it == "in" || it == "id" }

    /**
     * "Rs 1,200.50", "-300", "(500)", "۱۲۰۰", "Rp 15.000", "1.250,50", "12,5"
     * -> a number; anything else -> null.
     *
     * Which mark is the decimal one (23 Oct 2026, the review: an Indonesian
     * sheet's "15.000" became 15 and "12,5" became 125): with both marks, the
     * last is the decimal and the other groups; a mark used twice or more
     * groups ("1.500.000", "1,50,000"); a lone comma before exactly three
     * digits groups ("1,200"), before one or two it is the decimal ("12,5");
     * a lone dot before exactly three digits groups only when [groupDots] (see
     * [dotGroups]) or the cell says "Rp", and is otherwise the decimal point
     * as before.
     *
     * 22 Dec 2026 (H2-01, H2-02, H2-15): a date ("12 May 2026", "31.12.2026"), a price in a sentence ("4500 per bag
     * 50kg") and a phone in groups are no figure; they were joined up into one. "Credit" and "Debit" in words are read
     * as Cr and Dr are, and "1E5", as a spreadsheet writes it, is 100000.
     */
    fun amount(raw: String, groupDots: Boolean = readerGroupsWithDots()): Double? {
        if (raw.length > MAX_FIGURE_CHARS && raw.trim().length > MAX_FIGURE_CHARS) return null
        var s = buildString {
            raw.trim().forEach { ch ->
                append(
                    when (ch) {
                        in '٠'..'٩' -> '0' + (ch - '٠')
                        in '۰'..'۹' -> '0' + (ch - '۰')
                        in '०'..'९' -> '0' + (ch - '०')
                        in '০'..'৯' -> '0' + (ch - '০')
                        '٫' -> '.'
                        '٬', '،' -> ','
                        '−' -> '-'
                        else -> ch
                    }
                )
            }
        }
        if (Regex("[+-]?\\d+(\\.\\d+)?[eE][+-]?\\d{1,2}").matches(s))
            return s.toDoubleOrNull()?.takeIf { it.isFinite() && kotlin.math.abs(it) <= MAX_BALANCE }
        // The letter O typed for a nought ("5OO") was dropped as a word and read as 5 (22 Dec 2026, BC-2304).
        if (Regex("\\d[oO]+(?!\\p{L})").containsMatchIn(s)) return null
        // Figures on both sides of a word, or parted by a space into other than thousands, are not one sum.
        if (Regex("\\d[^\\d]*\\p{L}[^\\d]*\\d").containsMatchIn(s)) return null
        if (Regex("\\d[\\s\u00A0\u202F]+\\d{1,2}(?!\\d)|\\d[\\s\u00A0\u202F]+\\d{4}").containsMatchIn(s)) return null
        val rupiah = Regex("(?i)rp").containsMatchIn(s)
        // A ledger's Dr / Cr (Tally and others write "1,250 Dr"): Dr is owed to the shop, Cr owed by it.
        val credit = Regex("\\p{L}+").findAll(s).any { it.value.lowercase() in CREDIT_CELLS }
        // Every currency sign and every word (3 Nov 2026 audit, M40): "$1,200.50", "1,200 AED", "SAR 1,200",
        // "۱٬۲۰۰ ریال", "Tk 1,200", "€1.200,50", "KSh 2,500" were read as nothing and came in as a 0 balance.
        // A word with dots in it ("Rs.", "ر.س") goes whole, so its dot is never taken for a decimal point.
        s = s.replace(Regex("\\p{L}[\\p{L}.]*"), "").replace(Regex("\\p{Sc}"), "")
            .replace(" ", "").replace("\u00A0", "").replace("\u202F", "")
        // The rupee's "/-" ("1,200/-") closes a figure; it is not a minus (21 Oct 2026: such a balance
        // was read as nothing, or as owed the other way).
        s = s.replace("/-", "").replace("/=", "")
        var negative = false
        if (s.startsWith("(") && s.endsWith(")")) { negative = true; s = s.substring(1, s.length - 1) }
        if (s.endsWith("-")) { negative = true; s = s.dropLast(1) }
        if (credit) negative = !negative
        if (!wellGrouped(s)) return null
        s = decimalPoint(s, groupDots || rupiah)
        if (s.isEmpty() || s.none { it.isDigit() }) return null
        val v = s.toDoubleOrNull() ?: return null
        // 8 Nov 2026 (L58): a cell of 400 digits overflows to Infinity, and a figure past any shop's money is a typo
        // or an attack; either is an unreadable balance, counted as such, never an opening entry.
        if (!v.isFinite() || kotlin.math.abs(v) > MAX_BALANCE) return null
        return if (negative) -v else v
    }

    /** A mark used twice or more groups thousands ("1.500.000", "1,50,000"); anything else so written is a date or a list. */
    private fun wellGrouped(s: String): Boolean {
        val whole = s.trimStart('+', '-')
        return listOf(',' to '.', '.' to ',').all { (mark, other) ->
            whole.count { it == mark } < 2 ||
                Regex("\\d{1,3}(?:[$mark]\\d{2,3})*[$mark]\\d{3}").matches(whole.substringBefore(other))
        }
    }

    /** [s] with only digits, signs and at most one '.' as the decimal point; see [amount]. */
    private fun decimalPoint(s: String, dotGroups: Boolean): String {
        val lastDot = s.lastIndexOf('.')
        val lastComma = s.lastIndexOf(',')
        val dots = s.count { it == '.' }
        val commas = s.count { it == ',' }
        fun threeAfter(i: Int) = s.length - i - 1 == 3 && s.substring(i + 1).all { it.isDigit() }
        return when {
            dots > 0 && commas > 0 ->
                if (lastComma > lastDot) s.replace(".", "").replace(',', '.') else s.replace(",", "")
            commas > 1 -> s.replace(",", "")
            commas == 1 -> if (threeAfter(lastComma)) s.replace(",", "") else s.replace(',', '.')
            dots > 1 -> s.replace(".", "")
            dots == 1 && dotGroups && threeAfter(lastDot) -> s.replace(".", "")
            else -> s
        }
    }

    /** Whichever of , ; tab the first line that has any uses most (outside quotes; a title line above has none); a comma when none. */
    private fun separatorOf(text: String): Char {
        val firstLine = text.lineSequence().take(10).firstOrNull { l -> l.any { it == ',' || it == ';' || it == '\t' } }.orEmpty()
        var quoted = false
        val counts = mutableMapOf(',' to 0, ';' to 0, '\t' to 0)
        firstLine.forEach { ch -> if (ch == '"') quoted = !quoted else if (!quoted && ch in counts) counts[ch] = counts.getValue(ch) + 1 }
        return counts.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key ?: ','
    }

    /**
     * RFC 4180 cells; the separator is whichever of , ; tab the first line uses most. A quote opens a cell only at its
     * start (H2-08, 22 Dec 2026: `Pipe 4"` is an inch mark), and one still open at the end of the file never was one: it
     * swallowed every row below it, so the file is read again with its quotes as letters. A lone CR ends a row too.
     */
    fun cells(text: String): List<List<String>> = split(text, true) ?: split(text, false)!!

    private fun split(text: String, quoting: Boolean): List<List<String>>? {
        val sep = separatorOf(text)

        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { cell.append('"'); i++ } else inQuotes = false
                } else cell.append(ch)
            } else when (ch) {
                '"' -> if (quoting && cell.isBlank()) { cell.clear(); inQuotes = true } else cell.append(ch)
                sep -> { row.add(CsvCell.unguard(cell.toString())); cell.clear() }
                '\r' -> if (text.getOrNull(i + 1) != '\n') { row.add(CsvCell.unguard(cell.toString())); cell.clear(); rows.add(row); row = mutableListOf() }
                '\n' -> { row.add(CsvCell.unguard(cell.toString())); cell.clear(); rows.add(row); row = mutableListOf() }
                else -> cell.append(ch)
            }
            i++
        }
        if (inQuotes) return null
        // A cell this app's own export marked as text (CsvCell.guard) reads back as it was written (R153).
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(CsvCell.unguard(cell.toString())); rows.add(row) }
        return rows
    }

    /**
     * What a file brings in: [fresh] rows, how many were [skipped] as already in the book, the rows that are a second
     * time in the file with the same phone number ([twice], each with its amount) and those whose account waits in
     * the Recycle Bin ([inBin], H2-16: brought in beside it, a later restore would leave two). [sameName] of the fresh
     * ones share a name with an earlier row and come in as "Ali (2)" (the owner, 22 Dec 2026, H2-07).
     */
    data class Incoming(
        val fresh: List<Row>, val skipped: Int, val twice: List<Row> = emptyList(), val inBin: List<Row> = emptyList(), val sameName: Int = 0,
        private val again: ((Boolean) -> Incoming)? = null
    ) {
        /** The same file once the owner said whether its people are customers: who is already in the book hangs on it. */
        fun asKind(customers: Boolean): Incoming = again?.invoke(customers) ?: this
    }

    /** Whether the owner must say who the file's people are: it does not say so for every one of them (22 Dec 2026). */
    fun asksKind(rows: List<Row>): Boolean = rows.any { it.isCustomer == null }

    /** The owner's answer on every row the file is silent about; what the file says itself stays. */
    fun asKind(rows: List<Row>, customers: Boolean): List<Row> = rows.map { if (it.isCustomer == null) it.copy(isCustomer = customers) else it }

    /**
     * People by cleaned name and kind, with the last ten digits of each one's phones; null for one without a phone.
     * [alreadyIn]'s rule. A customer is never a supplier of the same name (the owner, 22 Dec 2026).
     */
    private class Known {
        private val byName = HashMap<String, MutableSet<String?>>()
        fun add(name: String, phone: String?, customer: Boolean) {
            byName.getOrPut(nameKey(name) + if (customer) "" else "\u0000") { HashSet() } += phone?.takeIf { it.isNotBlank() }?.let(::lastTen)
        }
        fun phones(r: Row): Set<String?>? = byName[nameKey(r.name) + if (r.isCustomer ?: true) "" else "\u0000"]
        operator fun contains(r: Row): Boolean {
            val phones = phones(r) ?: return false
            val digits = r.phone?.let(::lastTen)
            return digits.isNullOrEmpty() || null in phones || digits in phones
        }
    }

    private val SPACES = Regex("\\s+")
    private fun nameKey(name: String) = name.trim().lowercase().replace(SPACES, " ")
    private fun lastTen(phone: String) = phone.filter(Char::isDigit).takeLast(10)

    /**
     * The rows that are new (17 Nov 2026, one rule for the phone's import and the computer's): one already in the book
     * ([alreadyIn]), or a second time in the file, is brought in once, never doubled. Each name is looked up, not
     * compared with every other (H2-11: 8,000 rows took most of a minute).
     * Two rows of one name are one person only when both carry the same number. Else the second is another man: when each
     * has his own number both keep the name, when one of them has none he comes in as "Ali (2)" (H2-07). The numbers follow the file, so
     * the same file brought in again finds "Ali (2)" already in the book.
     */
    fun incoming(rows: List<Row>, existing: List<PartyWithBalance>, binned: List<Party> = emptyList()): Incoming {
        val book = Known().apply { existing.forEach { add(it.name, it.phone, it.isCustomer) } }
        val bin = Known().apply { binned.forEach { add(it.name, it.phone, it.isCustomer) } }
        val file = Known()
        val taken = rows.mapTo(HashSet()) { nameKey(it.name) }
        val nextNumber = HashMap<String, Int>()
        val fresh = ArrayList<Row>(); val twice = ArrayList<Row>(); val inBin = ArrayList<Row>()
        var skipped = 0
        var sameName = 0
        for (row in rows) {
            val digits = row.phone?.let(::lastTen)?.takeIf { it.isNotEmpty() }
            val earlier = file.phones(row)
            if (digits != null && earlier != null && digits in earlier) { twice += row; continue }
            // A name this file has had already, and nothing to tell the two apart by.
            val again = earlier != null && row in file
            val r = if (!again) row else {
                var n = nextNumber[nameKey(row.name)] ?: 2
                while (nameKey("${row.name} ($n)") in taken) n++
                nextNumber[nameKey(row.name)] = n + 1
                row.copy(name = "${row.name} ($n)")
            }
            file.add(row.name, row.phone, row.isCustomer ?: true)
            when (r) {
                in book -> skipped++
                in bin -> inBin += r
                else -> { fresh += r; if (again) sameName++ }
            }
        }
        return Incoming(fresh, skipped, twice, inBin, sameName) { incoming(asKind(rows, it), existing, binned) }
    }

    /** The rows as the book reads them, after the owner said what a positive figure in the file means. */
    fun signed(rows: List<Row>, positiveOwesMe: Boolean): List<Row> =
        if (positiveOwesMe) rows else rows.map { it.copy(balance = -it.balance) }

    /** Same person already in the book: same name (any case, any spacing) and, when both have one, the same number. */
    fun alreadyIn(row: Row, existing: List<PartyWithBalance>): Boolean {
        return row in Known().apply { existing.forEach { add(it.name, it.phone, it.isCustomer) } }
    }
}
